"""Use the selected large-folder layouts in the existing v6 pager."""
from pathlib import Path
import sys


def stubs(root):
    path = root / 'com/android/launcher3/icons/DotRenderer.java'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text('''package com.android.launcher3.icons;
public class DotRenderer {
    public static class DrawParams {
        public int dotColor;
        public boolean leftAlign;
        public float scale;
        public android.graphics.Rect iconBounds;
    }
    public native void draw(android.graphics.Canvas canvas, DrawParams params, int count);
}
''')


if sys.argv[1] == '--stubs':
    stubs(Path(sys.argv[2]))
    sys.exit(0)

root = Path(sys.argv[1]) / 'smali_classes17/com/android/launcher3/folder'
folder = 'Lcom/android/launcher3/folder/'
icon = folder + 'FolderIcon;'
preview = folder + 'ExpandedFolderPreview;'
page = folder + 'ExpandedFolderPreview$Page;'
grid = folder + 'ExpandedFolderGrid;'
personal = 'Lapp/lawnchair/personal/'
tiles = personal + 'LargeFolderGrid;'
panel = personal + 'LargeFolderPanel;'
scroll = personal + 'FolderScroll;'
pages = personal + 'FolderScroll$Pages;'
event = 'Landroid/view/MotionEvent;'
item = 'Lcom/android/launcher3/model/data/WorkspaceItemInfo;'
canvas = 'Landroid/graphics/Canvas;'
paint = 'Landroid/graphics/Paint;'
path = 'Landroid/graphics/Path;'
rect = 'Landroid/graphics/RectF;'
context = 'Landroid/content/Context;'
renderer = 'Lcom/android/launcher3/icons/DotRenderer;'
device = 'Lcom/android/launcher3/DeviceProfile;'
activity = 'Lcom/android/launcher3/views/ActivityContext;'
dot = 'Lcom/android/launcher3/dot/DotInfo;'


def source(type_name):
    return root / (type_name.rsplit('/', 1)[1][:-1] + '.smali')


files = {c: source(c).read_text() for c in (icon, preview, page, grid)}


def replace(owner, before, after, method=''):
    text = files[owner]
    first = text.index('.method ' + method) if method else 0
    end = text.index('.end method', first) if method else len(text)
    if text.count(before, first, end) != 1:
        raise ValueError(f'Unexpected {owner} {method} around {before}')
    files[owner] = text[:first] + text[first:end].replace(before, after) + text[end:]


# Keep the native color lookup outside the drawing path. A global opacity
# override can change without recreating the preview or resetting the pager.
replace(preview, '# instance fields', f'# instance fields\n.field final mLarge:{panel}')
constructor = f'constructor <init>({icon})V'
replace(preview, '    .locals 2', '    .locals 4', constructor)
first_page = f'    new-instance v0, {page}'
replace(preview, first_page, f'''    invoke-static {{p1}}, {personal}FolderLook;->large(Landroid/view/View;)Z
    move-result v0
    if-nez v0, :make_panel
    invoke-static {{p1}}, {panel}->continuousClassic({icon})Z
    move-result v0
    if-eqz v0, :normal_preview
    :make_panel
    invoke-virtual {{p1}}, {icon}->getContext(){context}
    move-result-object v0
    invoke-static {{v0}}, Lapp/lawnchair/util/LawnchairUtilsKt;->getCustomFolderColor({context})I
    move-result v3
    if-nez v3, :custom_plate
    const/4 v3, 0x1
    goto :make_plate
    :custom_plate
    const/4 v3, 0x0
    :make_plate
    iget-object v1, p0, {preview}->mContents:Ljava/util/List;
    invoke-interface {{v1}}, Ljava/util/List;->size()I
    move-result v1
    iget v2, p0, {preview}->mDensity:F
    new-instance v0, {panel}
    invoke-direct {{v0, v1, v2, v3}}, {panel}-><init>(IFZ)V
    invoke-virtual {{v0, p1}}, {panel}->configure({icon})V
    iput-object v0, p0, {preview}->mLarge:{panel}
    :normal_preview
''' + first_page, constructor)

