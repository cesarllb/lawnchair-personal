"""Carry the actual v6 folder plate through Studio capture, copies and drawing."""
from pathlib import Path
import sys


studio = 'Lapp/lawnchair/studio/'
target = studio + 'Target;'
kind = studio + 'Kind;'
decor = studio + 'Decor;'
layer = studio + 'StudioLayer;'
runtime = studio + 'StudioRuntime;'
art = 'Lapp/lawnchair/personal/FolderArt;'
launcher = 'Lcom/android/launcher3/'
info = launcher + 'model/data/FolderInfo;'
folder = launcher + 'folder/'
icon = folder + 'FolderIcon;'
background = folder + 'PreviewBackground;'
preview = folder + 'ExpandedFolderPreview;'
theme = launcher + 'graphics/ThemeManager;'
delegate = launcher + 'graphics/ShapeDelegate;'
dagger = launcher + 'util/DaggerSingletonObject;'
path = 'Lapp/lawnchair/icons/shape/PathShapeDelegate;'
drag = launcher + 'dragndrop/DragView;'
drag_object = launcher + 'DropTarget$DragObject;'
context = 'Landroid/content/Context;'
rect = 'Landroid/graphics/Rect;'
rect_f = 'Landroid/graphics/RectF;'
canvas = 'Landroid/graphics/Canvas;'
view = 'Landroid/view/View;'
shape = f'{target}->folderShape:I'
resolve = f'{target}->resolveFolderShape({view}{info})I'


def replace(src, before, after, method=''):
    start = src.index('.method ' + method) if method else 0
    end = src.index('.end method', start) if method else len(src)
    if src.count(before, start, end) != 1:
        raise ValueError(f'Unexpected v6 Studio code in {method}: {before!r}')
    return src[:start] + src[start:end].replace(before, after) + src[end:]


def patch_target(src):
    # Shape belongs to the captured target. It must survive both the inDock
    # copy and the normalized preview copies, without becoming a style key.
    src = replace(src, '# instance fields', '# instance fields\n.field public folderShape:I')
    src = replace(src, '    return-object v1', f'''    iget v0, p0, {shape}
    iput v0, v1, {shape}
    return-object v1''', 'public final copy(')
    cast = f'    check-cast v1, {target}'
    src = replace(src, cast, cast + f'''
    iget v3, p0, {shape}
    iget v4, v1, {shape}
    if-eq v3, v4, :same_shape
    return v2
    :same_shape''', 'public equals(')
    src = replace(src, '    return v0', f'''    iget v2, p0, {shape}
    add-int/2addr v0, v2
    return v0''', 'public hashCode(')

    # The low nibble is FolderArt.shape. Only compact plates can follow
    # the theme. Covers use the app mask, normal folders the folder mask.
    return src + f'''
.method public static round({context}Z)Z
    .locals 2
    sget-object v0, {theme}->INSTANCE:{dagger}
    invoke-virtual {{v0, p0}}, {dagger}->get({context})Ljava/lang/Object;
    move-result-object v0
    check-cast v0, {theme}
    if-eqz p1, :folder
    invoke-virtual {{v0}}, {theme}->getIconShape(){delegate}
    move-result-object v0
    goto :mask
    :folder
    invoke-virtual {{v0}}, {theme}->getFolderShape(){delegate}
    move-result-object v0
    :mask
    instance-of v1, v0, {path}
    if-eqz v1, :native
    check-cast v0, {path}
    invoke-virtual {{v0}}, {path}->getIconShape()Lapp/lawnchair/icons/shape/IconShape;
    move-result-object v0
    instance-of v1, v0, Lapp/lawnchair/icons/shape/IconShape$Circle;
    return v1
    :native
    instance-of v1, v0, {launcher}graphics/ShapeDelegate$Circle;
    return v1
.end method

.method static resolveFolderShape({view}{info})I
    .locals 3
    invoke-static {{p1}}, {art}->shape({info})I
    move-result v0
    if-eqz v0, :folder
    const/4 v1, 0x4
    if-eq v0, v1, :folder
    const/4 v1, 0x1
    if-eq v0, v1, :cover
    const/4 v1, 0x6
    if-ne v0, v1, :done
    :cover
    const/4 v1, 0x1
    goto :mask
    :folder
    const/4 v1, 0x0
    :mask
    invoke-virtual {{p0}}, {view}->getContext(){context}
    move-result-object v2
    invoke-static {{v2, v1}}, {target}->round({context}Z)Z
    move-result v2
    if-eqz v2, :done
    or-int/lit8 v0, v0, 0x10
    :done
    return v0
.end method
'''


