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
    shelf = method(code, 'StudioCanvasKt.StyleShelf', '.flowCollection:', 'Art;.getEntries:',
                   'Art;.OFF:', 'Art;.GLASS:', 'Art;.FLOW:', '.add:')
    assert shelf.count('.flowCollection:') == 1
    assert 'Landroid/graphics/Bitmap;' in shelf.split('.flowCollection:')[1].splitlines()[0]
    method(code, 'StudioCanvasKt.StyleShelf$lambda$3$2$0$0$0$0$0', '.selectPattern:', '.invoke:')
    method(code, 'StudioCanvasKt.StyleShelf$lambda$4$0', 'Art;.OFF:', '.copy$default:', '.invoke:')
    method(code, 'StudioCanvasKt.selectPattern', 'Art;.SPLATS:', 'Art;.ORBIT:', 'Motion;.DYNAMIC:',
           '.getMovement:', '.getOpacity:', '.copy$default:')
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
    method(code, 'FlowCollection.selected', '.getArt:', 'Art;.FLOW:', '.getSeed:', '.getSeed:')
    method(code, 'FlowCollection.nameOf', '.selected:', '.name:')
    method(code, 'FlowCollection.withSettings', '.getSeed:', '.getColor:', '.getDensity:', '.getShape:',
           '.getMovement:', '.getMotion:', '.getGradient:', '.getOpacity:', 'Design;.<init>:')
    method(code, 'StudioGallery.display', '.selected:', '.nameOf:', '.setSelected:', '.show:')
    method(code, 'StudioGallery$Tile.onInitializeAccessibilityNodeInfo', '.setCheckable:', '.setChecked:')
    method(code, 'StudioGallery$Tile.animates', 'Motion;.STATIC:', '.getMovement:', '.getOpacity:')
    method(code, 'StudioGallery.toggleGrid', '.setText:', '.requestLayout:')
    method(code, 'StudioGallery$Grid.onMeasure', '.fontScale:', '.measure:', '.setMeasuredDimension:')
    method(code, 'StudioGallery$Tile.onDraw', 'Page;.<init>:', '.scale:', 'Page;.draw:', '.restoreToCount:')
    method(code, 'StudioGallery.motionAllowed', '.areAnimatorsEnabled:', '.isPowerSaveMode:')
    method(code, 'StudioGallery.start', '.motionAllowed:', '.advance:')
    method(code, 'StudioGallery.advance', '.available:', '.getRight:', '.getScrollX:',
           '.getLocalVisibleRect:', '.animates:', '.invalidate:', '.postDelayed:')
    method(code, 'StudioGallery.stop', '.removeCallbacks:', '.removeCallbacks:')
    method(code, 'StudioGallery.onDetachedFromWindow', '.stop:', '.onDetachedFromWindow:')
    print('Nine Flow designs, gallery, native patterns, 3D, Studio draft and Apply checked in DEX')
