"""Enable folder-in-folder drops only for the desktop. Generic item and app-pair paths
must never treat a FolderInfo as an ItemInfoWithIcon or launch its cell as a FolderIcon.
"""
from pathlib import Path
import sys

base = 'Lcom/android/launcher3/'
folder = base + 'folder/'
icon, pager, manager = [folder + s + ';' for s in ('FolderIcon', 'FolderPagedView', 'PreviewItemManager')]
info, item = [base + 'model/data/' + s + ';' for s in ('FolderInfo', 'ItemInfo')]
bubble = base + 'BubbleTextView;'
bitmap = base + 'icons/FastBitmapDrawable;'
nested = 'Lapp/lawnchair/personal/NestedFolders;'
view = 'Landroid/view/View;'
ctx = 'Landroid/content/Context;'
drag = base + 'DropTarget$DragObject;'


def edit(text, signature, before, after):
    i = text.index(signature)
    j = text.index('.end method', i)
    if text.count(before, i, j) != 1:
        raise ValueError(f'Unexpected {signature} at {before!r}')
    return text[:i] + text[i:j].replace(before, after) + text[j:]


def before_line(text, signature, patch):
    start = text.index(signature)
    line = text.index('    .line ', start)
    if line > text.index('.end method', start):
        raise ValueError(signature)
    return text[:line] + patch + text[line:]


def workspace(text):
    # Keep temporary-cell, radius and explicit hover gates from Workspace. Never
    # mark a folder as a shortcut, or let dropping a shortcut create a cycle.
    method = f'.method willAddToExistingUserFolder({item}{view})Z'
    guard = '    if-nez v0, :cond_0'
    text = edit(text, method, guard, guard + f'''
    instance-of v0, p1, {info}
    if-nez v0, :cond_0''')
    accept = f'    invoke-virtual {{v0, p1}}, {icon}->acceptDrop({item})Z'
    text = edit(text, method, accept, f'''    instance-of v2, p1, {info}
    if-eqz v2, :ordinary_hover
    invoke-static {{v0, p1}}, {nested}->hover({icon}{item})Z
    move-result v2
    return v2
    :ordinary_hover
''' + accept)

    # Package removals are persistent. Do not prune on transient model rebind.
    at = f'    invoke-virtual {{v10}}, {info}->getContents()Ljava/util/ArrayList;'
    text = edit(text, '.method public removeItemsByMatcher(', at, f"""
    if-eqz p2, :ordinary_removal
    invoke-static {{v9, p1}}, Lapp/lawnchair/personal/NestedPanel;->prune({icon}Ljava/util/function/Predicate;)V
    :ordinary_removal
""" + at)
    # The normal drop path casts a dragged item to WorkspaceItemInfo. Commit the
    # move with the actual workspace model instance and let DragController clean up.
    accept = f'    invoke-virtual {{v3, v4}}, {icon}->acceptDrop({item})Z'
    return edit(text, '.method addToExistingFolderIfNecessary(', accept, f'''    instance-of v5, v4, {info}
    if-eqz v5, :ordinary_drop
    if-nez p6, :cond_3
    invoke-static {{p1, v3, v4}}, {nested}->drop({view}{icon}{item})Z
    move-result v4
    if-eqz v4, :cond_3
    iput-boolean v1, p5, {drag}->deferDragViewCleanupPostAnimation:Z
    return v2
    :ordinary_drop
''' + accept)


def hover(text):
    # Animate the accept background without opening an external app drag.
    accept = f'    invoke-direct {{p0, p1}}, {icon}->willAcceptItem({item})Z'
    accept += '\n\n    move-result v0'
    return edit(text, f'.method public onDragEnter({item})V', accept, f'''    instance-of v0, p1, {info}
    if-eqz v0, :ordinary_enter
    invoke-static {{p0, p1}}, {nested}->hover({icon}{item})Z
    move-result v0
    if-nez v0, :nested_enter
    return-void
    :ordinary_enter
''' + accept + '''
    :nested_enter''')


def preview(text):
    ordinary = f'    instance-of v1, p2, {base}model/data/WorkspaceItemInfo;'
    return edit(text, '.method public setDrawable(', ordinary, f'''    instance-of v1, p2, {info}
    if-eqz v1, :ordinary_preview
    move-object v1, p2
    check-cast v1, {info}
    iget-object v3, p0, {manager}->mContext:{ctx}
    invoke-static {{v3, v1, v0}}, {nested}->badge({ctx}{info}I){bitmap}
    move-result-object v3
    iput-object v3, p1, {folder}PreviewItemDrawingParams;->drawable:Landroid/graphics/drawable/Drawable;
    const/4 v2, 0x0
    goto :goto_0
    :ordinary_preview
''' + ordinary)


