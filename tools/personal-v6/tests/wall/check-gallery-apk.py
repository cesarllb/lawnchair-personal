"""Check both directions of the Compose bridge and the Studio Apply route."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile


def method(code, name, *steps):
    start = code.index(name + ':(')
    body = code[start:code.index('      catches ', start)]
    pos = 0
    for step in steps:
        offset = body.find(step, pos)
        assert offset >= 0, (name, step)
        pos = offset + len(step)
    return body


tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
    def read(index):
        dex = apk.extract(f'classes{index}.dex', tmp)
        return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')

    code = read(11)
    method(code, 'StudioCanvasKt.StyleShelf', '.flowCollection:', 'Art;.getEntries:')
    method(code, 'StudioCanvasKt.flowCollection', 'StudioGallery;.factory:',
           '.fillMaxWidth$default:', 'StudioGallery;.bind:', '.AndroidView:')
    method(code, 'StudioActivity.Workshop$lambda$34$5$0$1$0$0', '.Workshop$lambda$4:')
    method(code, 'StudioActivity.Workshop$lambda$4', 'MutableState;.setValue:')
    method(code, 'StudioActivity.Workshop$lambda$34$0$2$0', '.Workshop$lambda$3:', 'StudioStore;.save:')
    start = code.index("Class descriptor  : 'Lapp/lawnchair/studio/Page;'")
    assert 'PUBLIC FINAL' in code[start:start+200]

    code = read(25)
    method(code, 'FlowCollection.<clinit>', *['"'+name+'"' for name in
            ('Marea','Ocaso','Iris','Aurora','Dunas','Bruma','Coral','Lago','Seda')])
    method(code, 'FlowCollection.<init>', 'Art;.FLOW:', 'Design;.<init>:')
    method(code, 'StudioGallery$Tile.onDraw', 'Page;.<init>:', '.scale:', 'Page;.draw:', '.restoreToCount:')
    method(code, 'StudioGallery.start', '.areAnimatorsEnabled:', '.isPowerSaveMode:', '.advance:')
    method(code, 'StudioGallery.advance', '.available:', '.getRight:', '.getScrollX:', '.invalidate:', '.postDelayed:')
    method(code, 'StudioGallery.stop', '.removeCallbacks:', '.removeCallbacks:')
    method(code, 'StudioGallery.onDetachedFromWindow', '.stop:', '.onDetachedFromWindow:')
    print('Nine presets, preview clock, Studio draft bridge and Apply checked in DEX')
