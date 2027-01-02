"""Check the Studio and folder invalidation paths across packaged DEX files."""
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile


art = runpy.run_path(str(Path(__file__).with_name('check-art-apk.py')))
method, public_static = art['method'], art['public_static']


def check(dump):
    code = dump(5)
    public_static(code, 'LawnchairUtilsKt.originalFolderAlpha', '(Landroid/content/Context;)I')
    method(code, 'LawnchairUtilsKt.getFolderPreviewAlpha', '.originalFolderAlpha:', 'SurfaceEffects;.alpha:')
    method(dump(7), 'LauncherRootView.dispatchDraw', 'LiveBackdrop;.begin:', 'SurfaceEffects;.home:',
           'StudioLayer;.draw:', 'LiveBackdrop;.end:', 'invoke-super')
    code = dump(11)
    method(code, 'StudioLayer.refresh$lawnchair', '.styles:', '.clear:', '.signature:', '.artScene:',
           'LiveBackdrop;.rebind:', '.hasDecor$lawnchair:')
    method(code, 'StudioLayer.onPreDraw', '.artScene:', 'if-eqz', '.isInState:', '.isDragging:',
           '.layoutKey:', '.capture$lawnchair$default:', '.artScene:', '.decorations:')
    method(code, 'StudioLayer.draw', '.artScene:', 'LiveBackdrop;.art:', 'DecorRenderer;.draw:')

    code = dump(16)
    method(code, 'SurfaceEffects.save', '.apply:', '.settings:', 'SurfaceEffects;.refresh:')
    method(code, 'SurfaceEffects.refresh', 'LiveBackdrop;.refresh:', '.generation:', '.cache:')
    method(code, 'SurfaceEffects.backdrop', 'SurfaceEffects;.photo:', 'LiveBackdrop;.overlay:')

    code = dump(17)
    method(code, 'PreviewBackground.drawBackground', 'LiveBackdrop;.watch:', '.custom:',
           '.backdrop:', '.getBgColor:', '.setColor:')
    method(code, 'PreviewBackground.getBgColor', 'LiveBackdrop;.revision:', '.surfaceRevision:',
           'if-eq ', '.resolveFolderPreviewColor:', '.mBgColor:', '.mBgColor:')
    method(code, 'ExpandedFolderPreview.draw', '.backdrop:', '.getBgColor:', '.custom:',
           'if-nez', 'LargeFolderPanel;.color:', '.setColor:', 'LargeFolderPanel;.draw:')
    method(code, 'Folder.dispatchDraw', 'LiveBackdrop;.watch:', 'LiveBackdrop;.revision:',
           '.surfaceRevision:', 'if-eq ', '.getFolderBackgroundAlpha:', '.setAlpha:',
           'SurfaceEffects;.round:', 'GradientDrawable;.draw:')

    code = dump(25)
    for name, descriptor in [('watch', '(Landroid/view/View;)V'), ('revision', '()I'),
                             ('rebind', '()V'), ('refresh', '()V')]:
        public_static(code, 'LiveBackdrop.' + name, descriptor)
    method(code, 'LargeFolderPanel.hub', 'WheelBand;.draw:', '.drawCircle:')
    method(code, 'LargeFolderPanel.draw', '.drawPath:', '.rim:', '.hub:', 'RadialFolder;.draw:')
    method(code, 'FolderSample.onDraw', 'FolderScene;.background:', 'FolderGlass;.tint:',
           'FolderScene;.inside:', '.drawPath:', 'FolderArt;.draw:')
    method(code, 'FolderOptions$Editor.select', '.finishName:', 'FolderTabs;.select:', '.render:')
    method(code, 'FolderOptions$Editor.size', '.fits:', 'FolderSizes;.bit:', '.axis:', '.axis:')
    method(code, 'LiveBackdrop$Api31.overlay', 'DockSample;.wallpaperOffset:', '.translate:', '.paint:')
    method(code, 'DockSample.wallpaperOffset', 'Lcom/android/launcher3/folder/Folder;',
           '.getScaleX:', '.getScaleY:', '.getLocationInWindow:', '.getLeft:', '.getScrollX:',
           '.getTop:', '.getScrollY:')
    method(code, 'LiveBackdrop.refresh', '.revision:', '.clear:', '.rebind:')
    method(code, 'LiveBackdrop.rebind', '.surfaces:', '.invalidate:')
    method(code, 'LiveBackdrop.popup', '.isHardwareAccelerated:', '.getRootView:', '.getRootView:',
           '.watch:', 'LiveBackdrop$Api31;.overlay:')


if __name__ == '__main__':
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        def dump(index):
            dex = apk.extract(f'classes{index}.dex', tmp)
            return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
        check(dump)
    print('Studio rebinding, dynamic blur, current folder opacity and tint verified')
