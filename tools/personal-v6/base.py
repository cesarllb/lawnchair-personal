"""Select only the Personal v6 DEX files that actually change."""
import hashlib
from pathlib import Path
from zipfile import ZipFile
import sys

apk, jar = map(Path, sys.argv[1:])
for file, expected in [(apk, 'ccbecc2a6a64d20efc94e78594752132eecdab762f75b42b14348c088e33c87b'),
                       (jar, '66cf4524a4a45a7f56567d08b2c9b6ec237bcdd78cee69fd4a59c8a0243aeafa')]:
    if hashlib.sha256(file.read_bytes()).hexdigest() != expected:
        raise SystemExit('Unexpected SHA-256 for ' + str(file))
with ZipFile(apk) as src, ZipFile('selected.apk', 'w') as out:
    out.writestr('classes.dex', src.read('classes24.dex'))
    for name in ['AndroidManifest.xml', 'resources.arsc'] + [f'classes{i}.dex' for i in [4, 5, 6, 7, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18]]:
        out.writestr(name, src.read(name))
