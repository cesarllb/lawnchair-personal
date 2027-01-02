"""Attach the ring to the expanded folder. Leave both native open actions intact."""
from pathlib import Path
import sys

folder = 'Lcom/android/launcher3/folder/'
preview = folder + 'ExpandedFolderPreview;'
page = folder + 'ExpandedFolderPreview$Page;'
personal = 'Lapp/lawnchair/personal/'
panel = personal + 'LargeFolderPanel;'
wheel = personal + 'RadialFolder;'
grid = personal + 'LargeFolderGrid;'
canvas = 'Landroid/graphics/Canvas;'
event = 'Landroid/view/MotionEvent;'
item = 'Lcom/android/launcher3/model/data/WorkspaceItemInfo;'
drawable = 'Landroid/graphics/drawable/Drawable;'
predicate = 'Ljava/util/function/Predicate;'


def change(text, signature, before, after):
    start = text.index('.method ' + signature + '\n')
    end = text.index('.end method', start)
    block = text[start:end]
    if block.count(before) != 1:
        raise ValueError('Unexpected code in ' + signature + ': ' + before)
    return text[:start] + block.replace(before, after) + text[end:]


def gate(text, signature, action):
    start = text.index('.method ' + signature + '\n')
    line = text.index('    .line ', start)
    head = text[start:line]
    if '.locals 0' in head or '.end method' in head:
        raise ValueError(signature)
    return change(text, signature, head, head + f"""
    iget-object v0, p0, {preview}->mLarge:{panel}
    if-eqz v0, :native_preview
    iget-object v0, v0, {panel}->wheel:{wheel}
    if-eqz v0, :native_preview
    {action}
    :native_preview
""")


def apply(root):
    base = root / 'smali_classes17/com/android/launcher3/folder'
    path = base / 'ExpandedFolderPreview.smali'
    pages = base / 'ExpandedFolderPreview$Page.smali'
    text = path.read_text()
    # The native press lifecycle handles accessibility, center taps, launching
    # and the long press popup. Its cancel branch is needed only during a drag.
    text = gate(text, f'trackTouch({event}Z)Z', f'''invoke-virtual {{v0, p1, p2}}, {wheel}->intercept({event}Z)Z
    move-result v0
    if-eqz v0, :native_preview
    invoke-direct {{p0}}, {preview}->clearPress()V
    const/4 v0, 0x1
    return v0''')
    text = gate(text, f'private itemAt(FF){item}', f'''invoke-virtual {{v0, p1, p2}}, {wheel}->itemAt(FF){item}
    move-result-object v0
    return-object v0''')
    text = gate(text, 'releaseGesture()V', f'invoke-virtual {{v0}}, {wheel}->release()V')
    text = gate(text, 'dispose()V', f'invoke-virtual {{v0}}, {wheel}->dispose()V')
    text = gate(text, f'updateDrawables({predicate})V', f'''invoke-virtual {{v0, p1}}, {wheel}->update({predicate})V
    return-void''')
    text = gate(text, f'owns({drawable})Z', f'''invoke-virtual {{v0, p1}}, {wheel}->owns({drawable})Z
    move-result v0
    return v0''')
    # The custom silhouettes don't include the pager strip in their outlines.
    bounds = 'Landroid/graphics/RectF;'
    signature = 'getBounds(Landroid/graphics/Rect;)V'
    text = change(text, signature, '    .locals 1', '    .locals 2')
    marker = f'    iget-object v0, p0, {preview}->mPlate:{bounds}'
    text = change(text, signature, marker, marker + f'''
    iget-object v1, p0, {preview}->mLarge:{panel}
    if-eqz v1, :keep_plate
    invoke-virtual {{v1, v0}}, {panel}->visualBounds({bounds}){bounds}
    move-result-object v0
    :keep_plate''')
    marker = '    :plate_ready'
    text = change(text, f'draw({canvas})V', marker, marker + f'''
    if-eqz v6, :render_pages
    iget-object v0, v6, {panel}->wheel:{wheel}
    if-eqz v0, :render_pages
    return-void
    :render_pages''')

    # The ring binds only its visible positions. Never load the underlying
    # rectangular page's icons in addition to those seven reusable slots.
    body = pages.read_text()
    marker = '    :native_grid'
    body = change(body, f'constructor <init>({preview}I)V', marker, marker + f'''
    iget-object v0, p1, {preview}->mLarge:{panel}
    if-eqz v0, :load_page
    iget-object v0, v0, {panel}->wheel:{wheel}
    if-eqz v0, :load_page
    return-void
    :load_page''')

    # Keep the iteration counter separate from the app index so the two
    # overlapping layouts can paint frontmost apps last without sorting items.
    draw = f'draw({canvas}FZI)V'
    body = change(body, draw, '    .locals 10', '    .locals 11')
    marker = '    if-ge v3, v0, :cond_3'
    body = change(body, draw, marker, marker + '\n    move v10, v3')
    marker = f'    invoke-virtual {{v0, v3}}, {grid}->sizeAt(I)F'
    body = change(body, draw, marker, f'''    invoke-virtual {{v0, v3}}, {grid}->drawSlot(I)I
    move-result v3
''' + marker)
    body = change(body, draw, '    add-int/lit8 v3, v0, 0x1', '    add-int/lit8 v3, v10, 0x1')
    path.write_text(text)
    pages.write_text(body)


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
