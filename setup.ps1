& {
    $ErrorActionPreference = 'Stop'
    $ProgressPreference = 'SilentlyContinue'
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    function Find-Python {
        foreach ($name in 'py.exe','python.exe') {
            if (!(Get-Command $name -ErrorAction SilentlyContinue)) { continue }
            $options = @()
            if ($name -eq 'py.exe') { $options = @('-3.12') }
            try {
                $path = & $name @options -I -c "import sys,platform; assert sys.version_info[:2]==(3,12) and sys.maxsize>2**32 and platform.machine()=='AMD64'; print(sys.executable)" 2>$null
                if (!$LASTEXITCODE -and $path) { return $path }
            } catch { continue }
        }
    }
    $python = Find-Python
    if (!$python) {
        if ((Read-Host 'Install Python 3.12 x64 with winget? [y/N]') -notmatch '^(y|yes)$') { throw 'Python 3.12 x64 required.' }
        winget.exe install --exact --id Python.Python.3.12 --source winget --scope user
        if ($LASTEXITCODE) { throw 'Python installation failed.' }
        $env:Path += ';' + [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User')
        $python = Find-Python
        if (!$python) { throw 'Reopen PowerShell and retry.' }
    }
    $tmp = New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString()))
    try {
        foreach ($file in 'manage.py','distribution.py') {
            Invoke-WebRequest -UseBasicParsing -TimeoutSec 60 -Uri "https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/$file" -OutFile (Join-Path $tmp.FullName $file)
        }
        $action = if ($env:ZWEISCREEN_VERIFY_ONLY -eq '1') { '--verify-only' } else { 'install' }
        & $python -E -s (Join-Path $tmp.FullName 'manage.py') $action
        if ($LASTEXITCODE) { throw 'ZweiScreen setup failed.' }
    } finally {
        Remove-Item -LiteralPath $tmp.FullName -Recurse -Force
    }
}