# Install the page before the first start()/visibleCount() lookup. The native
# loader then fetches the right direct icons and up to four overflow previews.
replace(grid, '# instance fields', f'# instance fields\n.field mLargeGrid:{tiles}')
store_grid = f'    iput-object v0, p0, {page}->grid:{grid}'
replace(page, store_grid, store_grid + f'''
    iget-object v1, p1, {preview}->mLarge:{panel}
    if-eqz v1, :native_grid
    invoke-virtual {{v1, p2}}, {panel}->page(I){tiles}
    move-result-object v1
    iput-object v1, v0, {grid}->mLargeGrid:{tiles}
    :native_grid''', 'constructor <init>')

# Continuous blocks have no overflow miniatures. Avoid binding the first
# four items of the following block twice.
replace(page, '    add-int/lit8 v1, v1, 0x4', f'''    iget-object v2, p1, {preview}->mLarge:{panel}
    if-eqz v2, :load_extra
    iget-object v2, v2, {panel}->scroll:{scroll}
    if-nez v2, :direct_only
    :load_extra
    add-int/lit8 v1, v1, 0x4
    :direct_only''', 'constructor <init>')

# Stock drawIcon rounds zero up to a visible pixel. Skip fully hidden rows.
replace(page, '    .line 111', '''    .line 111
    const/4 v0, 0x0
    cmpg-float v0, p5, v0
    if-gtz v0, :draw_visible
    return-void
    :draw_visible''', f'private drawIcon({canvas}IFFF)V')

for name, args, result in [
    ('public pageCount', '', 'I'),
    ('public start', '', 'I'),
    ('public visibleCount', '', 'I'),
    ('public slotCount', '', 'I'),
    ('public centerX', 'IZ', 'F'),
    ('public centerY', 'I', 'F'),
    ('public iconSize', 'FF', 'F'),
    ('indexAt', 'FFZ', 'I'),
]:
    signature = f'{name}({args}){result}'
    start = files[grid].index('.method ' + signature)
    line = files[grid].index('    .line ', start)
    anchor = files[grid][start:line]
    regs = ', '.join(['v0'] + [f'p{i + 1}' for i in range(len(args))])
    replace(grid, anchor, anchor + f'''    iget-object v0, p0, {grid}->mLargeGrid:{tiles}
    if-eqz v0, :native_grid
    invoke-virtual {{{regs}}}, {tiles}->{signature.split()[-1]}
    move-result v0
    return v0
    :native_grid
''', signature)

# iconSize(width, height) initializes the layout once per pass. Resolve the
# per-slot size for both drawIcon and drawOpenButton before the press scale.
next_slot = '    if-ge v3, v0, :cond_3'
replace(page, next_slot, next_slot + f'''
    iget-object v0, p0, {page}->grid:{grid}
    iget-object v0, v0, {grid}->mLargeGrid:{tiles}
    if-eqz v0, :native_size
    invoke-virtual {{v0, v3}}, {tiles}->sizeAt(I)F
    move-result v7
    :native_size''', f'draw({canvas}FZI)V')

# indexAt already rejects overflow groups, padding and unoccupied cells.
hit = '    if-gez v0, :cond_0'
replace(grid, hit, f'''    iget-object v1, p0, {grid}->mLargeGrid:{tiles}
    if-eqz v1, :native_hit
    return v0
    :native_hit
''' + hit, 'appAt(FFFFFZ)I')

# Adapt the original rectangular plate before generating the blur/animation clip.
radius = f'    iput v1, p0, {preview}->mRadius:F'
replace(preview, radius, f'''    iget-object v2, p0, {preview}->mLarge:{panel}
    if-eqz v2, :native_radius
    iget-object v3, p0, {preview}->mPlate:{rect}
    iget-object v4, p0, {preview}->mContent:{rect}
    invoke-virtual {{v2, v3, v4}}, {panel}->layout({rect}{rect})F
    move-result v1
    :native_radius
''' + radius, 'updateBounds(III)V')

