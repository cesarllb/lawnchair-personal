"""Verify the native v6 folder pager and its layout delegates after packaging."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


def ordered(code, name, *steps):
    start = code.index('com.android.launcher3.folder.' + name + ':(')
    body = code[start:code.index('      catches ', start)]
    pos = 0
    for step in steps:
        offset = body.find(step, pos)
        assert offset >= 0, (name, step)
        pos = offset + len(step)
    return body


def check_hooks(code):
    preview = 'ExpandedFolderPreview.'
    page = 'ExpandedFolderPreview$Page.'
    grid = 'ExpandedFolderGrid.'
    ordered(code, 'FolderIcon.onItemsChanged', '.refreshExpandedPreview:', '.updateDotInfo:', '.requestLayout:')
    ordered(code, 'FolderIcon.refreshExpandedPreview', '.dispose:', '.isExpandedFolder:',
            'ExpandedFolderPreview;.<init>:', '.requestLayout:')
    ordered(code, preview + '<init>', 'FolderLook;.large:', 'LargeFolderPanel;.continuousClassic:',
            'if-eqz', 'LargeFolderPanel;.<init>:(IFZ)V',
            'LargeFolderPanel;.configure:', '.mLarge:', 'ExpandedFolderPreview$Page;.<init>:')
    ordered(code, page + '<init>', '.grid:', '.mLarge:', 'if-eqz', 'LargeFolderPanel;.page:(I)',
            '.mLargeGrid:', '.start:', '.visibleCount:', '.scroll:', 'if-nez', '#int 4 ',
            '.min:', '.start:', '.setDrawable:')
    ordered(code, 'PreviewItemManager.setDrawable', '.getMatchingLookupFlag:', '.DESKTOP_ICON_FLAG:',
            '.isVisuallyLessThan:', '.updateIconInBackground:')

    # Each delegated method must still reach the original implementation
    # when the folder has no custom grid.
    for name, native in [('pageCount', '.mPageCount:'), ('start', '.mStart:'),
                         ('visibleCount', '.mVisible:'), ('slotCount', '.mSlots:'),
                         ('centerX', '.rowOf:'), ('centerY', '.rowOf:'),
                         ('iconSize', '.columns:'), ('indexAt', '.mRows:')]:
        body = ordered(code, grid + name, '.mLargeGrid:', 'if-eqz', 'LargeFolderGrid;.' + name + ':',
                       'return v0', native)
        jump = re.search(r'if-eqz v0, ([0-9a-f]+)', body)
        assert jump and body.index('|' + jump[1] + ':') > body.index('return v0'), name

    ordered(code, preview + 'updateBounds', '.pageCount:', 'LargeFolderPanel;.layout:', '.mRadius:',
            '.rewind:', '.mLarge:', 'if-eqz', 'LargeFolderPanel;.clip:', 'goto ', 'Path;.addRoundRect:')
    draw = ordered(code, preview + 'draw', '.mClip:', '.backdrop:', 'LargeFolderPanel;.color:',
                   '.setColor:', 'if-eqz', 'LargeFolderPanel;.draw:', 'goto ', 'Canvas;.drawRoundRect:',
                   '.wheel:', 'goto/16', '.scroll:', 'FolderScroll;.draw:', 'goto/16',
                   '.clipPath:', '.mCurrent:', 'ExpandedFolderPreview$Page;.draw:', '.mIncoming:',
                   'ExpandedFolderPreview$Page;.draw:', '.restoreToCount:', '.drawIndicator:',
                   '.mLargeDropTarget:', '.mClip:', 'LargeFolderDrop;.highlight:', 'return-void')
    assert 'LargeFolderPanel;.rim:' not in draw
    ordered(code, page + 'draw', '.iconSize:', 'move-result v7', '.slotCount:', 'if-ge v3, v0,',
            '.mLargeGrid:', 'if-eqz', 'LargeFolderGrid;.sizeAt:(I)F', 'move-result v7',
            '.centerX:', '.centerY:', '.visibleCount:', '.isPressed:', '.drawIcon:', '.drawOpenButton:',
            '.start:', 'LargeFolderPanel;.badges:')
    ordered(code, page + 'drawOpenButton', '.visibleCount:', '.visibleCount:', '.drawIcon:')

    ordered(code, preview + 'drawBlock', 'and-int/lit8', '.mCurrent:', '.mIncoming:', '.number:',
            'ExpandedFolderPreview$Page;.<init>:', '.mCurrent:', '.mIncoming:', 'ExpandedFolderPreview$Page;.draw:')
    ordered(code, preview + 'releaseGesture', 'FolderScroll;.release:', '.mTracking:')
    ordered(code, preview + 'dispose', 'FolderScroll;.dispose:', '.releaseGesture:')
    ordered(code, preview + 'itemAt', 'FolderScroll;.itemAt:', 'return-object', '.mContent:',
            '.left:', '.top:', '.width:', '.height:', '.rtl:',
            '.appAt:', '.items:', '.get:', 'WorkspaceItemInfo;')
    ordered(code, grid + 'appAt', '.indexAt:', '.mLargeGrid:', 'if-eqz', 'return v0', '.iconSize:')
    ordered(code, preview + 'trackTouch', 'FolderScroll;.intercept:', '.clearPress:', '.itemAt:',
            '.pageCount:', '.contains:',
            '.requestDisallowInterceptTouchEvent:', '.scrollByFinger:', '.settle:')
    ordered(code, preview + 'scrollByFinger', '.rtl:', '.pageCount:', 'ExpandedFolderPreview$Page;.<init>:',
            '.mIncoming:', '.mShift:')
    ordered(code, preview + 'launchPressedItem', '.mCancelClick:', '.mPressedItem:', '.onClickAppShortcut:')


def check_links(native, personal):
    # Verify exact method descriptors and access across the DEX boundary.
    calls = re.findall(r'invoke-(\w+)(?:/range)? .*?Lapp/lawnchair/personal/'
                       r'(LargeFolderGrid|LargeFolderPanel|FolderLook|RadialFolder|FolderScroll);\.([^: ]+):(\S+)', native)
    assert calls
    callback = 'FolderScroll$Pages;'
    assert callback in native and callback + '.drawBlock:(Landroid/graphics/Canvas;IZI)V' in personal
    for opcode, owner, name, descriptor in set(calls):
        key = 'app.lawnchair.personal.' + owner + '.' + name + ':' + descriptor
        start = personal.index(key)
        header = personal[personal.rindex('      access ', 0, start):start]
        assert 'PUBLIC' in header and ('STATIC' in header) == (opcode == 'static'), key


def check(apk, tmp):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index):
        dex = apk.extract(f'classes{index}.dex', tmp)
        return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')

    native = dump(17)
    check_hooks(native)
    check_links(native, dump(25))


if __name__ == '__main__':
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        check(apk, tmp)
    print('Folder layout DEX verified for drawing, clipping, taps, paging, overflow and native fallback')
