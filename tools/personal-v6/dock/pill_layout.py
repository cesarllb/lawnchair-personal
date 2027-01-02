"""Use the same search-slot geometry as native Hotseat for the v6 APK."""
from pathlib import Path
import sys

hotseat = Path(sys.argv[1]) / 'smali_classes7/com/android/launcher3/Hotseat.smali'
text = hotseat.read_text()
pill = 'Lapp/lawnchair/personal/PillSlot;'
view = 'Landroid/view/View;'
host = 'Lcom/android/launcher3/Hotseat;'


def patch(method, before, after):
    global text
    start = text.index(method)
    stop = text.index('.end method', start)
    if text.count(before, start, stop) != 1:
        raise ValueError('Unexpected search slot in ' + method)
    text = text[:start] + text[start:stop].replace(before, after) + text[stop:]


# v2 is the fresh padding Rect. Adjust it before Hotseat.setPadding so the
# pager and touch dispatch share the same icon area. v3..v6 are filled
# immediately afterwards with the four resulting padding values.
search = 'Lapp/lawnchair/personal/SearchPill;'
grid = 'Lcom/android/launcher3/DeviceProfile;'
device = 'Lcom/android/launcher3/deviceprofile/DeviceProperties;'
profile = 'Lcom/android/launcher3/deviceprofile/HotseatProfile;'
rect = 'Landroid/graphics/Rect;'
padding = f'    iget v3, v2, {rect}->left:I'
patch('.method public setInsets(Landroid/graphics/Rect;)V', padding, f'''
    iget-object v3, p0, {host}->mQsb:{view}
    instance-of v4, v3, {search}
    if-eqz v4, :pill_padding_done
    check-cast v3, {search}
    const/4 v4, -0x1
    iget-boolean v5, v1, {grid}->isQsbInline:Z
    if-nez v5, :pill_insets
    invoke-virtual {{v1}}, {grid}->isVerticalBarLayout()Z
    move-result v5
    if-nez v5, :pill_insets
    invoke-virtual {{v1}}, {grid}->getDeviceProperties(){device}
    move-result-object v5
    invoke-virtual {{v5}}, {device}->isPhone()Z
    move-result v6
    if-eqz v6, :pill_insets
    invoke-virtual {{v5}}, {device}->isLandscape()Z
    move-result v6
    if-nez v6, :pill_insets
    invoke-virtual {{v1}}, {grid}->getQsbOffsetY()I
    move-result v4
    :pill_insets
    invoke-virtual {{v1}}, {grid}->getHotseatProfile(){profile}
    move-result-object v5
    invoke-virtual {{v5}}, {profile}->getQsbHeight()I
    move-result v5
    invoke-static {{v3, p1, v2, v4, v5}}, {pill}->insets({search}{rect}{rect}II)V
    :pill_padding_done
''' + padding)

# The last MeasureSpec has consumed v15 (EXACTLY). Reuse it for the inline flag.
patch('.method protected onMeasure(II)V',
      f'    invoke-virtual {{v13, v14, v0}}, {view}->measure(II)V',
      '    iget-boolean v15, v7, Lcom/android/launcher3/DeviceProfile;->isQsbInline:Z\n'
      f'    invoke-static {{v13, v14, v0, v15}}, {pill}->measure({view}IIZ)V')

# Preserve the native slot coordinates, particularly on inline RTL layouts.
layout = '.method protected onLayout(ZIIII)V'
patch(layout, f'    invoke-virtual {{v11}}, {view}->getMeasuredWidth()I',
      f'    invoke-static {{v11}}, {pill}->width({view})I')
patch(layout, f'    invoke-virtual {{v2, v14, v1, v13, v15}}, {view}->layout(IIII)V',
      f'    invoke-static {{v2, v14, v1, v13, v15}}, {pill}->layout({view}IIII)V')
# A stacked QuickBar is already a 48dp touch target. The native 64dp widget
# dimensions would add transparent touch regions above and below the capsule.
quick = 'Lapp/lawnchair/personal/QuickGeometry;'
height = f"""    invoke-virtual {{v7}}, {grid}->getHotseatProfile(){profile}

    move-result-object v17

    invoke-virtual/range {{v17 .. v17}}, {profile}->getQsbHeight()I

    move-result v0"""
patch('.method protected onMeasure(II)V', height, f"""    iget-object v0, v7, {grid}->quickGeometry:{quick}
    if-eqz v0, :native_slot_height
    iget v0, v0, {quick}->height:I
    goto :slot_height_ready
    :native_slot_height
{height}
    :slot_height_ready""")

# v11 held the measured width, which has already been added into right (v13).
position = f'    invoke-static {{v2, v14, v1, v13, v15}}, {pill}->layout({view}IIII)V'
patch(layout, position, f"""    iget-object v11, v7, {grid}->quickGeometry:{quick}
    if-eqz v11, :native_slot_layout
    invoke-virtual {{v11, v2, v14, v13}}, {quick}->layout({view}II)V
    return-void
    :native_slot_layout
{position}""")
hotseat.write_text(text)
