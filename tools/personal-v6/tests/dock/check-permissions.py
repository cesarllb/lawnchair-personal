"""Compare aapt's complete manifest with the pinned APK, ignoring only expected additions."""
import re
import subprocess
import sys

def manifest(path):
    raw = subprocess.check_output(['aapt', 'dump', 'xmltree', path, 'AndroidManifest.xml'], text=True)
    return raw.splitlines()

expected = {
    "ACCESS_NETWORK_STATE": None, "ACCESS_WIFI_STATE": None, "CHANGE_WIFI_STATE": 28,
    "ACCESS_COARSE_LOCATION": None, "ACCESS_FINE_LOCATION": None,
    "BLUETOOTH": 30, "BLUETOOTH_ADMIN": 30, "BLUETOOTH_CONNECT": None,
}
before, after = map(manifest, sys.argv[1:])
found, retained = {}, []
i = 0
while i < len(after):
    if after[i].startswith("    E: uses-permission "):
        perm = re.search(r'="android.permission.([A-Z_]+)"', after[i + 1])
        if perm and perm[1] in expected:
            name = perm[1]
            assert name not in found
            i += 2
            sdk = None
            if 'android:maxSdkVersion(0x01010271)' in after[i]:
                sdk = int(after[i].split(')')[-1], 16)
                i += 1
            found[name] = sdk
            continue
    retained.append(after[i])
    i += 1
assert found == expected, found
assert len(retained) == len(before)
for old, new in zip(before, retained):
    if 'android:versionCode(' in old:
        assert new.endswith(hex(1600020133))
    elif 'android:versionName(' in old:
        assert 'Personal-v9.3' in new
    else:
        assert old.replace('app.lawnchair.debug', 'app.lawnchair.debu6').replace(
            'Lawnchair Personal v6', 'Lawnchair Dock Test 6') == new, (old,new)
print('Manifest preserved. Legacy radio switches capped, optional foreground permissions only.')
