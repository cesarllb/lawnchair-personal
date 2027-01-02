"""Verify desktop folder drop routing and cross-DEX descriptors in an APK or DEX directory."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


LAUNCHER = 'com.android.launcher3.'
WORKSPACE = LAUNCHER + 'Workspace.'
ICON = LAUNCHER + 'folder.FolderIcon.'
DROP = 'app.lawnchair.personal.LargeFolderDrop.'
ITEM = 'Lcom/android/launcher3/model/data/ItemInfo;'
CELL = 'Lcom/android/launcher3/CellLayout;'
DRAG = 'Lcom/android/launcher3/DropTarget$DragObject;'
OUTSIDE = 'LargeFolderDrop;.outside:(' + CELL + '[I[FF)Z'


def method(code, name, *steps, args=''):
    # Use the method definition, never a call site or a similarly named overload.
    signature = '] ' + name + ':(' + args
    start = code.find(signature)
    assert start >= 0, signature
    body = code[start:code.index('      catches ', start)]
    pos = 0
    for step in steps:
        match = body.find(step, pos)
        assert match >= 0, (name, step)
        pos = match + len(step)
    return body


def check_outline(draw):
    # Inspect actual relative instruction offsets: the helper can be present
    # but unreachable when the radial and scrolling branches exit early.
    ops = re.findall(r'\|([0-9a-f]+): ([^\n]+)', draw)
    def index(needle):
        return next(i for i, (_, text) in enumerate(ops) if needle in text)
    gate = index('FolderIcon;.mLargeDropTarget:Z')
    entry, load = ops[gate - 1]
    assert 'ExpandedFolderPreview;.mIcon:' in load
    wheel = index('LargeFolderPanel;.wheel:')
    assert ops[wheel + 1][1].startswith('if-eqz ')
    scroll = index('FolderScroll;.draw:')
    assert wheel < index('LargeFolderPanel;.scroll:') < scroll < gate
    for branch, jump in (('radial', wheel + 2), ('continuous', scroll + 1)):
        text = ops[jump][1]
        assert re.match(r'goto(?:/16|/32)? ' + entry + r'\b', text), (branch, text, entry)


def check(path, tmp):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index, *classes):
        filename = f'classes{index}.dex'
        if path.is_dir():
            dex = path / filename
        else:
            with zipfile.ZipFile(path) as apk:
                dex = apk.extract(filename, tmp)
        code = subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
        prefixes = tuple("'L" + cls.replace('.', '/') + ";'" for cls in classes)
        return ''.join(c for c in code.split('Class descriptor  : ') if c.startswith(prefixes))

    workspace = dump(7, LAUNCHER + 'CellLayout', LAUNCHER + 'Workspace')
    folders = dump(17, ICON[:-1], LAUNCHER + 'folder.Folder', LAUNCHER + 'folder.ExpandedFolderPreview')
    helper = dump(25, DROP[:-1])

    # Hover, acceptance from another drag source and actual delivery must use
    # the same mapped visual center. A stale radius check in any one loses drops.
    hover = method(workspace, WORKSPACE + 'manageFolderFeedback', '.mDragViewVisualCenter:', OUTSIDE,
                   '.willAddToExistingUserFolder:', 'FolderIcon;.onDragEnter:', '.setDragMode:')
    accept = method(workspace, WORKSPACE + 'willAddToExistingUserFolder', '.mDragViewVisualCenter:',
                    OUTSIDE, '.getChildAt:', '.willAddToExistingUserFolder:', args=ITEM + CELL + '[IF)Z')
    commit = method(workspace, WORKSPACE + 'addToExistingFolderIfNecessary', '.mDragViewVisualCenter:',
                    OUTSIDE, '.getChildAt:', '.mAddToExistingFolderOnDrop:', 'NestedFolders;.drop:',
                    '.deferDragViewCleanupPostAnimation:', 'FolderIcon;.acceptDrop:', 'FolderIcon;.onDrop:',
                    '.getParentCellLayoutForView:', '.removeView:')
    for body in (hover, accept, commit):
        assert body.count(OUTSIDE) == 1 and '.getFolderCreationRadius:' not in body
    method(workspace, LAUNCHER + 'CellLayout.getWorkspaceCellVisualCenter',
           '.getChildAt:', 'FolderIcon;.isExpandedFolder:', 'if-nez',
           '.getWorkspaceVisualDragBounds:', '.cellToCenterPoint:')
    method(workspace, WORKSPACE + 'setCurrentDropOverCell', '.mDragOverFolderIcon:',
           '.mLargeDropTarget:Z', '.getChildAt:', 'if-eq ', '.setDragMode:')
    method(workspace, WORKSPACE + 'willCreateUserFolder', '.getFolderCreationRadius:',
           args=ITEM + CELL + '[IFZ)Z')
    method(workspace, WORKSPACE + 'willAddToExistingUserFolder', 'Folder;.willAccept:',
           '.useTmpCoords:', '.getTmpCellX:', '.getTmpCellY:', 'NestedFolders;.hover:',
           'FolderIcon;.acceptDrop:', args=ITEM + 'Landroid/view/View;)Z')
    method(workspace, WORKSPACE + 'onDragOver', '.getDistanceFromWorkspaceCellVisualCenter:',
           '.manageFolderFeedback:', '.manageReorderOnDragOver:')
    method(workspace, WORKSPACE + 'onDragExit', '.mDragMode:', '.mAddToExistingFolderOnDrop:')
    method(workspace, WORKSPACE + 'acceptDrop', '.mAddToExistingFolderOnDrop:',
           '.willAddToExistingUserFolder:', '.performReorder:')
    for route in ('onDrop', 'onDropExternal'):
        method(workspace, WORKSPACE + route, '.createUserFolderIfNecessary:',
               '.addToExistingFolderIfNecessary:', '.performReorder:')

    # Expanded targets highlight without waiting for the compact-folder alarm.
    method(folders, ICON + 'onDragEnter', '.isDestroyed:', 'NestedFolders;.hover:', '.willAcceptItem:',
           '.isExpandedFolder:', '.mLargeDropTarget:Z', 'Alarm;.cancelAlarm:', '.invalidate:',
           'return-void', '.animateToAccept:', 'Alarm;.setAlarm:')
    exit_body = method(folders, ICON + 'onDragExit', '.mLargeDropTarget:Z')
    assert 'Alarm;.cancelAlarm:' in exit_body
    assert re.search(r'const/4 (v\d+), #int 0 .*?iput-boolean \1, [^\n]+\.mLargeDropTarget:Z',
                     exit_body, re.S), 'stale drop highlight after exit'
    draw = method(folders, LAUNCHER + 'folder.ExpandedFolderPreview.draw', '.mLargeDropTarget:Z',
                  '.mClip:', 'LargeFolderDrop;.highlight:')
    check_outline(draw)
    method(folders, ICON + 'getStudioBounds', 'ExpandedFolderPreview;.getBounds:')
    method(folders, ICON + 'getLocalCenterForIndex', 'LargeFolderDrop;.center:',
           'PreviewItemManager;.computePreviewItemDrawingParams:')

    # Keep the native model write, app factory, validity checks and cleanup.
    method(folders, ICON + 'acceptDrop', '.isDestroyed:', '.willAcceptItem:')
    method(folders, ICON + 'willAcceptItem', 'Folder;.willAccept:', 'Folder;.isOpen:')
    method(folders, ICON + 'onDrop', '.makeWorkspaceItem:', 'Folder;.notifyDrop:',
           'FolderIcon;.onDrop:(' + ITEM, args=DRAG + 'Z)V')
    method(folders, ICON + 'onDrop', 'Folder;.addFolderContent:', '.getLocalCenterForIndex:',
           'DragLayer;.animateView:', args=ITEM + DRAG)
    method(folders, LAUNCHER + 'folder.Folder.addFolderContent', '.willAccept:', '.updateRankAndPos:',
           '.addOrMoveItemInDatabase:', '.notifyItemModified:', 'FolderIcon;.onItemsChanged:', args=ITEM + 'IZ)V')

    outside = method(helper, DROP + 'outside', 'CellLayout;.getChildAt:', 'FolderIcon;.isExpandedFolder:')
    assert 'CellLayout;.getFolderCreationRadius:([I)F' in outside
    assert outside.count('LargeFolderDrop;.local:') == 2
    local = method(helper, DROP + 'local', '.getMatrix:', 'Matrix;.invert:', 'Matrix;.mapPoints:')
    plate = method(helper, DROP + 'plate', 'FolderIcon;.getStudioBounds:', '.isEmpty:', '.getFolderName:')
    method(helper, DROP + 'center', '.plate:', '.centerX:', '.centerY:')
    highlight = method(helper, DROP + 'highlight', 'Canvas;.drawPath:')
    for token in ('new-instance', 'new-array', '.requestLayout:'):
        assert token not in outside + local + plate + highlight, token

    links = re.findall(r'invoke-static(?:/range)? .*?LargeFolderDrop;\.([^\s]+)', workspace + folders)
    assert {link.partition(':')[0] for link in links} == {'outside', 'center', 'highlight'}
    for link in links:
        assert '] ' + DROP + link in helper, link
    print('PASS large folder drops DEX 7/17/25: hover, radial/scroll outline, hit test, native acceptance, commit and animation')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as directory:
        check(Path(sys.argv[1]), directory)
