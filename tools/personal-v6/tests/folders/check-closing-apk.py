"""Verify that the native folder lifecycle still owns both transition paths."""
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile


method = runpy.run_path(str(Path(__file__).with_name('check-art-apk.py')))['method']


def check(native, personal):
    method(native, 'Folder.animateOpen', '.mIsAnimatingClosed:', '.cancelRunningAnimations:',
           '.mDestroyed:', '.bindItems:', '.prepareWidgetShelf:', '.transition:',
           'Folder$4;.<init>:', '.addAnimationStartListeners:', '.start:')
    tap = native.index('Folder.animateOpen:()V')
    method(native[tap:], 'Folder.animateOpen', 'FolderPopup;.open:', '.openStandard:')
    method(native, 'Folder.openStandard', '.getContents:', '.animateOpen:')
    method(native, 'Folder.centerAboutIcon', 'FolderPresentation;.contextual:', '.boundToRange:',
           '.boundToRange:', '.updateOpenFolderPosition:')
    method(personal, 'FolderPopup.open', '.shape:', 'FolderLook;.apps:', 'FolderPopup;.<init>:', '.show:')
    method(personal, 'FolderPopup.place', '.getStudioBounds:', '.contextual:', '.entrance:', '.showPage:')
    method(personal, 'FolderPopup.showPage', '.clearIcons:', 'LargeFolderGrid;.<init>:', '.iconSize:',
           '.drawSlot:', '.sizeAt:', '.centerX:', '.centerY:')
    method(personal, 'FolderPopup.onStop', '.removeOnAttachStateChangeListener:', '.previewFade:', '.clearIcons:')
    method(personal, 'FolderOptions$Editor.render', 'Editor;.popup:')
    method(native, 'PreviewBackground.setup', '.folderIconSizePx:', 'FolderPopup;.compactSize:',
           '.previewSize:', '.basePreviewOffsetX:', '.basePreviewOffsetY:')
    method(personal, 'FolderPopup.compactSize', '.spanX:', '.spanY:', '.getFolderName:',
           '.topMargin:', '.getMeasuredHeight:')
    method(native, 'Folder.handleClose', '.mIsAnimatingClosed:', '.cancelRunningAnimations:',
           'return-void', '.clearLeaveBehindIfExists:', '.animateClosed:', '.closeComplete:')
    method(native, 'Folder.animateClosed', '.snapToPageImmediately:', '.cancelRunningAnimations:',
           '.transition:', 'Folder$6;.<init>:', '.addAnimationStartListeners:', '.start:')
    method(native, 'Folder.transition', '.mFolderIcon:', '.mShelfHeight:', 'FolderMotion;.create:',
           'if-nez', '.getFolderAnimationManager:', 'FolderAnimationCreator;.createAnimatorSet:')
    for index in (4, 5):
        method(native, f'Folder${index}.onAnimationCancel', '.cancelled:')
        method(native, f'Folder${index}.onAnimationEnd', '.cancelled:', 'if-eqz', 'return-void')
    method(native, 'Folder.closeComplete', '.removeView:', '.removeDropTarget:', '.setTranslationY:',
           '.previewFade:', '.setIconVisible:', 'FolderMotion;.custom:', '.animateDotScale:', '.requestFocus:')
    draw = method(native, 'Folder.dispatchDraw', '.clipPath:', 'GradientDrawable;.draw:',
                  'AbstractFloatingView;.dispatchDraw:', '.restoreToCount:', '.round:',
                  'GradientDrawable;.draw:', 'AbstractFloatingView;.dispatchDraw:')
    assert draw.count('AbstractFloatingView;.dispatchDraw:') == 2
    icon = method(native, 'FolderIcon.dispatchDraw', '.previewFade:', 'if-lez',
                  '.saveLayerAlpha:', '.drawPreviewContent:', '.restoreToCount:', '.drawPreviewContent:')
    assert 'FrameLayout;.dispatchDraw:' not in icon, "Label drawn outside preview fade"
    method(native, 'FolderIcon.drawPreviewContent', 'FrameLayout;.dispatchDraw:',
           '.mBackgroundIsVisible:', 'ExpandedFolderPreview;.draw:', '.drawCoverIcon:',
           'PreviewItemManager;.draw:')
    method(personal, 'FolderMotion.create', '.isExpandedFolder:', '.hasConfiguredVerticalIconSwipeGesture:',
           '.getDescendantRectRelativeToSelf:', '.getStudioBounds:', '.addUpdateListener:',
           'AnimatorSet;.play:', '.addListener:')
    method(personal, 'FolderMotion$1.onAnimationEnd', '.setScaleX:', '.setScaleY:', '.setTranslationX:',
           '.setTranslationY:', '.setPivotX:', '.setPivotY:', '.setAlpha:', '.invalidate:', '.previewFade:', '.setIconVisible:')
    method(native, 'ExpandedFolderPreview.dispose', 'RadialFolder;.dispose:', '.releaseGesture:')
    method(personal, 'RadialFolder.dispose', '.removeOnAttachStateChangeListener:', '.onViewDetachedFromWindow:')
    method(personal, 'RadialFolder.onViewDetachedFromWindow', '.stop:', '.release:', 'RadialFolder$Slot;.clear:')
    method(personal, 'RadialFolder$Slot.clear', 'FolderIcons;.clear:', '.setCallback:')
    assert 'RadialFolder;.returnToIcon:' not in personal


if __name__ == '__main__':
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        def dump(index):
            dex = apk.extract(f'classes{index}.dex', tmp)
            return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
        check(dump(17), dump(25))
    print('Native, expanded, cover and wheel folder transition hooks verified')
