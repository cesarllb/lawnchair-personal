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

# Unlike taskbar and inline profiles, a phone's stacked rows and optional
# search bar are measured as one unit. Use the exact slot that Hotseat lays out.
root = Path(sys.argv[1])
dp = root / 'smali_classes7/com/android/launcher3/DeviceProfile.smali'
text = dp.read_text()
grid = 'Lcom/android/launcher3/DeviceProfile;'
profile = 'Lcom/android/launcher3/deviceprofile/HotseatProfile;'
metrics = personal + 'DockMetrics;'
quick = personal + 'QuickGeometry;'
rect = 'Landroid/graphics/Rect;'
field = '.field public hotseatBarBottomSpacePx:I'
assert text.count(field) == 1 and 'quickGeometry:' not in text
text = text.replace(field, field + f'\n\n.field public quickGeometry:{quick}')
start = text.index('.method private updateHotseatSizes(I)V')
stop = text.index('.end method', start)
# Keep the original bottom slider value in v9 instead of applying it repeatedly
# to the previous, already-scaled margin. Only consume it on the stacked quick
# path. All other modes and the side/inline/taskbar paths retain their native sizes.
sizes = text[start:stop]
capture = '    move-result v8\n\n    mul-float/2addr v7, v8'
assert sizes.count('    .locals 9') == sizes.count(capture) == 1 and 'v9' not in sizes
assert sizes.count('    check-cast v2, Lapp/lawnchair/hotseat/HotseatMode;') == 1
sizes = sizes.replace('    .locals 9', '    .locals 10').replace(capture, f"""    move-result v8
    move v9, v8
    iput-object v6, p0, {grid}->quickGeometry:{quick}

    mul-float/2addr v7, v8""")
text = text[:start] + sizes + text[stop:]
stop = text.index('.end method', start)
a = text.index('    :cond_4\n', start, stop)
b = text.index('    :goto_2\n', a, stop)
assert '->getQsbVisualHeight()I' in text[a:b] and '->hotseatBarSizePx:I' in text[a:b]
assert 'invoke-static {p1, v0, v1, v4}, Lapp/lawnchair/util/DockCellSize;' in text[start:a]
# v0/v1 still hold label height/visibility, v3 holds QSB availability, v6 remains zero.
text = text[:a] + f'''    :cond_4
    iget-object v4, p0, {grid}->mMetrics:Landroid/util/DisplayMetrics;
    const/high16 v7, 0x42400000
    invoke-static {{v7, v4}}, Lcom/android/launcher3/testing/shared/ResourceUtils;->pxFromDp(FLandroid/util/DisplayMetrics;)I
    move-result v4
    invoke-static {{p1, v0, v1, v4}}, {metrics}->row(IIZI)I
    move-result v5
    iput v5, p0, {grid}->hotseatCellHeightPx:I
    iget v7, p0, {grid}->numHotseatRows:I
    iget v8, p0, {grid}->hotseatBarBottomSpacePx:I
    if-eqz v3, :dock_rows
    instance-of v0, v2, Lapp/lawnchair/hotseat/QuickHotseat;
    if-eqz v0, :native_search_height
    new-instance v0, {quick}
    iget-object v1, p0, {grid}->mInsets:{rect}
    invoke-direct {{v0, v1, v4, v9}}, {quick}-><init>({rect}IF)V
    iput-object v0, p0, {grid}->quickGeometry:{quick}
    invoke-virtual {{v0}}, {quick}->bottom()I
    move-result v8
    iput v8, p0, {grid}->hotseatBarBottomSpacePx:I
    move v3, v4
    goto :dock_rows
    :native_search_height
    invoke-virtual {{p0}}, {grid}->getHotseatProfile(){profile}
    move-result-object v3
    invoke-virtual {{v3}}, {profile}->getQsbHeight()I
    move-result v3
    :dock_rows
    invoke-static {{v5, v7, v8, v3, v4}}, {metrics}->height(IIIII)I
    move-result v5
    iput v5, p0, {grid}->hotseatBarSizePx:I

''' + text[b:]
# The profile may be built before the final window insets are known. Change
# the host height by precisely the bottom delta so workspace padding (which
# subtracts navigation), icon rows and the extra paging dots remain stable.
start = text.index('.method public updateInsets(Landroid/graphics/Rect;)V')
stop = text.index('.end method', start)
update = text[start:stop]
assert update.count('    .locals 1') == update.count('    return-void') == 1
assert 'Landroid/graphics/Rect;->set(Landroid/graphics/Rect;)V' in update
update = update.replace('    .locals 1', '    .locals 3').replace('    return-void', f"""    iget-object v0, p0, {grid}->quickGeometry:{quick}
    if-eqz v0, :insets_done
    iget v1, p0, {grid}->hotseatBarSizePx:I
    if-lez v1, :insets_done
    iget v2, p0, {grid}->hotseatBarBottomSpacePx:I
    sub-int/2addr v1, v2
    invoke-virtual {{v0}}, {quick}->bottom()I
    move-result v2
    iput v2, p0, {grid}->hotseatBarBottomSpacePx:I
    add-int/2addr v1, v2
    iput v1, p0, {grid}->hotseatBarSizePx:I
    :insets_done
    return-void""")