# The same path feeds the backdrop and both moving pages during a swipe.
clip = f'    invoke-virtual {{v1, v2, v3, v4, v5}}, {path}->addRoundRect({rect}FFLandroid/graphics/Path$Direction;)V'
replace(preview, clip, f'''    iget-object v0, p0, {preview}->mLarge:{panel}
    if-eqz v0, :native_clip
    invoke-virtual {{v0, v1, v2, v3}}, {panel}->clip({path}{rect}F)V
    goto :clip_ready
    :native_clip
{clip}
    :clip_ready''', 'updateBounds(III)V')

draw = f'draw({canvas})V'
luminance = '    invoke-static {v0}, Landroidx/core/graphics/ColorUtils;->calculateLuminance(I)D'
replace(preview, luminance, f'''    iget-object v6, p0, {preview}->mLarge:{panel}
    if-eqz v6, :native_color
    iget-object v2, p0, {preview}->mIcon:{icon}
    invoke-virtual {{v2}}, {icon}->getContext(){context}
    move-result-object v2
    const-string v3, "folders"
    invoke-static {{v2, v3}}, Lapp/lawnchair/ui/preferences/visual/SurfaceEffects;->custom({context}Ljava/lang/String;)Z
    move-result v2
    if-nez v2, :native_color
    invoke-virtual {{v6, v0}}, {panel}->color(I)I
    move-result v0
    :native_color
''' + luminance, draw)
base = f'    invoke-virtual {{p1, v2, v3, v4, v5}}, {canvas}->drawRoundRect({rect}FF{paint})V'
replace(preview, base, f'''    if-eqz v6, :native_plate
    invoke-virtual {{v6, p1, v2, v3, v5}}, {panel}->draw({canvas}{rect}F{paint})V
    goto :plate_ready
    :native_plate
{base}
    :plate_ready
    if-eqz v6, :draw_pager
    iget-object v0, v6, {panel}->scroll:{scroll}
    if-eqz v0, :draw_pager
    invoke-virtual {{v0, p1, p0, v1}}, {scroll}->draw({canvas}{pages}I)V
    return-void
    :draw_pager''', draw)

# Two adjacent blocks have different parity. Reuse the existing two Page
# fields so that updateDrawables and owns always see the active drawables.
replace(preview, '# annotations', f'.implements {pages}\n\n# annotations')
files[preview] += f'''
.method public drawBlock({canvas}IZI)V
    .locals 3
    and-int/lit8 v1, p2, 0x1
    if-nez v1, :odd
    iget-object v0, p0, {preview}->mCurrent:{page}
    goto :check_block
    :odd
    iget-object v0, p0, {preview}->mIncoming:{page}
    :check_block
    if-eqz v0, :bind
    iget v2, v0, {page}->number:I
    if-eq v2, p2, :draw_block
    :bind
    new-instance v0, {page}
    invoke-direct {{v0, p0, p2}}, {page}-><init>({preview}I)V
    if-nez v1, :save_odd
    iput-object v0, p0, {preview}->mCurrent:{page}
    goto :draw_block
    :save_odd
    iput-object v0, p0, {preview}->mIncoming:{page}
    :draw_block
    const/4 v1, 0x0
    invoke-virtual {{v0, p1, v1, p3, p4}}, {page}->draw({canvas}FZI)V
    return-void
.end method
'''


def scroll_hook(signature, action):
    text = files[preview]
    start = text.index('.method ' + signature + '\n')
    line = text.index('    .line ', start)
    marker = text[start:text.index('\n', line)]
    replace(preview, marker, marker + f'''
    iget-object v0, p0, {preview}->mLarge:{panel}
    if-eqz v0, :normal_pager
    iget-object v0, v0, {panel}->scroll:{scroll}
    if-eqz v0, :normal_pager
    {action}
    :normal_pager''', signature)


