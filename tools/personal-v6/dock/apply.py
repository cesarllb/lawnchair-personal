"""Unify v6 dock settings and launcher shortcuts in the existing settings route."""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1])
changes = {}

def source(dex, name):
    file = root / f'smali_classes{dex}/app/lawnchair/{name}.smali'
    return file, file.read_text()

def replace(text, before, after):
    if text.count(before) != 1:
        raise ValueError(f'Expected a single match for {before!r}')
    return text.replace(before, after)

def section(text, start, stop):
    i = text.index(start)
    return text[i:text.index(stop, i + len(start))]

dest = 'ui/preferences/destinations/'
dock = 'Lapp/lawnchair/ui/preferences/navigation/Dock;'
string = 'Landroidx/compose/ui/res/StringResources_androidKt;->stringResource(ILandroidx/compose/runtime/Composer;I)Ljava/lang/String;'
search = 'Lapp/lawnchair/ui/preferences/components/search/DockSearchPreferencesKt;->DockSearchPreference(Landroidx/compose/ui/Modifier;Landroidx/compose/runtime/Composer;II)V'

# All the shortcut factories and long-press paths end in this method.
# Retain canEdit() and the existing locked-home message. Stop creating a
# second draft in the launcher process which can eclipse settings changes.
f, s = source(13, 'hotseat/DockEditor')
show = section(s, '.method public static final show(Lcom/android/launcher3/Launcher;)V', '.end method')
changes[f] = replace(s, show, show[:show.index('    .line 126\n    :cond_0')] + f'''
    :cond_0
    invoke-static {{v4}}, Lcom/android/launcher3/AbstractFloatingView;->closeAllOpenViews(Lcom/android/launcher3/views/ActivityContext;)V
    sget-object v0, {dock}->INSTANCE:{dock}
    invoke-static {{v4, v0}}, Lapp/lawnchair/ui/preferences/PreferenceActivity;->createIntent(Landroid/content/Context;Lapp/lawnchair/ui/preferences/navigation/PreferenceRoute;)Landroid/content/Intent;
    move-result-object v0
    invoke-virtual {{v4, v0}}, Lcom/android/launcher3/Launcher;->startActivity(Landroid/content/Intent;)V
    return-void
''')

# Embed the real mode/slot picker with its native preference listeners.
# Retain the grid, labels and page controls after the unified appearance group.
f, s = source(14, dest + 'DockPreferencesKt')
s = replace(s, 'sget v6, Lcom/android/launcher3/R$string;->dock_label:I', 'sget v6, Lcom/android/launcher3/R$string;->dock_edit_title:I')
# Respect Lawnchair's opt-in extended grid size for every dock slider,
# including both folded and unfolded states.
s = replace(s, '    const/16 v14, 0xa\n\n    const/4 v15, 0x3', '''    invoke-static {v7, v12}, Lapp/lawnchair/preferences/PreferenceManagerKt;->preferenceManager(Landroidx/compose/runtime/Composer;I)Lapp/lawnchair/preferences/PreferenceManager;
    move-result-object v0
    invoke-virtual {v0}, Lapp/lawnchair/preferences/PreferenceManager;->getWorkspaceIncreaseMaxGridSize()Lapp/lawnchair/preferences/BasePreferenceManager$BoolPref;
    move-result-object v0
    invoke-virtual {v0}, Lapp/lawnchair/preferences/BasePreferenceManager$BoolPref;->get()Ljava/lang/Boolean;
    move-result-object v0
    invoke-virtual {v0}, Ljava/lang/Boolean;->booleanValue()Z
    move-result v0
    const/16 v14, 0xa
    if-eqz v0, :max_dock_columns
    const/16 v14, 0x14
    :max_dock_columns
    const/4 v15, 0x3''')
controls = 'Lapp/lawnchair/personal/DockControls;'
composer = 'Landroidx/compose/runtime/Composer;'
def label(text, resource, local):
    start = f'    sget v0, Lcom/android/launcher3/R$string;->{resource}:I'
    lookup = section(text, start, '    move-result-object')
    assert string in lookup and len(lookup) < 320
    return replace(text, lookup, start + f'\n    invoke-static {{v0, {local}}}, {controls}->label(I{composer})Ljava/lang/String;\n')