text = text[:start] + update + text[stop:]
dp.write_text(text)

# Dock-only Compose path. Directly host the one preview instead of crossfading
# a fixed bottom percentage of a wallpaper plus a complete second workspace.
dest = 'app/lawnchair/ui/preferences/destinations/DockPreferencesKt'
file = root / ('smali_classes14/' + dest + '.smali')
text = file.read_text()
inner = 'DockPreferencesPreview$lambda$0$0$0('
sig = text.split('.method private static final ' + inner, 1)[1].splitlines()[0]
a = text.index('    :cond_0\n', text.index('.method private static final DockPreferencesPreview$lambda$0$0('))
b = text.index('.end method', a)
assert '->DummyLauncherBox(' in text[a:b] and '->clipToBottomPercentage(' in text[a:b]
text = text[:a] + f'''    :cond_0
    move-object v0, p4
    move-object v1, p1
    move-object v2, p2
    sget-object v3, Landroidx/compose/foundation/layout/BoxScopeInstance;->INSTANCE:Landroidx/compose/foundation/layout/BoxScopeInstance;
    move-object v4, p5
    const/4 v5, 0x1
    invoke-static/range {{v0 .. v5}}, L{dest};->{inner}{sig}
    invoke-static {{}}, Landroidx/compose/runtime/ComposerKt;->isTraceInProgress()Z
    move-result v0
    if-eqz v0, :dock_preview_end
    invoke-static {{}}, Landroidx/compose/runtime/ComposerKt;->traceEventEnd()V
    :dock_preview_end
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
''' + text[b:]
start = text.index('.method private static final ' + inner)
end = text.index('.end method', start)
body = text[start:end]
a = body.index('    invoke-static {v3, v5, v6, v8},')
b = body.index('    move-object/from16 v3, p1', a)
assert 'WallpaperPreviewKt;->WallpaperPreview(' in body[a:b]
body = body[:a] + '''    move-object/from16 v10, p0
''' + body[b:]
# Key by immutable values. Object[] compares by identity, rebuilding the entire
# launcher on every recomposition. DockBackdrop observes tint/blur changes itself.
a = body.index('    move-object v9, v12\n')
b = body.index('    const v9, -0xab641e2', a)
assert '->toArray(' in body[a:b]
body = body[:a] + '''    invoke-interface {v12, v10}, Ljava/util/Collection;->add(Ljava/lang/Object;)Z
    move-object v3, v12
''' + body[b:]
a = body.index('    sget-object v9, Landroidx/compose/ui/Modifier;->Companion:', body.index('->createPreviewIdp('))
b = body.index('    invoke-interface {v1}, Landroidx/compose/runtime/Composer;->endMovableGroup()V', a)
assert '->DummyLauncherLayout(' in body[a:b]
composer = 'Landroidx/compose/runtime/Composer;'
modifier = 'Landroidx/compose/ui/Modifier;'
function = 'Lkotlin/jvm/functions/Function1;'
body = body[:a] + f'''    invoke-static {{v3, v1, v7, v7}}, Lapp/lawnchair/ui/preferences/components/LauncherPreviewKt;->createPreviewView(Lcom/android/launcher3/InvariantDeviceProfile;{composer}II){view}
    move-result-object v3
    const v9, 0x64b7523
    invoke-interface {{v1, v9, v3}}, {composer}->startMovableGroup(ILjava/lang/Object;)V
    sget-object v9, {modifier}->Companion:Landroidx/compose/ui/Modifier$Companion;
    invoke-static {{v9, v5, v6, v8}}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth$default({modifier}FILjava/lang/Object;){modifier}
    move-result-object v6
    sget v9, Lcom/android/launcher3/R$id;->hotseat:I
    invoke-static {{v3, v10, v9}}, {personal}DockControls;->preview({view}Landroid/graphics/drawable/Drawable;I){function}
    move-result-object v5
    const/4 v7, 0x0
    move-object v8, v1
    const/4 v9, 0x0
    const/4 v10, 0x4
    invoke-static/range {{v5 .. v10}}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView({function}{modifier}{function}{composer}II)V
    invoke-interface {{v1}}, {composer}->endMovableGroup()V
''' + body[b:]
file.write_text(text[:start] + body + text[end:])

# The settings window can scroll and scale its launcher. Resolve the blur
# sample in unscaled launcher coordinates, retaining window coordinates elsewhere.
fx = root / 'smali_classes16/app/lawnchair/ui/preferences/visual/SurfaceEffects.smali'
sample = personal + 'DockSample;'
text = fx.read_text()
for before, after in [
        (f'invoke-virtual {{p0}}, {view}->getRootView(){view}',
         f'invoke-static {{p0}}, {sample}->wallpaperRoot({view}){view}'),
        (f'invoke-virtual {{p0, v6}}, {view}->getLocationInWindow([I)V',
         f'invoke-static {{p0, v3, v6}}, {sample}->wallpaperOffset({view}{view}[I)V')]:
    if text.count(before) != 1:
        raise ValueError("Unexpected wallpaper coordinates in SurfaceEffects")
    text = text.replace(before, after)
fx.write_text(text)