def patch_folder(src):
    # getPreviewBounds() pads the 1x1 plate by 1.125 for drag. Use the
    # geometry that dispatchDraw() paints instead. Do not alter hit areas.
    activity = launcher + 'views/ActivityContext;'
    profile = launcher + 'DeviceProfile;'
    manager = folder + 'PreviewItemManager;'
    for member in ('mExpandedPreview', 'mCoverDrawable', 'mActivity',
                   'mPreviewItemManager', 'mBackground'):
        if f'{icon}->{member}:' not in src:
            raise ValueError(f'Missing v6 FolderIcon.{member}')
    return src + f'''
.method public final getStudioBounds({rect})V
    .locals 5
    iget-object v0, p0, {icon}->mExpandedPreview:{preview}
    if-eqz v0, :compact
    invoke-virtual {{v0, p1}}, {preview}->getBounds({rect})V
    return-void

    :compact
    iget-object v0, p0, {icon}->mCoverDrawable:{launcher}icons/FastBitmapDrawable;
    if-eqz v0, :plate
    iget-object v0, p0, {icon}->mActivity:{activity}
    invoke-interface {{v0}}, {activity}->getDeviceProfile(){profile}
    move-result-object v0
    iget v0, v0, {profile}->iconSizePx:I
    invoke-virtual {{p0}}, {view}->getWidth()I
    move-result v1
    sub-int/2addr v1, v0
    div-int/lit8 v1, v1, 0x2
    invoke-virtual {{p0}}, {view}->getPaddingTop()I
    move-result v2
    add-int v3, v1, v0
    add-int v4, v2, v0
    invoke-virtual {{p1, v1, v2, v3, v4}}, {rect}->set(IIII)V
    return-void

    :plate
    iget-object v0, p0, {icon}->mPreviewItemManager:{manager}
    invoke-virtual {{v0}}, {manager}->recomputePreviewDrawingParams()V
    iget-object v0, p0, {icon}->mBackground:{background}
    invoke-virtual {{v0, p1}}, {background}->getBounds({rect})V
    return-void
.end method
'''


def patch_runtime(src):
    measure = 'public final measure$lawnchair('
    src = replace(src, f'{icon}->getWorkspaceVisualDragBounds({rect})V',
                  f'{icon}->getStudioBounds({rect})V', measure)
    src = replace(src, '    return-object v7', f'''    instance-of v5, v1, {info}
    if-eqz v5, :target_ready
    check-cast v1, {info}
    invoke-static {{v0, v1}}, {resolve}
    move-result v5
    iput v5, v7, {shape}
    :target_ready
    return-object v7''', measure)

    # DragPreviewProvider translates the source by half its blur padding
    # minus the source crop's left/top. Keep the drag controller's Rect intact.
    src = replace(src, f'invoke-virtual {{v2}}, {drag}->getDragRegion(){rect}',
                  f'invoke-static {{v2, v15}}, {runtime}->studioRegion({drag}{drag_object}){rect}',
                  'public final capture$lawnchair(')
    return src + f'''
.method private static studioRegion({drag}{drag_object}){rect}
    .locals 5
    invoke-virtual {{p0}}, {drag}->getDragRegion(){rect}
    move-result-object v0
    if-eqz v0, :original
    if-eqz p1, :original
    iget-object v1, p1, {drag_object}->originalView:{launcher}dragndrop/DraggableView;
    instance-of v2, v1, {icon}
    if-eqz v2, :original
    check-cast v1, {icon}
    new-instance v2, {rect}
    invoke-direct {{v2}}, {rect}-><init>()V
    invoke-virtual {{v1, v2}}, {icon}->getStudioBounds({rect})V
    invoke-virtual {{v2}}, {rect}->isEmpty()Z
    move-result v1
    if-nez v1, :original
    invoke-virtual {{p0}}, {view}->getWidth()I
    move-result v3
    invoke-virtual {{v0}}, {rect}->width()I
    move-result v1
    sub-int/2addr v3, v1
    div-int/lit8 v3, v3, 0x2
    iget v1, v0, {rect}->left:I
    sub-int/2addr v3, v1
    invoke-virtual {{p0}}, {view}->getHeight()I
    move-result v4
    invoke-virtual {{v0}}, {rect}->height()I
    move-result v1
    sub-int/2addr v4, v1
    div-int/lit8 v4, v4, 0x2
    iget v1, v0, {rect}->top:I
    sub-int/2addr v4, v1
    invoke-virtual {{v2, v3, v4}}, {rect}->offset(II)V
    return-object v2
    :original
    return-object v0
.end method
'''


