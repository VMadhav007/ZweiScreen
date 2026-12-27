"""Build from a clean release checkout. APK signing remains separate."""
import json
from pathlib import Path
import re
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root))
from distribution import files, validate, digest

gradle = (root / 'mobile-native/app/build.gradle').read_text()
version = re.search(r"versionName '(\d+\.\d+\.\d+)'", gradle)[1]
android = int(re.search(r'versionCode (\d+)', gradle)[1])
out = Path(sys.argv[1] if len(sys.argv) > 1 else root / 'dist')
out.mkdir(parents=True, exist_ok=True)
artifacts = []
for system in ('windows', 'linux'):
    path = out / f'ZweiScreen-Bridge-{system}-{version}.zip'
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as archive:
        for name in sorted(files(system)):
            archive.write(root / name, name)
        archive.writestr('release.json', json.dumps(dict(version=version, platform=system, android=android)))
    validate(path, system, version)
    with zipfile.ZipFile(path) as archive:
        print(system, path.stat().st_size, 'download bytes,', sum(x.file_size for x in archive.infolist()), 'runtime bytes')
    artifacts.append(path)
apk = out / f'ZweiScreen-{version}.apk'
if apk.exists():
    artifacts.append(apk)
else:
    print('Desktop only. Place the signed APK in the output directory and rerun before publishing.')
(out / 'SHA256SUMS').write_text(''.join(f'{digest(p)}  {p.name}\n' for p in artifacts), encoding='ascii')
