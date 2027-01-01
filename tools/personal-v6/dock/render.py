"""Give the real and preview Hotseat a single live dock background."""
from pathlib import Path
import sys

hotseat = Path(sys.argv[1]) / "smali_classes7/com/android/launcher3/Hotseat.smali"
text = hotseat.read_text()
host = 'Lcom/android/launcher3/Hotseat;'
context = 'Landroid/content/Context;'
view = 'Landroid/view/View;'
entry = 'Lapp/lawnchair/ui/preferences/components/colorpreference/ColorPreferenceEntry;'
option = 'Lapp/lawnchair/theme/color/ColorOption;'
personal = 'Lapp/lawnchair/personal/'
start = text.index('.method private setUpBackground()V')
end = text.index('.end method', start) + len('.end method')
original = text[start:end]


def segment(begin, stop):
    a = original.index(begin)
    return original[a:original.index(stop, a)]


# Keep the actual v6 preference readers and their storage units. Read the
# legacy switch and alpha only for migration. Off still installs a drawable
# so a change from the editor can enable it without rebuilding the launcher.
enabled = segment('.method private setUpBackground()V', '    const-string v1, "dock"')
opacity = segment('    iget-object v2, p0, ' + host + '->preferenceManager:', '    .line 216')
color = segment('    iget-object v0, p0, ' + host + '->preferenceManager2:', '    .line 215')
edges = segment('    iget-object v5, p0, ' + host + '->preferenceManager:', '    .line 225')
if ('->getHotseatBG()' not in enabled or '->getHotseatBGAlpha()' not in opacity
        or '->getHotseatBackgroundColor()' not in color
        or '->getHotseatBackgroundCornerRadius()' not in edges
        or any(f'move-result v{i}\n' not in edges for i in (8, 9, 10, 11))
        or ' onWindowFocusChanged(Z)V' in text):
    raise ValueError("Unexpected Hotseat preference layout")

# As with folder colors, a custom swatch is literal even when dark mode is on.
# v4..v12 are the dock, icon area, search area, RGB, four pixel insets
# (left/top/right/bottom) and the corner radius in dp.
body = enabled + opacity + f'''    invoke-virtual {{v2}}, Ljava/lang/Integer;->intValue()I
    move-result v2
    invoke-virtual {{p0}}, {host}->getContext(){context}
    move-result-object v1
    invoke-static {{v1, v0, v2}}, {personal}DockStyle;->migrate({context}II)V
    invoke-direct {{p0}}, {host}->updateDockBackground()V
    return-void
.end method

.method private updateDockBackground()V
    .locals 13
{color}
    invoke-virtual {{p0}}, {host}->getContext(){context}
    move-result-object v1
    invoke-virtual {{v0}}, {option}->getColorPreferenceEntry(){entry}
    move-result-object v2
    instance-of v3, v0, Lapp/lawnchair/theme/color/ColorOption$CustomColor;
    if-nez v3, :light
    instance-of v3, v0, Lapp/lawnchair/theme/color/ColorOption$Default;
    if-nez v3, :light
    invoke-static {{v1}}, Lcom/android/launcher3/Utilities;->isDarkTheme({context})Z
    move-result v3
    if-eqz v3, :light
    invoke-virtual {{v2}}, {entry}->getDarkColor()Lkotlin/jvm/functions/Function1;
    move-result-object v3
    goto :resolve
    :light
    invoke-virtual {{v2}}, {entry}->getLightColor()Lkotlin/jvm/functions/Function1;
    move-result-object v3
    :resolve
    invoke-interface {{v3, v1}}, Lkotlin/jvm/functions/Function1;->invoke(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v3
    check-cast v3, Ljava/lang/Integer;
    invoke-virtual {{v3}}, Ljava/lang/Integer;->intValue()I
    move-result v7
{edges}
    move v12, v5
    move-object v4, p0
    iget-object v5, p0, {host}->mIconsContainer:Landroid/widget/FrameLayout;
    iget-object v6, p0, {host}->mQsb:{view}
    invoke-static/range {{v4 .. v12}}, {personal}DockBackdrop;->install({view}{view}{view}IIIIIF)V
    return-void
.end method

.method public onWindowFocusChanged(Z)V
    .locals 0
    invoke-super {{p0, p1}}, Landroid/widget/FrameLayout;->onWindowFocusChanged(Z)V
    if-eqz p1, :done
    invoke-direct {{p0}}, {host}->updateDockBackground()V
    :done
    return-void
.end method'''
text = text[:start] + body + text[end:]

# The native launcher and its offscreen preview pass the corresponding
# display's insets here, after selecting bottom/left/right gravity.
dispatch = ('    invoke-static {p0, p1}, Lcom/android/launcher3/InsettableFrameLayout;'
            '->dispatchInsets(Landroid/view/ViewGroup;Landroid/graphics/Rect;)V')
if text.count(dispatch) != 1:
    raise ValueError("Unexpected Hotseat inset dispatch")
hotseat.write_text(text.replace(dispatch,
    f'    invoke-static {{p0, p1}}, {personal}DockBackdrop;->insets({view}Landroid/graphics/Rect;)V\n'
    + dispatch))
