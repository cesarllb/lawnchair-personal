"""Use a multi-cell folder's actual plate as its drop zone. Run after nested.py."""
from pathlib import Path
import sys

from nested import base, edit, folder, icon, item, view

workspace = base + 'Workspace;'
layout = base + 'CellLayout;'
preview = folder + 'ExpandedFolderPreview;'
helper = 'Lapp/lawnchair/personal/LargeFolderDrop;'
target = icon + '->mLargeDropTarget:Z'
canvas = 'Landroid/graphics/Canvas;'


def patch_workspace(text):
    # This is the same pair of layout-local coordinates from which Workspace
    # computed distance. Keep the native eligibility and drop-mode checks.
    for method, grid, cell, coords, distance in (
            ('.method private manageFolderFeedback(', 'v0', 'v1', 'v2', 'p1'),
            (f'.method willAddToExistingUserFolder({item}{layout}', 'p2', 'p3', 'v0', 'p4'),
            ('.method addToExistingFolderIfNecessary(', 'p2', 'p3', 'v0', 'p4')):
        old = f'''    invoke-virtual {{{grid}, {cell}}}, {layout}->getFolderCreationRadius([I)F

    move-result v0

    cmpl-float v0, {distance}, v0'''
        text = edit(text, method, old, f'''    iget-object {coords}, p0, {workspace}->mDragViewVisualCenter:[F
    invoke-static {{{grid}, {cell}, {coords}, {distance}}}, {helper}->outside({layout}[I[FF)Z
    move-result v0''')

    # Crossing the internal seam is still the same folder. Update the cell
    # coordinates but do not restart feedback or repeat the TalkBack announcement.
    method = '.method setCurrentDropOverCell(II)V'
    text = edit(text, method, '    .locals 1', '    .locals 2')
    reset = '    .line 2668\n    const/4 v0, 0x0'
    return edit(text, method, reset, f'''    iget-object v0, p0, {workspace}->mDragOverFolderIcon:{icon}
    if-eqz v0, :new_destination
    iget-boolean v1, v0, {target}
    if-eqz v1, :new_destination
    iget-object v1, p0, {workspace}->mDragTargetLayout:{layout}
    if-eqz v1, :new_destination
    invoke-virtual {{v1, p1, p2}}, {layout}->getChildAt(II){view}
    move-result-object v1
    if-eq v1, v0, :goto_0
    :new_destination
{reset}''')


def patch_layout(text):
    # Reordering still works per cell. Adding the full preview's center to
    # each covered cell's origin used to produce even negative reorder radii.
    check = f'    instance-of v1, v0, {base}dragndrop/DraggableView;'
    return edit(text, '.method private getWorkspaceCellVisualCenter(', check, f'''    instance-of v1, v0, {icon}
    if-eqz v1, :ordinary_center
    move-object v1, v0
    check-cast v1, {icon}
    invoke-virtual {{v1}}, {icon}->isExpandedFolder()Z
    move-result v1
    if-nez v1, :cond_0
    :ordinary_center
{check}''')


def patch_icon(text):
    text = text.replace('# instance fields\n', '# instance fields\n.field public mLargeDropTarget:Z\n', 1)
    if text.count('.field public mLargeDropTarget:Z') != 1:
        raise ValueError('Unexpected FolderIcon fields')
    cancel = f'''    iget-object v0, p0, {icon}->mOpenAlarm:{base}Alarm;
    invoke-virtual {{v0}}, {base}Alarm;->cancelAlarm()V'''
    # Do not auto-open a different drop target under the pointer after 800 ms.
    # This hook follows both the normal acceptance and nested-folder guards.
    enter = '    .line 299\n'
    text = edit(text, '.method public onDragEnter(', enter, f'''    invoke-virtual {{p0}}, {icon}->isExpandedFolder()Z
    move-result v0
    if-eqz v0, :compact_enter
    iput-boolean v0, p0, {target}
{cancel}
    invoke-virtual {{p0}}, {icon}->invalidate()V
    return-void
    :compact_enter
{enter}''')
    exit_line = '    .line 353\n'
    text = edit(text, '.method public onDragExit()', exit_line, f'''    iget-boolean v0, p0, {target}
    if-eqz v0, :compact_exit
    const/4 v0, 0x0
    iput-boolean v0, p0, {target}
    invoke-virtual {{p0}}, {icon}->invalidate()V
    return-void
    :compact_exit
{exit_line}''')
    center = f'    .line 601\n    iget-object v0, p0, {icon}->mPreviewItemManager:{folder}PreviewItemManager;'
    text = edit(text, '.method private getLocalCenterForIndex(', center, f'''    invoke-virtual {{p0}}, {icon}->isExpandedFolder()Z
    move-result v0
    if-eqz v0, :compact_center
    invoke-static {{p0, p3}}, {helper}->center({icon}[I)V
    const v0, 0x3eb33333
    return v0
    :compact_center
{center}''')
    # Expanded previews don't use the compact four-icon preview probe.
    # Append via the existing addFolderContent branch once, then fade the drag
    # image into the plate. Keep returned failed drops on their original path.
    test = '    if-ge v3, v10, :cond_1'
    return edit(text, '.method private onDrop(', test, f'''    invoke-virtual {{v0}}, {icon}->isExpandedFolder()Z
    move-result v14
    if-eqz v14, :compact_preview
    const/16 v17, 0x0
    goto :goto_1
    :compact_preview
{test}''')


def patch_preview(text):
    # The wheel and the continuous scroller paint their own items. Skip the
    # paged renderer as before, but share its final drop outline.
    for label in (':render_pages', ':draw_pager'):
        text = edit(text, '.method draw(', f'    return-void\n    {label}',
                    f'    goto/16 :cond_6\n    {label}')
    end = '    .line 192\n    :cond_6\n    return-void'
    return edit(text, '.method draw(', end, f'''    .line 192
    :cond_6
    iget-object v0, p0, {preview}->mIcon:{icon}
    iget-boolean v0, v0, {target}
    if-eqz v0, :done_drop_outline
    iget-object v0, p0, {preview}->mClip:Landroid/graphics/Path;
    iget v1, p0, {preview}->mDensity:F
    invoke-static {{p1, v0, v1}}, {helper}->highlight({canvas}Landroid/graphics/Path;F)V
    :done_drop_outline
    return-void''')


def apply(root):
    ui = root / 'smali_classes7/com/android/launcher3'
    folders = root / 'smali_classes17/com/android/launcher3/folder'
    changes = [(ui / 'Workspace.smali', patch_workspace), (ui / 'CellLayout.smali', patch_layout),
               (folders / 'FolderIcon.smali', patch_icon), (folders / 'ExpandedFolderPreview.smali', patch_preview)]
    patched = [(path, transform(path.read_text())) for path, transform in changes]
    for path, content in patched:
        path.write_text(content)


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
