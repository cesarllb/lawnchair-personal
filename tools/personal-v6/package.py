"""Assemble the test package without changing the original application or its data."""
from pathlib import Path
import hashlib
import re
import struct
import sys
import zlib
from zipfile import ZipFile
from dock.permissions import with_controls
from home.stack import editor_class

def strings(dex):
    count, start = struct.unpack_from('<II', dex, 56)
    for i in struct.unpack_from(f'<{count}I', dex, start):
        while dex[i] >= 128:
            i += 1
        yield dex[i + 1:dex.index(b'\0', i + 1)]

def rename(data):
    for old, new in [('app.lawnchair.debug', 'app.lawnchair.debu6'),
                     ('Lawnchair Personal v6', 'Lawnchair Dock Test 6'),
                     ('16.Dev.(a3b81d8)-Personal-v6', '16.Dev.a3b81d8-Personal-v9.8')]:
        for enc in ['utf8', 'utf-16le']:
            assert len(old.encode(enc)) == len(new.encode(enc))
            data = data.replace(old.encode(enc), new.encode(enc))
    return data

def rebuild_dex(data):
    updated = rename(data)
    if updated == data:
        return data
    # Keep indices and ordering valid. Recompute the standard DEX integrity fields.
    assert sorted(strings(updated)) == list(map(rename, sorted(strings(data))))
    updated = updated[:12] + hashlib.sha1(updated[32:]).digest() + updated[32:]
    return updated[:8] + struct.pack('<I', zlib.adler32(updated[12:])) + updated[12:]

def classes(data):
    def table(pos, size):
        count, start = struct.unpack_from('<II', data, pos)
        return [struct.unpack_from('<I', data, start + i * size)[0] for i in range(count)]
    pool = list(strings(data))
    types = table(64, 4)
    return {pool[types[i]] for i in table(96, 32)}

with ZipFile(sys.argv[1]) as src, ZipFile('unsigned.apk', 'w', compresslevel=3) as out:
    for info in src.infolist():
        name = info.filename
        if re.fullmatch('META-INF/([^/]+[.](RSA|DSA|EC|SF)|MANIFEST.MF)', name):
            continue
        data = src.read(name)
        if name.endswith('.dex'):
            candidate = Path('smali/build/apk') / name
            if candidate.is_file():
                changed = candidate.read_bytes()
                expected = classes(data)
                if name == "classes10.dex":
                    expected.add(b"Lapp/lawnchair/preferences2/RefreshDock;")
                if name == "classes12.dex":
                    expected = {c for c in expected if not editor_class(c.decode("ascii", errors="replace"))}
                if name == "classes13.dex":
                    expected.add(b"Lapp/lawnchair/hotseat/PillHotseat;")
                    expected.add(b"Lapp/lawnchair/hotseat/QuickHotseat;")
                if name == "classes16.dex":
                    expected.add(b"Lapp/lawnchair/ui/preferences/visual/DrawerToggle;")
                assert classes(changed) == expected, name
                data = changed
            data = rebuild_dex(data)
        if name in ('AndroidManifest.xml', 'resources.arsc'):
            data = rename(data)
        if name == 'AndroidManifest.xml':
            data = with_controls(data)
            old = struct.pack('<I', 1600020100)
            assert data.count(old) == 1
            data = data.replace(old, struct.pack('<I', 1600020138))
        out.writestr(name, data, compress_type=info.compress_type)
    helper = Path('code/classes.dex').read_bytes()
    assert all(c.startswith(b'Lapp/lawnchair/personal/') for c in classes(helper))
    assert 'classes25.dex' not in src.namelist()
    out.writestr('classes25.dex', helper, compress_type=src.getinfo('classes24.dex').compress_type)
