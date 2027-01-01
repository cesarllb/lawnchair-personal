"""Verify Studio's folder-only rendering path in the assembled Personal APK."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


DRAW = '(Landroid/graphics/Canvas;Landroid/graphics/RectF;IILapp/lawnchair/studio/Decor;FF)V'
SHAPE = '(Lcom/android/launcher3/model/data/FolderInfo;)I'
ROUND = '(Landroid/content/Context;Z)Z'


def method(code, name, *steps):
    start = code.index(name + ':(')
    body = code[start:code.index('      catches ', start)]
    pos = 0
    for step in steps:
        offset = body.find(step, pos)
        assert offset >= 0, (name, step)
        pos = offset + len(step)
    return body


def public_static(code, name, descriptor):
    start = code.index(name + ':' + descriptor)
    header = code[code.rindex('      access ', 0, start):start]
    assert '(PUBLIC STATIC)' in header or '(PUBLIC STATIC FINAL)' in header, name


def check(apk, tmp):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index):
        dex = apk.extract(f'classes{index}.dex', tmp)
        return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')

    code = dump(7)
    method(code, 'LauncherRootView.dispatchDraw', 'StudioLayer;.draw:', 'invoke-super', '.dispatchDraw:')
    method(code, 'Hotseat.dispatchDraw', 'StudioLayer;.drawDock:', 'invoke-super', '.dispatchDraw:')

    code = dump(11)
    method(code, 'StudioCanvasKt.StyleShelf', 'Art;.getEntries:', 'Art;.OFF:', 'Art;.GLASS:', '.add:')
    # Legacy GLASS remains decodable. The public constructor normalizes it
    # before the renderer, picker, and exporter can observe the design.
    design = code.index('app.lawnchair.studio.Design.<init>:(Lapp/lawnchair/studio/Art;IIIIILapp/lawnchair/studio/Motion;ZI)V')
    method(code[design:], 'Design.<init>', 'Art;.GLASS:', 'Art;.FLOW:', 'Design;.art:')
    for name in ('clearDecor', 'setDecor'):
        method(code, 'StudioStore.' + name, '.apply:', 'PreviewOrnaments;.invalidate:', '.changed$lawnchair:')
    page = method(code, 'app.lawnchair.studio.Page.<init>', 'StudioDust;.<init>:', 'FlowArt;.<init>:')
    assert '.prepareContours:' not in page
    method(code, 'app.lawnchair.studio.Page.stardust', 'StudioDust;.draw:')
    page = method(code, 'app.lawnchair.studio.Page.draw', 'FlowArt;.draw:', '.clipOutPath:')
    assert '.glass:' not in page and '.drawRoundRect:' not in page
    public_static(code, 'Target.round', ROUND)
    method(code, 'Target.round', 'ThemeManager;.getIconShape:', 'ThemeManager;.getFolderShape:',
           'PathShapeDelegate;.getIconShape:', 'IconShape$Circle;', 'ShapeDelegate$Circle;')
    method(code, 'Target.resolveFolderShape', 'FolderArt;.shape:' + SHAPE, 'Target;.round:' + ROUND,
           'or-int/lit8', '#int 16 ')
    method(code, 'Target.copy$default', '.inDock:', 'Target;.copy:')
    method(code, 'Target.copy', 'Target;.<init>:', 'iget ', '.folderShape:I', 'iput ', '.folderShape:I')
    method(code, 'Target.equals', '.folderShape:I', '.folderShape:I', 'if-eq')
    method(code, 'Target.hashCode', '.folderShape:I', 'add-int/2addr')
    method(code, 'StudioLayer.layoutKey', '.getWorkspace:', '.layoutKey$page:', '.getHotseat:',
           '.layoutKey$page:')
    method(code, 'StudioLayer.layoutKey$page', 'FolderInfo;', '.resolveFolderShape:', '.layoutKey$add:')
    method(code, 'StudioLayer.onPreDraw', '.layoutKey:', '.signature:', '.capture$lawnchair$default:',
           '.getId:', '.getKind:', 'StudioStore;.decor:', '.decorations:')
    method(code, 'StudioStore.setDecor', '.apply:', 'StudioRuntime;.changed$lawnchair:')

    method(code, 'StudioRuntime.measure$lawnchair', 'Kind;.FOLDER:', 'FolderIcon;.getStudioBounds:',
           '.getDescendantCoordRelativeToAncestor:', 'Target;.<init>:', 'FolderInfo;',
           '.resolveFolderShape:', 'iput ', '.folderShape:I')
    method(code, 'StudioRuntime.capture$lawnchair', '.capture$collect$default:', '.getHotseat:',
           '.capture$collect$default:', '.studioRegion:', '.measure$lawnchair$default:')
    method(code, 'StudioRuntime.capture$add', '.measure$lawnchair$default:', 'Target;.copy$default:')
    region = method(code, 'StudioRuntime.studioRegion', '.getDragRegion:', '.originalView:',
                    'FolderIcon;', 'Rect;.<init>:', '.getStudioBounds:', '.left:', '.top:', 'Rect;.offset:')
    assert '.setDragRegion:' not in region
    method(code, 'StudioLayer.draw', '.getInDock:', 'if-nez', '.elapsed:', 'div-float', 'DecorRenderer;.draw:')
    method(code, 'StudioLayer.drawDock', '.translate:', '.getInDock:', 'if-eqz', '.elapsed:', 'div-float',
           'DecorRenderer;.draw:')
    method(code, 'StudioRuntime.scenes', 'StudioRuntime;.capture$lawnchair:')
    method(code, 'StudioActivity.Workshop', 'StudioRuntime;.scenes:')
    method(code, 'StudioCanvasKt.StudioScreen$lambda$15$0', 'StudioPreview;.draw:')
    method(code, 'StudioCanvasKt$Study$thumbnail$2$1$1.invokeSuspend', 'StudioPreview;.draw$default:')
    method(code, 'StudioPreview.draw', 'PreviewOrnaments;.draw:', '.getTargets:', '.marker:')
    method(code, 'StudioPreview.marker', '.folderShape:I', 'FolderGlyph;.marker:', 'if-eqz', 'return-void',
           'FolderArt;.rounding:', '.drawRoundRect:')
    method(code, 'DecorEditor.show', 'StudioRuntime;.target:', '.resolveFolderShape:', '.folderShape:I')
    method(code, 'DecorEditor.Preview$lambda$7$0$0', 'Target;.copy$default:', 'DecorRenderer;.draw:')
    method(code, 'ArtRenderer.draw', 'Target;.copy$default:')
    method(code, 'Page.items$lambda$1', 'Target;.copy$default:')

    draw = method(code, 'DecorRenderer.draw', '.isEmpty:', 'Ornament;.NONE:', '.getIntensity:',
                  'if-lez', '.getAnimate:', 'if-eqz', 'Kind;.FOLDER:', 'if-ne', 'move v5, v1',
                  '.getRect:', '.folderShape:I', '.getColor:', 'const/4 v6, #int 0 ',
                  'invoke-static/range', 'FolderArt;.draw:' + DRAW, 'return-void',
                  'DecorRenderer;.brushes:', 'DecorRenderer$Brush;.draw:')
    # Verify that all other kinds actually branch to the original brush.
    jump = re.search(r'if-ne v0, v2, ([0-9a-f]+)', draw)
    assert jump and f'|{jump[1]}: sget-object' in draw
    assert draw.count('FolderArt;.draw:') == 1

    code = dump(17)
    plate = method(code, 'FolderIcon.getStudioBounds', 'ExpandedFolderPreview;.getBounds:',
                   '.mCoverDrawable:', '.iconSizePx:', '.getPaddingTop:', 'Rect;.set:',
                   '.recomputePreviewDrawingParams:', 'PreviewBackground;.getBounds:')
    assert '.scaleRectAboutCenter:' not in plate and '.getPreviewBounds:' not in plate
    method(code, 'FolderIcon.getWorkspaceVisualDragBounds', '.getBounds:', '.getPreviewBounds:')
    method(code, 'FolderIcon.getPreviewBounds', '.getBounds:', '.scaleRectAboutCenter:')

    code = dump(25)
    method(code, 'PreviewOrnaments.<init>', '.getTargets:', 'StudioStore;.decor:')
    method(code, 'PreviewOrnaments.draw', '.version:', '.getTargets:', 'DecorRenderer;.draw:')
    method(code, 'FlowArt.draw', '.translate:', '.drawPath:', '.drawPath:', '.restoreToCount:')
    method(code, 'StudioDust.draw', '.drawPoints:')
    public_static(code, 'FolderGlyph.marker', '(Landroid/graphics/Canvas;Landroid/graphics/RectF;I)Z')
    public_static(code, 'FolderArt.draw', DRAW)
    public_static(code, 'FolderArt.shape', SHAPE)
    public_static(code, 'FolderArt.rounding', '(I)F')
    method(code, 'FolderArt.shape', '.container:', '.spanX:', '.spanY:', '.hasOption:', '.getContents:')
    method(code, 'FolderArt.rounding', '#int 16 ')
    method(code, 'FolderArt.draw', '.getIntensity:', '.save:', '.translate:', '.paint:', '.restoreToCount:')
    method(code, 'FolderSample.<init>', 'StudioRuntime;.target:', 'Target;.getColor:', '.autoColor:',
           'Target;.round:' + ROUND, 'Target;.round:' + ROUND, '.areAnimatorsEnabled:',
           '.isPowerSaveMode:', '.getMotion:', 'Motion;.STATIC:')
    method(code, 'FolderSample.onDraw', '.shape:', 'FolderArt;.rounding:', 'FolderArt;.draw:' + DRAW)
    method(code, 'OrnamentSwatch.draw', 'FolderArt;.rounding:', 'FolderArt;.draw:' + DRAW)
    decoration = method(code, 'FolderOptions$Editor.decorations', 'FolderSample;.color:', 'OrnamentSwatch;.<init>:')
    assert 'Try ' not in decoration and 'Sugerido' not in decoration
    method(code, 'FolderOptions$Editor.tone', '.HSVToColor:', '.swatches:', 'OrnamentSwatch;.setPreviewColor:')
    method(code, 'OrnamentSwatch.setPreviewColor', 'iput ', '.color:', '.invalidateSelf:')

    wheel = 'RadialFolder$WheelPlate.'
    method(code, 'RadialFolder.dispatchTouchEvent', '.dragged:', '.position:', '.drawWheel:')
    method(code, 'RadialFolder.drawWheel', '.setPosition:', '.artwork:', 'WheelPlate;.turned:')
    method(code, wheel + '<init>', '.getAnimate:', '.getMotion:', 'Motion;.STATIC:', '.lastTurn:')
    method(code, wheel + 'turned', 'Motion;.STATIC:', '.uptimeMillis:', 'iput-wide', '.lastTurn:',
           '.moving:', 'if-eqz', '.invalidate:')
    moving = method(code, wheel + 'moving', 'Motion;.STATIC:', 'if-eq ', 'Motion;.DYNAMIC:',
                    'if-eq ', '.uptimeMillis:', '.lastTurn:', 'sub-long', '#int 1250 ', 'cmp-long',
                    'if-gtz', '.isShowing:', '.hasWindowFocus:', '.areAnimatorsEnabled:', 'if-eqz',
                    '.isPowerSaveMode:', 'if-nez')
    # Static motion, an expired interactive window, disabled animations and
    # battery saver must all reach the same false return.
    off = re.search(r'\|([0-9a-f]+): const/4 v\d+, #int 0 ', moving)[1]
    for gate in ('STATIC:', 'cmp-long', 'areAnimatorsEnabled:', 'isPowerSaveMode:'):
        assert re.search(r'if-\w+ [^\n]+, ([0-9a-f]+)', moving.split(gate, 1)[1])[1] == off, gate
    method(code, wheel + 'onDraw', '.moving:', '.angle:', '.rotation:', '.postOnAnimationDelayed:',
           '.stop:', 'FolderArt;.draw:' + DRAW)
    method(code, wheel + 'run', '.moving:', '.invalidate:')
    method(code, wheel + 'stop', '.removeCallbacks:', '.pending:', '.last:')


if __name__ == '__main__':
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        check(apk, tmp)
    print('Folder artwork DEX hooks verified for workspace, dock, drag, Studio, editor and wheel')