s = label(s, 'hotseat_background', 'p3')
for resource in ('corner_radius', 'horizontal_inset_left', 'horizontal_inset_right',
                 'vertical_inset_top', 'vertical_inset_bottom'):
    s = label(s, 'hotseat_bg_' + resource, 'p2')

# Bind the master switch to the very same mode that the drawable reads.
switch = section(s, '    invoke-virtual {p0}, Lapp/lawnchair/preferences/PreferenceManager;->getHotseatBG()',
                 '    move-result-object v11')
s = replace(s, switch, f'    invoke-static {{p3}}, {controls}->enabled({composer})Lapp/lawnchair/preferences/PreferenceAdapter;\n')
# The shape chooser comes before the native color and radius pickers. Reuse
# their adapters so the Color preferences route and previews stay in sync.
color = '    invoke-virtual {p0}, Lapp/lawnchair/preferences2/PreferenceManager2;->getHotseatBackgroundColor()'
s = replace(s, color, f'    invoke-static {{p2}}, {controls}->shape({composer})V\n' + color)
alpha = section(s, '    .line 106\n    sget-object v0, Lapp/lawnchair/ui/preferences/visual/SurfaceEffects;',
                '    sget v0, Lcom/android/launcher3/R$string;->hotseat_bg_horizontal_inset_left:I')
assert 'getHotseatBGAlpha()' in alpha and '.end method' not in alpha
s = replace(s, alpha, f'    invoke-static {{p2}}, {controls}->effects({composer})V\n    const/16 v10, 0x64\n')
# Drop the self-link and put the search/widget group after Dock background.
title = section(s, '    .line 71\n    const-string v2, "dock"', '    move-result-object v3')
assert '->EffectLink(' in title
s = replace(s, title, f'    invoke-static {{v8}}, {controls}->title({composer})Ljava/lang/String;\n')
preview = '    invoke-direct {v12, v13}, Ljava/util/ArrayList;-><init>(I)V'
s = replace(s, preview, preview + f'\n    invoke-static {{v1, v12}}, {controls}->preview({composer}Ljava/util/Collection;)V')
link = section(s, '    .line 83\n    sget-object v2, Lapp/lawnchair/ui/preferences/destinations/SearchRoute;->DOCK_SEARCH:', '    sget v2, Lapp/lawnchair/preferences/PreferenceManager;->$stable:I')
changes[f] = replace(s, link, f'    const/4 v2, 0x0\n    invoke-static {{v2, v8, v12, v13}}, {search}\n\n')

# Name both options in the picker instead of hiding widgets under a QSB label.
f, s = source(12, 'ui/preferences/components/search/DockSearchPreferencesKt')
s = label(s, 'corner_radius_label', 'v8')
s = label(s, 'qsb_hotseat_background_transparency', 'v8')
old = section(s, '    sget v0, Lcom/android/launcher3/R$string;->hotseat_mode_label:I', '    .line 259\n')
changes[f] = replace(s, old, f'''    sget v0, Lcom/android/launcher3/R$string;->dock_edit_search:I
    const/4 v2, 0x0
    invoke-static {{v0, v7, v2}}, {string}
    move-result-object v0
    const-string v2, " · "
    invoke-virtual {{v0, v2}}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    sget v2, Lcom/android/launcher3/R$string;->dock_widget_mode:I
    const/4 v3, 0x0
    invoke-static {{v2, v7, v3}}, {string}
    move-result-object v2
    invoke-virtual {{v0, v2}}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2

''')