scroll_hook(f'trackTouch({event}Z)Z', f'''invoke-virtual {{v0, p1, p2}}, {scroll}->intercept({event}Z)Z
    move-result v0
    if-eqz v0, :normal_pager
    invoke-direct {{p0}}, {preview}->clearPress()V
    const/4 v0, 0x1
    return v0''')
scroll_hook(f'private itemAt(FF){item}', f'''invoke-virtual {{v0, p1, p2}}, {scroll}->itemAt(FF){item}
    move-result-object v0
    return-object v0''')
scroll_hook('releaseGesture()V', f'invoke-virtual {{v0}}, {scroll}->release()V')
scroll_hook('dispose()V', f'invoke-virtual {{v0}}, {scroll}->dispose()V')

# Reuse each existing notification lookup. The initial updateCoverMode also
# refreshes dot info after the first ExpandedFolderPreview has been created.
dots = 'public updateDotInfo()V'
replace(icon, '    .locals 5', '    .locals 7', dots)
reset = '    invoke-virtual {v1}, Lcom/android/launcher3/dot/FolderDotInfo;->reset()V'
replace(icon, reset, reset + f'''
    const/4 v5, 0x0
    iget-object v6, p0, {icon}->mExpandedPreview:{preview}
    if-eqz v6, :reset_done
    iget-object v5, v6, {preview}->mLarge:{panel}
    if-eqz v5, :reset_done
    iget-object v1, p0, {icon}->mActivity:{activity}
    invoke-interface {{v1}}, {activity}->getDeviceProfile(){device}
    move-result-object v1
    iget v1, v1, {device}->iconSizePx:I
    iget-object v6, p0, {icon}->mDotRenderer:{renderer}
    invoke-virtual {{v5, v6, v1}}, {panel}->reset({renderer}I)V
    :reset_done''', dots)
record = f'    invoke-virtual {{v3, v4}}, Lcom/android/launcher3/dot/FolderDotInfo;->addDotInfo({dot})V'
replace(icon, record, record + f'''
    if-eqz v5, :recorded
    const/4 v6, 0x0
    if-eqz v4, :record
    invoke-virtual {{v4}}, {dot}->getNotificationCount()I
    move-result v6
    :record
    invoke-virtual {{v5, v6}}, {panel}->record(I)V
    :recorded''', dots)

# Move the dot pass inside each animated page. Keep the aggregate dot for
# all other folder types and for the system's separate drag preview.
dispatch = f'protected dispatchDraw({canvas})V'
replace(icon, '    .locals 1', '    .locals 3', dispatch)
show = f'    invoke-virtual {{v0, p1}}, {preview}->draw({canvas})V'
replace(icon, show, f'''    iget-object v1, v0, {preview}->mLarge:{panel}
    if-eqz v1, :native_dots
    iget-boolean v2, p0, {icon}->mForceHideDot:Z
    if-eqz v2, :visible_dots
    const/4 v2, 0x0
    goto :scale_dots
    :visible_dots
    iget v2, p0, {icon}->mDotScale:F
    :scale_dots
    iput v2, v1, {panel}->scale:F
    invoke-virtual {{v0, p1}}, {preview}->draw({canvas})V
    return-void
    :native_dots
''' + show, dispatch)

# Page.draw has finished using v0..v5. Both the outgoing and incoming page
# keep their own start index, shift and RTL direction during a swipe.
replace(page, '    return-void', f'''    iget-object v0, p0, {page}->this$0:{preview}
    iget-object v0, v0, {preview}->mLarge:{panel}
    if-eqz v0, :page_done
    move-object v1, p1
    iget-object v2, p0, {page}->grid:{grid}
    invoke-virtual {{v2}}, {grid}->start()I
    move-result v3
    iget-object v2, v2, {grid}->mLargeGrid:{tiles}
    move v4, p2
    move v5, p3
    invoke-virtual/range {{v0 .. v5}}, {panel}->badges({canvas}{tiles}IFZ)V
    :page_done
    return-void''', f'draw({canvas}FZI)V')

for owner, text in files.items():
    source(owner).write_text(text)