def cells(text):
    # Preserve BubbleTextView for native animation, page reorder and label layout.
    method = '.method public createNewView('
    route = f'    instance-of v1, p1, {base}model/data/AppPairInfo;'
    text = edit(text, method, route, f'''    instance-of v1, p1, {info}
    if-eqz v1, :ordinary_cell
    invoke-virtual {{p0}}, {pager}->getContext(){ctx}
    move-result-object v1
    invoke-static {{v1}}, Landroid/view/LayoutInflater;->from({ctx})Landroid/view/LayoutInflater;
    move-result-object v1
    sget v2, {base}R$layout;->folder_application:I
    invoke-virtual {{v1, v2, v0}}, Landroid/view/LayoutInflater;->inflate(ILandroid/view/ViewGroup;){view}
    move-result-object v0
    check-cast v0, {bubble}
    iget-object v1, p0, {pager}->mFolder:{folder}Folder;
    move-object v2, p1
    check-cast v2, {info}
    invoke-static {{v0, v1, v2}}, {nested}->bind({bubble}{folder}Folder;{info})V
    goto/16 :nested_cell
    :ordinary_cell
''' + route)
    focus = f'    iget-object v1, p0, {pager}->mFocusIndicatorHelper:'
    text = edit(text, method, focus, '    :nested_cell\n' + focus)
    cache = f'    iget-object v6, p0, {pager}->mViewCache:'
    return edit(text, '.method public unbindItems(', cache, f'''    invoke-virtual {{v5}}, {view}->getTag()Ljava/lang/Object;
    move-result-object v6
    instance-of v6, v6, {info}
    if-nez v6, :cond_0
''' + cache)


def apply(root):
    # Developers can still export flat Launcher XML. Its schema has no nested
    # folder tag, so write descendants into the outer folder for that export only.
    export = Path(root) / 'smali_classes4/com/android/launcher3/util/LayoutImportExportHelper.smali'
    builder = base + 'util/LauncherLayoutBuilder$FolderBuilder;'
    call = f'    invoke-virtual {{v0, v3}}, {base}util/LauncherLayoutBuilder$ItemTarget;->putFolder(Ljava/lang/String;){builder}\n\n    move-result-object v3'
    export.write_text(edit(export.read_text(), '.method private final addItem(', call, f'''    instance-of v4, v0, {builder}
    if-eqz v4, :export_root
    move-object v3, v0
    check-cast v3, {builder}
    goto :export_children
    :export_root
''' + call + '''
    :export_children'''))
    # Keyboard shortcuts can bypass the view accessibility delegate. A nested
    # cell has its own extract action, never the shortcut-only moveToWorkspace.
    a11y = Path(root) / 'smali_classes9/com/android/launcher3/accessibility/LauncherAccessibilityDelegate.smali'
    text = a11y.read_text()
    for sig, deny in [('getSupportedActions', 'return-void'), ('performAction', 'const/4 v0, 0x0\n    return v0')]:
        text = before_line(text, f'.method protected {sig}({view}{item}', f'''    instance-of v0, p2, {info}
    if-eqz v0, :ordinary_actions
    iget v0, p2, {item}->container:I
    if-ltz v0, :ordinary_actions
    {deny}
    :ordinary_actions
''')
    a11y.write_text(text)
    # Quickstep would otherwise replace the child click listener with one
    # that casts all FolderInfo views to FolderIcon (the cell is a BubbleTextView).
    taskbar = Path(root) / 'smali_classes9/com/android/launcher3/taskbar/TaskbarActivityContext.smali'
    taskbar.write_text(before_line(taskbar.read_text(), '.method private synthetic lambda$expandFolder$23(', f"""
    instance-of v0, p1, {info}
    if-eqz v0, :ordinary_taskbar
    const/4 v0, 0x0
    return v0
    :ordinary_taskbar
"""))
    ui = Path(root) / 'smali_classes7/com/android/launcher3'
    folders = Path(root) / 'smali_classes17/com/android/launcher3/folder'
    for path, change in [(ui/'Workspace.smali', workspace), (folders/'FolderIcon.smali', hover),
                         (folders/'FolderPagedView.smali', cells), (folders/'PreviewItemManager.smali', preview)]:
        path.write_text(change(path.read_text()))
    path = ui/'BubbleTextView.smali'
    path.write_text(path.read_text() + f'''
.method public setNestedIcon({bitmap})V
    .locals 0
    invoke-virtual {{p0, p1}}, {bubble}->setIcon({bitmap})V
    return-void
.end method
''')
    # The ordinary delete and one-item-collapse code removes only one level.
    path = ui/'DeleteDropTarget.smali'
    text = path.read_text()
    for sig in ['.method protected supportsDrop(', '.method private supportsAccessibilityDrop(']:
        text = before_line(text, sig, f'''    invoke-static {{p1}}, {nested}->containsFolder({item})Z
    move-result v0
    if-eqz v0, :ordinary_target
    const/4 v0, 0x0
    return v0
    :ordinary_target
''')
    path.write_text(text)
    path = ui/'Launcher.smali'
    sig = f'.method public removeItem({view}{item}ZLjava/lang/String;)Z'
    path.write_text(before_line(path.read_text(), sig, f'''    if-eqz p3, :ordinary_remove
    invoke-static {{p2}}, {nested}->containsFolder({item})Z
    move-result v0
    if-eqz v0, :ordinary_remove
    const/4 v0, 0x0
    return v0
    :ordinary_remove
'''))
    path = folders/'Folder.smali'
    source = before_line(path.read_text(), '.method public startDrag(', f"""
    invoke-virtual {{p1}}, {view}->getTag()Ljava/lang/Object;
    move-result-object v0
    instance-of v0, v0, {info}
    if-eqz v0, :ordinary_drag
    const/4 v0, 0x0
    return v0
    :ordinary_drag
""")
    path.write_text(before_line(source, '.method replaceFolderWithFinalItem()', f'''    iget-object v0, p0, {folder}Folder;->mInfo:{info}
    invoke-static {{v0}}, {nested}->containsFolder({item})Z
    move-result v0
    if-eqz v0, :ordinary_replace
    return-void
    :ordinary_replace
'''))


if __name__ == '__main__':
    apply(sys.argv[1])