# Keep Search > Dock deep links working, but they point to the shared editor.
f, s = source(14, dest + 'ComposableSingletons$SearchPreferencesKt')
tab = section(s, '.method static final lambda__574157996$lambda$0(', '.end method')
newtab = replace(tab, '.locals 5', '.locals 8')
newtab = replace(newtab, '    invoke-static {v0, p1, v2, v3}, ' + search, f'''    sget v0, Lcom/android/launcher3/R$string;->dock_edit_title:I
    invoke-static {{v0, p1, v2}}, {string}
    move-result-object v0
    const/4 v1, 0x0
    sget-object v2, {dock}->INSTANCE:{dock}
    const/4 v3, 0x0
    const/4 v4, 0x0
    move-object v5, p1
    const/4 v6, 0x0
    const/16 v7, 0x1a
    invoke-static/range {{v0 .. v7}}, Lapp/lawnchair/ui/preferences/components/NavigationActionPreferenceKt;->NavigationActionPreference(Ljava/lang/String;Landroidx/compose/ui/Modifier;Lapp/lawnchair/ui/preferences/navigation/PreferenceRoute;Ljava/lang/String;Lkotlin/jvm/functions/Function2;Landroidx/compose/runtime/Composer;II)V''')
changes[f] = replace(s, tab, newtab)

# toLauncherOptions() filters against DEFAULT_ORDER and de-duplicates, so
# legacy dock_widgets entries disappear safely even in a custom popup order.
f, s = source(5, 'ui/popup/LauncherOptionsPopup')
init = section(s, '.method static constructor <clinit>()V', '.end method')
entry = section(init, '    .line 35\n', '    .line 36\n')
assert '"dock_widgets"' in entry
newinit = replace(init, entry, '')
newinit = replace(newinit, 'const/16 v0, 0xf', 'const/16 v0, 0xe')
newinit, count = re.subn(r'(const/(?:4|16) v[234], )0x([7-9a-e])\n\n    aput-object', lambda m: m[1] + hex(int(m[2], 16) - 1) + '\n\n    aput-object', newinit)
assert count == 8
s = replace(s, init, newinit)
s = replace(s, 'const-string v19, "dock_widgets"', 'const-string v19, "edit_dock"')
fallback = section(s, '    new-instance v14, Lapp/lawnchair/ui/preferences/navigation/Search;', '    check-cast v14, Lapp/lawnchair/ui/preferences/navigation/PreferenceRoute;')
changes[f] = replace(s, fallback, f'    sget-object v14, {dock}->INSTANCE:{dock}\n\n')

# Desktop grid used its own saved copy of the dock column count. Applying
# unrelated row/column changes must not overwrite the real dock preferences.
f, s = source(14, dest + 'HomeScreenGridPreferencesKt')
for n in range(3):
    block = section(s, '    sget v0, Lcom/android/launcher3/R$string;->dock_icons:I', '    invoke-static/range {v0 .. v9}, Lapp/lawnchair/ui/preferences/components/controls/SliderPreferenceKt;->SliderPreference(')
    block += s[s.index(block) + len(block):].splitlines(True)[0]
    assert '.end method' not in block
    restore = '    move/from16 v13, p2\n    move-object/from16 v7, p5\n' if n == 1 else ''
    s = replace(s, block, restore)
# Hidden layout values must also be excluded from the Apply button's
# dirty check. A foldable may normalise the preview's unfolded count.
check = section(s, '    .line 228\n    invoke-interface/range {p5 .. p5}', '    const/4 v1, 0x0\n\n    goto :goto_e')
assert 'if-ne v1, v6, :cond_15' in check and 'if-ne v1, v7, :cond_18' in check
s = replace(s, check, '    move/from16 v6, p14\n    move/from16 v7, p15\n')
updates = section(s, '    .line 219\n    invoke-interface {p5}, Landroidx/compose/runtime/MutableIntState;->getIntValue()I', '    .line 221\n    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;')
assert updates.count('->onChange(') == 2
changes[f] = replace(s, updates, '')

# A write queued in rememberCoroutineScope can be cancelled if the screen
# goes away. Keep UI state lifecycle-bound and run these dock
# settings' writes on PreferenceManager2's Main.immediate scope. The
# existing opto Preference.set forwards directly into DataStore.edit.
f, s = source(10, 'preferences2/PreferenceManager2')
assert '.field private final scope:Lkotlinx/coroutines/CoroutineScope;' in s
assert 'getDockWriteScope$lawnchair' not in s
changes[f] = s + '''
.method public final getDockWriteScope$lawnchair()Lkotlinx/coroutines/CoroutineScope;
    .locals 1
    iget-object v0, p0, Lapp/lawnchair/preferences2/PreferenceManager2;->scope:Lkotlinx/coroutines/CoroutineScope;
    return-object v0
.end method
'''