def patch_layer(src):
    # FolderInfo options and theme masks can change in place while child
    # identity, dimensions and tag stay identical. Include the full shape.
    anchor = f'    instance-of v5, v4, {launcher}model/data/ItemInfoWithIcon;'
    return replace(src, anchor, f'''    instance-of v5, v4, {info}
    if-eqz v5, :other_item
    check-cast v4, {info}
    invoke-static {{v3, v4}}, {resolve}
    move-result v5
    invoke-static {{p0, v5}}, {layer}->layoutKey$add(Lkotlin/jvm/internal/Ref$LongRef;I)V
    goto :cond_2
    :other_item
''' + anchor, 'private static final layoutKey$page(')


def patch_renderer(src):
    # Reuse all of the existing empty/NONE/intensity and animation gates.
    # Move the thread-local icon brush lookup below the folder dispatch.
    draw = 'public final draw('
    src = replace(src, '    .locals 2', '    .locals 7', draw)
    start = src.index('    sget-object v0, ' + studio + 'DecorRenderer;->brushes:')
    end = src.index(f'    invoke-virtual {{p3}}, {decor}->getAnimate()Z', start)
    brush = src[start:end]
    src = replace(src, brush, '', draw)
    return replace(src, '    :goto_0\n', f'''    :goto_0
    invoke-virtual {{p2}}, {target}->getKind(){kind}
    move-result-object v0
    sget-object v2, {kind}->FOLDER:{kind}
    if-ne v0, v2, :native_brush
    move v5, v1
    move-object v0, p1
    invoke-virtual {{p2}}, {target}->getRect(){rect_f}
    move-result-object v1
    iget v2, p2, {shape}
    invoke-virtual {{p2}}, {target}->getColor()I
    move-result v3
    move-object v4, p3
    const/4 v6, 0x0
    invoke-static/range {{v0 .. v6}}, {art}->draw({canvas}{rect_f}II{decor}FF)V
    return-void

    :native_brush
''' + brush, draw)


def patch_preview(src):
    return replace(src, '    const/high16 v1, 0x3e800000    # 0.25f',
                   f'''    iget v1, p2, {shape}
    invoke-static {{p1, v8, v1}}, Lapp/lawnchair/personal/FolderGlyph;->marker({canvas}{rect_f}I)Z
    move-result v2
    if-eqz v2, :standard_marker
    return-void
    :standard_marker
    invoke-static {{v1}}, {art}->rounding(I)F
    move-result v1''', 'private final marker(')


def patch_editor(src):
    # The native style editor normally takes StudioRuntime.target(view).
    # Carry the same shape if it builds a fallback before the first layout.
    anchor = '    move-object v3, v10'
    return replace(src, anchor, f'''    instance-of v0, v4, {info}
    if-eqz v0, :fallback_ready
    check-cast v4, {info}
    invoke-static {{v6, v4}}, {resolve}
    move-result v0
    iput v0, v10, {shape}
    :fallback_ready
''' + anchor, 'private final show(')


if __name__ == '__main__':
    root = Path(sys.argv[1])
    for dex, owner, patch in (
            (11, target, patch_target),
            (17, icon, patch_folder),
            (11, runtime, patch_runtime),
            (11, layer, patch_layer),
            (11, studio + 'DecorRenderer;', patch_renderer),
            (11, studio + 'StudioPreview;', patch_preview),
            (11, studio + 'DecorEditor;', patch_editor)):
        file = root / f'smali_classes{dex}' / (owner[1:-1] + '.smali')
        file.write_text(patch(file.read_text()))
