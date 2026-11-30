"""Prepare public download metadata; publish latest.json only after the APK upload."""
import argparse
import hashlib
import json
from pathlib import Path
from urllib.parse import urlsplit

parser = argparse.ArgumentParser()
parser.add_argument('--directory', required=True)
parser.add_argument('--version', required=True)
parser.add_argument('--code', type=int, required=True)
parser.add_argument('--base-url', default='')
args = parser.parse_args()
directory = Path(args.directory)
base = args.base_url.rstrip('/')
if base:
    url = urlsplit(base)
    if url.scheme != 'https' or not url.hostname or url.username or url.password or url.query or url.fragment:
        parser.error('Use an HTTPS directory URL without credentials, query or fragment')
apk = directory / f'NOVA-{args.version}.apk'
digest = hashlib.sha256(apk.read_bytes()).hexdigest()
manifest = dict(schemaVersion=1, packageId='io.nova.controller', versionCode=args.code,
                versionName=args.version, minSdk=26,
                apkUrl=f'{base or "https://YOUR-DOMAIN/downloads"}/{apk.name}',
                sha256=digest, notes='Remember your approved PC, reconnect automatically on Wi-Fi, and receive future updates without USB. Real input starts off after reconnection.')
feed = directory / ('latest.json' if base else 'latest.template.json')
feed.write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')
# Never leave a stale live feed next to a new unconfigured release.
if not base and (directory / 'latest.json').exists():
    (directory / 'latest.json').unlink()
files = {}
for name in ('NOVA.apk', 'presets/minecraft.nova.json', 'presets/ps5-style.nova.json'):
    content = (directory / name).read_bytes()
    files[name] = dict(bytes=len(content), sha256=hashlib.sha256(content).hexdigest())
info = dict(name='NOVA', version=args.version, versionCode=args.code, package='io.nova.controller',
            minimumAndroid='8.0', channel='beta', requiresWindowsCompanion=True,
            inputOutput='keyboard and mouse', includedLayouts=['Touchpad + Keyboard', 'Joystick controller'],
            updateManifestUrl=f'{base}/latest.json' if base else None, files=files)
(directory / 'download-info.json').write_text(json.dumps(info, indent=2) + '\n', encoding='utf-8')
(directory / 'README.txt').write_text(f'''NOVA {args.version} — Android download handoff

Android 8.0+ and the Windows NOVA companion are required.
Fresh installs include Touchpad + Keyboard and Joystick controller only.
Optional preset files: import from NOVA Library > Import preset.
Optional motion steering: Library > Settings > Set up gyro steering. Uses left/right keyboard keys.

Upload NOVA.apk as the main download; retain versioned APKs for the update feed.
{('Upload latest.json LAST, after its versioned APK is accessible.' if base else 'Hosting is not configured. latest.template.json is a template, not a live feed.')}
See docs/ANDROID_ONLINE_UPDATES.md in the source project for activation steps.
Never upload .local, signing keys or development builds.

Release APKs update other release APKs signed with the same key. They cannot
replace the older debug installation in place. Export layouts before a manual migration.
''', encoding='utf-8')
print(f'Prepared {feed.name}; APK SHA-256: {digest}')