f, s = source(14, 'preferences/PreferenceAdapterKt')
assert 'PreferenceAdapterKt$getAdapter$6$1;-><init>(Ljava/lang/Object;)V' in s
assert 'PreferenceAdapterKt$$ExternalSyntheticLambda5;-><init>(Lkotlinx/coroutines/CoroutineScope;Lkotlin/jvm/functions/Function2;)V' in s
assert 'getDockAdapter(' not in s
changes[f] = s + '''
.method public static final getDockAdapter(Lcom/patrykmichalik/opto/domain/Preference;Landroidx/compose/runtime/Composer;I)Lapp/lawnchair/preferences/PreferenceAdapter;
    .locals 7
    const v0, 0x53db29e
    invoke-interface {p1, v0}, Landroidx/compose/runtime/Composer;->startReplaceGroup(I)V
    and-int/lit8 v0, p2, 0xe
    invoke-static {p0, p1, v0}, Lapp/lawnchair/preferences2/PreferenceUtilsKt;->asState(Lcom/patrykmichalik/opto/domain/Preference;Landroidx/compose/runtime/Composer;I)Landroidx/compose/runtime/State;
    move-result-object v0
    const/4 v1, 0x0
    invoke-static {p1, v1}, Lapp/lawnchair/preferences2/PreferenceManager2Kt;->preferenceManager2(Landroidx/compose/runtime/Composer;I)Lapp/lawnchair/preferences2/PreferenceManager2;
    move-result-object v1
    invoke-virtual {v1}, Lapp/lawnchair/preferences2/PreferenceManager2;->getDockWriteScope$lawnchair()Lkotlinx/coroutines/CoroutineScope;
    move-result-object v1

    invoke-interface {p1, p0}, Landroidx/compose/runtime/Composer;->changedInstance(Ljava/lang/Object;)Z
    move-result v2
    invoke-interface {p1, v0}, Landroidx/compose/runtime/Composer;->changedInstance(Ljava/lang/Object;)Z
    move-result v3
    or-int/2addr v2, v3
    invoke-interface {p1, v1}, Landroidx/compose/runtime/Composer;->changedInstance(Ljava/lang/Object;)Z
    move-result v3
    or-int/2addr v2, v3
    invoke-interface {p1}, Landroidx/compose/runtime/Composer;->rememberedValue()Ljava/lang/Object;
    move-result-object v3
    if-nez v2, :create
    instance-of v4, v3, Lapp/lawnchair/preferences/StatePreferenceAdapter;
    if-nez v4, :done
    :create
    new-instance v5, Lapp/lawnchair/preferences/PreferenceAdapterKt$getAdapter$6$1;
    invoke-direct {v5, p0}, Lapp/lawnchair/preferences/PreferenceAdapterKt$getAdapter$6$1;-><init>(Ljava/lang/Object;)V
    check-cast v5, Lkotlin/jvm/functions/Function2;
    new-instance v6, Lapp/lawnchair/preferences/PreferenceAdapterKt$$ExternalSyntheticLambda5;
    invoke-direct {v6, v1, v5}, Lapp/lawnchair/preferences/PreferenceAdapterKt$$ExternalSyntheticLambda5;-><init>(Lkotlinx/coroutines/CoroutineScope;Lkotlin/jvm/functions/Function2;)V
    new-instance v3, Lapp/lawnchair/preferences/StatePreferenceAdapter;
    invoke-direct {v3, v0, v6}, Lapp/lawnchair/preferences/StatePreferenceAdapter;-><init>(Landroidx/compose/runtime/State;Lkotlin/jvm/functions/Function1;)V
    invoke-interface {p1, v3}, Landroidx/compose/runtime/Composer;->updateRememberedValue(Ljava/lang/Object;)V
    :done
    check-cast v3, Lapp/lawnchair/preferences/PreferenceAdapter;
    invoke-interface {p1}, Landroidx/compose/runtime/Composer;->endReplaceGroup()V
    return-object v3
.end method
'''
for file in list(changes):
    if file.name not in ('DockPreferencesKt.smali', 'DockSearchPreferencesKt.smali'):
        continue
    s = changes[file]
    adapters = ('isHotseatEnabled', 'getEnableLabelInDock') if file.name == 'DockPreferencesKt.smali' else ('isHotseatEnabled', 'getHotseatMode')
    # The earlier occurrences in DockPreferencesPreview only observe state.
    sliders = ('getHotseatBackgroundCornerRadius', 'getHotseatBottomFactor', 'getPageIndicatorHeightFactor')
    if file.name == 'DockPreferencesKt.smali':
        adapters += sliders
    for getter in adapters:
        find = s.rindex if getter in sliders else s.index
        start = find('PreferenceManager2;->' + getter + '()')
        call = s.index('PreferenceAdapterKt;->getAdapter(Lcom/patrykmichalik/opto/domain/Preference;', start)
        assert call - start < 280
        s = s[:call] + s[call:].replace('PreferenceAdapterKt;->getAdapter(', 'PreferenceAdapterKt;->getDockAdapter(', 1)
    changes[file] = s

