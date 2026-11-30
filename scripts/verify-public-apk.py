"""Fail if a release contains the development preset bundle or test shortcuts."""
import pathlib,sys,zipfile

apk=pathlib.Path(sys.argv[1])
with zipfile.ZipFile(apk) as archive:
    assets=[name for name in archive.namelist() if name.startswith('assets/')]
    forbidden=[name for name in assets if name.endswith('.json') or any(word in name.lower() for word in ['minecraft','dualsense','2048','breakout','profile-v1.sample'])]
    if forbidden:raise SystemExit('Forbidden development assets: '+', '.join(forbidden))
    for name in archive.namelist():
        if name.endswith('.dex'):
            data=archive.read(name)
            for marker in [b'dualsense-desktop.nova.json',b'browser-2048.nova.json',b'minecraft-test.nova.json',b'+ DualSense-style preset',b'+ Browser 2048 preset']:
                if marker in data:raise SystemExit('Development shortcut remains in '+name)
print('PASS: APK has no bundled game presets or development preset shortcuts')
