# ZweiScreen for Windows x64. Run in a normal PowerShell session.
& {
    $ErrorActionPreference = 'Stop'
    $ProgressPreference = 'SilentlyContinue'
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $repo = 'VMadhav007/ZweiScreen'
    $dest = Join-Path $env:LOCALAPPDATA 'ZweiScreen'
    $temp = New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString()))
    function Confirm-Step($message) {
        return (Read-Host "$message [y/N]") -match '^(y|yes)$'
    }
    function Require-Tool($id, $label) {
        if (!(Get-Command winget.exe -ErrorAction SilentlyContinue)) {
            throw "Install App Installer from Microsoft Store or install $label manually, then retry."
        }
        if (!(Confirm-Step "Install $label using winget?")) { throw "$label is required for first setup." }
        winget.exe install --exact --id $id --source winget
        if ($LASTEXITCODE) { throw "Could not install $label. See the manual Windows guide." }
        $env:Path += ';' + [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User')
    }
    function Has-Python {
        if (!(Get-Command py.exe -ErrorAction SilentlyContinue)) { return $false }
        try {
            $bits = py.exe -3.12 -c "import struct; print(struct.calcsize('P')*8)" 2>$null
            return ($LASTEXITCODE -eq 0 -and $bits -eq '64')
        } catch { return $false }
    }
    function Download-Verified($name) {
        $line = @($sums | Where-Object { $_ -match ('^[0-9a-f]{64}\s+\*?' + [regex]::Escape($name) + '$') })
        if ($line.Count -ne 1) { throw "Missing or ambiguous checksum for $name." }
        $file = Join-Path $temp.FullName $name
        Invoke-WebRequest -UseBasicParsing -Uri "$base/$name" -OutFile $file
        if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $line[0].Substring(0,64)) {
            throw "Checksum failed for $name. Stopping."
        }
        return $file
    }
    try {
        $headers = @{}
        if ($env:ZWEISCREEN_RELEASE_TOKEN) {
            $headers.Authorization = "Bearer $env:ZWEISCREEN_RELEASE_TOKEN"
        }
        $release = Invoke-RestMethod "https://api.github.com/repos/$repo/releases/latest" -Headers $headers
        if ($release.tag_name -notmatch '^v[0-9]+\.[0-9]+\.[0-9]+$') { throw 'Unexpected release tag.' }
        $version = $release.tag_name.Substring(1)
        $base = "https://github.com/$repo/releases/download/v$version"
        Write-Host "Downloading ZweiScreen $version..."
        $tempPath = Join-Path $temp.FullName SHA256SUMS
        Invoke-WebRequest -UseBasicParsing -Uri "$base/SHA256SUMS" -OutFile "$tempPath"
        $sums = Get-Content -LiteralPath $tempPath
        $zip = Download-Verified "ZweiScreen-Bridge-$version.zip"
        Expand-Archive -LiteralPath $zip -DestinationPath $temp.FullName -Force
        $source = Join-Path $temp.FullName 'ZweiScreen-Bridge'
        if (!(Test-Path "$source\install-windows.cmd")) { throw 'Unexpected bridge archive layout.' }
        $art = Join-Path $source 'mobile-native\app\src\main\res\drawable-nodpi'
        $assets = @(4..7 | ForEach-Object { "cassette_$_.webp" })
        $assets += @(3..7 | ForEach-Object { "widget_bg$_.webp" })
        foreach ($asset in $assets) {
            if ((Get-Item -LiteralPath (Join-Path $art $asset)).Length -le 0) {
                throw "Incomplete bridge archive: $asset"
            }
        }
        if (Test-Path "$dest\zweiscreen.py") {
            Write-Host "Updating $dest in place. Settings and pairing will be kept."
        }
        if (!(Has-Python)) { Require-Tool 'Python.Python.3.12' 'Python 3.12 x64 with the py launcher' }
        if (!(Get-Command adb.exe -ErrorAction SilentlyContinue)) { Require-Tool 'Google.PlatformTools' 'Android Platform Tools (adb)' }
        if (!(Has-Python) -or !(Get-Command adb.exe -ErrorAction SilentlyContinue)) {
            throw 'Open a new PowerShell window and rerun setup. Check py -3.12 and adb version.'
        }
        if (Confirm-Step 'Install or update the Android app over USB?') {
            $apk = Download-Verified "ZweiScreen-$version.apk"
            Write-Host 'Enable USB debugging, connect one unlocked phone and accept the prompt.'
            adb.exe devices
            [void](Read-Host 'Press Enter when authorized')
            adb.exe -d install -r $apk
            if ($LASTEXITCODE) { Write-Warning 'Phone install failed. Check adb devices or install the APK manually. Continuing PC setup.' }
        }
        $startup = Confirm-Step 'Start automatically at sign-in? Choose N to run only in this window'
        if (Test-Path "$dest\.venv\Scripts\python.exe") {
            & "$dest\install-windows.cmd" --remove
            if ($LASTEXITCODE) { throw 'Could not stop the previous installation.' }
        }
        New-Item -ItemType Directory -Force -Path $dest | Out-Null
        Copy-Item "$source\*" -Destination $dest -Recurse -Force
        Write-Host "Installed files in $dest"
        if ($startup) {
            & "$dest\install-windows.cmd"
            if ($LASTEXITCODE) { throw 'Startup installation failed.' }
            Start-Process 'http://127.0.0.1:8766/'
        } else {
            Write-Host 'Keep this window open. Once running, open http://127.0.0.1:8766/'
            & "$dest\start-windows.cmd"
        }
    } finally {
        Remove-Item -LiteralPath $temp.FullName -Recurse -Force
    }
}