# Both observers used to recreate immediately while grid reload waited for
# the cache. The hotseat is inflated from firstCached(), so perform both
# actions together from the existing withFreshCache callback.
for observer in [3, 4]:
    f, s = source(10, 'preferences2/PreferenceManager2$' + str(observer))
    start = s.index('    invoke-static {v0}, Lapp/lawnchair/preferences2/PreferenceManager2;->access$getReloadHelper$p(', s.index('.method public final invokeSuspend('))
    end = s.index('    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;', start)
    assert '->restart()V' in s[start:end] if observer == 3 else '->reloadGrid()V' in s[start:end]
    changes[f] = s[:start] + '''    new-instance v1, Lapp/lawnchair/preferences2/RefreshDock;
    invoke-direct {v1, v0}, Lapp/lawnchair/preferences2/RefreshDock;-><init>(Lapp/lawnchair/preferences2/PreferenceManager2;)V
    invoke-virtual {v0, v1}, Lapp/lawnchair/preferences2/PreferenceManager2;->withFreshCache$lawnchair(Lkotlin/jvm/functions/Function0;)V
''' + s[end:]
callback = f.with_name('RefreshDock.smali')
assert not callback.exists()
changes[callback] = '''.class final Lapp/lawnchair/preferences2/RefreshDock;
.super Ljava/lang/Object;
.implements Lkotlin/jvm/functions/Function0;

.field private final manager:Lapp/lawnchair/preferences2/PreferenceManager2;

.method public constructor <init>(Lapp/lawnchair/preferences2/PreferenceManager2;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lapp/lawnchair/preferences2/RefreshDock;->manager:Lapp/lawnchair/preferences2/PreferenceManager2;
    return-void
.end method

.method public final invoke()Ljava/lang/Object;
    .locals 1
    iget-object v0, p0, Lapp/lawnchair/preferences2/RefreshDock;->manager:Lapp/lawnchair/preferences2/PreferenceManager2;
    invoke-static {v0}, Lapp/lawnchair/preferences2/PreferenceManager2;->access$getReloadHelper$p(Lapp/lawnchair/preferences2/PreferenceManager2;)Lapp/lawnchair/preferences2/ReloadHelper;
    move-result-object v0
    invoke-static {v0}, Lapp/lawnchair/preferences2/ReloadHelper;->reloadGrid$lambda$0(Lapp/lawnchair/preferences2/ReloadHelper;)Lkotlin/Unit;
    invoke-virtual {v0}, Lapp/lawnchair/preferences2/ReloadHelper;->recreate()V
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
.end method
'''

for f, s in changes.items():
    f.write_text(s)
    print('Dock:', f.relative_to(root))
