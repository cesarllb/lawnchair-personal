"""Group the original Personal dock and folder controls inside their existing routes."""
from pathlib import Path
import sys


COMPOSER = "Landroidx/compose/runtime/Composer;"
TABS = "Lapp/lawnchair/personal/PreferenceTabs;"
MATERIAL = "Landroidx/compose/material3/"
FN = "Lkotlin/jvm/functions/Function"
MODIFIER = "Landroidx/compose/ui/Modifier;"
PREFS = "Lapp/lawnchair/preferences/PreferenceAdapterKt;"
GRID = "Lapp/lawnchair/preferences2/IdpPreference;"
SETTINGS = "Lapp/lawnchair/preferences/PreferenceManager;"
SETTINGS2 = "Lapp/lawnchair/preferences2/PreferenceManager2;"
ADAPTER = "Lapp/lawnchair/preferences/PreferenceAdapter;"
LAYOUT = f"dockLayout({SETTINGS}{SETTINGS2}{ADAPTER}{COMPOSER})V"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected preference instructions: {old!r}")
    return text.replace(old, new)


def method(text, name):
    start = text.index(name)
    return text[start:text.index(".end method", start)]


def begin(composer, temp, key):
    return f"""    const {temp}, {hex(key)}
    invoke-interface {{{composer}, {temp}}}, {COMPOSER}->startReplaceGroup(I)V
"""


def end(composer):
    return f"    invoke-interface {{{composer}}}, {COMPOSER}->endReplaceGroup()V\n"


def dock(text):
    body = method(text, ".method private static final DockPreferences$lambda$0$0(")
    style = body.index("    invoke-static {v8}, Lapp/lawnchair/personal/DockControls;->title(")
    search = body.index("    const/4 v2, 0x0\n    invoke-static {v2, v8, v12, v13}", style)
    layout = body.index("    sget v2, Lapp/lawnchair/preferences/PreferenceManager;->$stable:I", search)
    stop = body.index("    invoke-static {}, Landroidx/compose/runtime/ComposerKt;->isTraceInProgress()", layout)
    assert "->DockPreferencesPreview(" in body[:style]
    assert "->DockSearchPreference(" in body[search:layout] and "->GridSettings(" in body[layout:stop]
    # The group masks v9/v10 are normally initialised by the background
    # group. The grid and label group must also work on their own.
    content = f"""    invoke-static {{v8}}, {TABS}->dock({COMPOSER})I
    move-result v2
    if-eqz v2, :dock_layout
    if-ne v2, v13, :dock_search
{begin('v8', 'v2', 0x64b7011)}{body[style:search]}
    goto :dock_end
    :dock_search
{begin('v8', 'v2', 0x64b7012)}{body[search:layout]}
    goto :dock_end
    :dock_layout
{begin('v8', 'v2', 0x64b7010)}    const/high16 v9, 0x30000
    const/16 v10, 0x1d
    move-object/from16 v2, p3
    invoke-static {{v0, v1, v2, v8}}, Lapp/lawnchair/ui/preferences/destinations/DockPreferencesKt;->{LAYOUT}
{body[layout:stop]}
    :dock_end
{end('v8')}"""
    return once(text, body, body[:style] + content + body[stop:]) + bridges() + gallery()


def gallery():
    # v0 is the actual background switch's adapter, shared across tabs.
    # Every other slot uses the same type and lifetime as its original control.
    view = "Lapp/lawnchair/personal/DockGallery;"
    opto = "Lcom/patrykmichalik/opto/domain/Preference;"
    pref = "Lapp/lawnchair/preferences/PrefEntry;"
    names = ("HotseatBackgroundCornerRadius", "HotseatBGHorizontalInsetLeft",
             "HotseatBGVerticalInsetTop", "HotseatBGHorizontalInsetRight",
             "HotseatBGVerticalInsetBottom", "HotseatBottomFactor", "PageIndicatorHeightFactor",
             "HotseatMode", "HotseatColumns", "HotseatRows")
    setup = ""
    for slot, name in enumerate(names, 2):
        if slot in (2, 7, 8, 9):
            register, cls, actual = "p1", SETTINGS2, "Lcom/patrykmichalik/opto/core/PreferenceImpl;"
            base, getter = opto, "getDockAdapter"
        else:
            register, cls, actual = "p0", SETTINGS, "Lapp/lawnchair/preferences/BasePreferenceManager$IntPref;"
            base, getter = pref, "getAdapter"
        flags = "v11" if slot < 11 else "p0"
        setup += f"""    invoke-virtual {{{register}}}, {cls}->get{name}(){actual}
    move-result-object v{slot}
    check-cast v{slot}, {base}
    const/4 {flags}, 0x0
    invoke-static {{v{slot}, p3, {flags}}}, {PREFS}->{getter}({base}{COMPOSER}I){ADAPTER}
    move-result-object v{slot}
"""
    return f"""
.method private static {LAYOUT}
    .locals 12
    move-object v0, p2
    invoke-static {{p3}}, Lapp/lawnchair/personal/DockControls;->floating({COMPOSER}){ADAPTER}
    move-result-object v1
{setup}    invoke-static/range {{v0 .. v11}}, {view}->bind({ADAPTER * 12}){FN}1;
    move-result-object v2
    const/4 v9, 0x0
    invoke-static {{}}, {view}->factory(){FN}1;
    move-result-object v0
    sget-object v1, {MODIFIER}->Companion:Landroidx/compose/ui/Modifier$Companion;
    const/4 v3, 0x1
    invoke-static {{v1, v9, v3, v9}}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth$default({MODIFIER}FILjava/lang/Object;){MODIFIER}
    move-result-object v1
    move-object v3, p3
    const/4 v4, 0x0
    const/4 v5, 0x0
    invoke-static/range {{v0 .. v5}}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView({FN}1;{MODIFIER}{FN}1;{COMPOSER}II)V
    return-void
.end method
"""


def folders(text):
    body = method(text, ".method static final lambda_912492455$lambda$0(")
    style = body.index("    sget v1, Lcom/android/launcher3/R$string;->general_label:I")
    layout = body.index("    sget v0, Lcom/android/launcher3/R$string;->grid:I", style)
    stop = body.index("    invoke-static {}, Landroidx/compose/runtime/ComposerKt;->isTraceInProgress()", layout)
    assert "->VisualHelp(" in body[:style] and "->icons:I" in body[layout:stop]
    # Preserve the common illustration, shape adapter and subtitle. v4 is
    # the default heading spacing (float zero) inherited by the grid.
    content = f"""    invoke-static {{v6}}, {TABS}->folders({COMPOSER})I
    move-result v3
    if-nez v3, :folder_layout
{begin('v6', 'v3', 0x64b7110)}{body[style:layout]}
    goto :folder_end
    :folder_layout
{begin('v6', 'v3', 0x64b7111)}    const/4 v4, 0x0
    const/high16 v7, 0x30000
    const/16 v8, 0x1d
{body[layout:stop]}
    :folder_end
{end('v6')}"""
    text = once(text, body, body[:style] + content + body[stop:])
    return once(text, PREFS + "->getAdapter(" + GRID, PREFS + "->folderColumnsAdapter(" + GRID)


def background_link(text):
    redirect = method(text, ".method static redirectDock(")
    start = "    invoke-virtual {p0, v1}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V"
    return once(text, redirect, once(redirect, start,
            f"    invoke-static {{v1}}, {TABS}->fromEffects(Landroid/content/Intent;)V\n" + start))


def durable(text, count):
    # Changing a tab removes its composition. For these DataStore controls
    # leave writes in PreferenceManager2's scope, as for the main dock switch.
    call = PREFS + "->getAdapter(Lcom/patrykmichalik/opto/domain/Preference;"
    if text.count(call) != count:
        raise ValueError("Unexpected Personal tab adapters")
    return text.replace(call, call.replace("getAdapter", "getDockAdapter"))


def grid_adapter(text):
    # Folder columns use a grid-aware DataStore adapter. Reuse the native
    # computation of the current profile and the setter capturing that profile.
    # Only this screen uses the variant with writes outside the tab's scope.
    original = ".method public static final getAdapter(" + GRID
    grid = method(text, original)
    assert "PreferenceAdapterKt$getAdapter$7$1;" in grid and "collectAsStateWithLifecycle" in grid
    grid = once(grid, original, original.replace("getAdapter", "folderColumnsAdapter"))
    create = (f"    invoke-static {{v1, v5, v6, v2}}, {PREFS}->createStateAdapter("
              f"Landroidx/compose/runtime/State;{FN}2;{COMPOSER}I)Lapp/lawnchair/preferences/PreferenceAdapter;"
              "\n\n    move-result-object v2")
    grid = once(grid, create, f"""    invoke-interface {{v6, v1}}, {COMPOSER}->changedInstance(Ljava/lang/Object;)Z
    move-result v2
    invoke-interface {{v6, v5}}, {COMPOSER}->changedInstance(Ljava/lang/Object;)Z
    move-result v3
    or-int/2addr v2, v3
    invoke-interface {{v6}}, {COMPOSER}->rememberedValue()Ljava/lang/Object;
    move-result-object v3
    if-nez v2, :new_columns
    instance-of v2, v3, Lapp/lawnchair/preferences/StatePreferenceAdapter;
    if-nez v2, :columns_ready
    :new_columns
    invoke-virtual {{v15}}, Lapp/lawnchair/preferences2/PreferenceManager2;->getDockWriteScope$lawnchair()Lkotlinx/coroutines/CoroutineScope;
    move-result-object v4
    new-instance v7, Lapp/lawnchair/preferences/PreferenceAdapterKt$$ExternalSyntheticLambda5;
    invoke-direct {{v7, v4, v5}}, Lapp/lawnchair/preferences/PreferenceAdapterKt$$ExternalSyntheticLambda5;-><init>(Lkotlinx/coroutines/CoroutineScope;{FN}2;)V
    new-instance v3, Lapp/lawnchair/preferences/StatePreferenceAdapter;
    invoke-direct {{v3, v1, v7}}, Lapp/lawnchair/preferences/StatePreferenceAdapter;-><init>(Landroidx/compose/runtime/State;{FN}1;)V
    invoke-interface {{v6, v3}}, {COMPOSER}->updateRememberedValue(Ljava/lang/Object;)V
    :columns_ready
    move-object v2, v3
    check-cast v2, Lapp/lawnchair/preferences/StatePreferenceAdapter;""")
    return text + "\n" + grid + ".end method\n"


def bridges():
    # Kotlin mangles the Material functions with inline classes in their
    # signatures. Expose Java-callable methods on the existing destination.
    # Default everything except the selection, callbacks and text arguments.
    return f"""
.method public static preferenceTabRow(I{FN}2;{COMPOSER})V
    .locals 12
    move v0, p0
    const/4 v1, 0x0
    const-wide/16 v2, 0x0
    const-wide/16 v4, 0x0
    const/4 v6, 0x0
    const/4 v7, 0x0
    move-object v8, p1
    move-object v9, p2
    const/4 v10, 0x0
    const/16 v11, 0x3e
    invoke-static/range {{v0 .. v11}}, {MATERIAL}TabRowKt;->PrimaryTabRow-pAZo6Ak(I{MODIFIER}JJ{FN}3;{FN}2;{FN}2;{COMPOSER}II)V
    return-void
.end method

.method public static preferenceTab(Z{FN}0;{FN}2;{COMPOSER})V
    .locals 14
    move v0, p0
    move-object v1, p1
    const/4 v2, 0x0
    const/4 v3, 0x1
    move-object/from16 v4, p2
    const/4 v5, 0x0
    const-wide/16 v6, 0x0
    const-wide/16 v8, 0x0
    const/4 v10, 0x0
    move-object/from16 v11, p3
    const/4 v12, 0x0
    const/16 v13, 0x1ec
    invoke-static/range {{v0 .. v13}}, {MATERIAL}TabKt;->Tab-wqdebIU(Z{FN}0;{MODIFIER}Z{FN}2;{FN}2;JJLandroidx/compose/foundation/interaction/MutableInteractionSource;{COMPOSER}II)V
    return-void
.end method

.method public static preferenceTabText(Ljava/lang/String;{COMPOSER})V
    .locals 26
    move-object/from16 v0, p0
    const/4 v1, 0x0
    const-wide/16 v2, 0x0
    const/4 v4, 0x0
    const-wide/16 v5, 0x0
    const/4 v7, 0x0
    const/16 v8, 0x0
    const/16 v9, 0x0
    const-wide/16 v10, 0x0
    const/16 v12, 0x0
    const/16 v13, 0x0
    const-wide/16 v14, 0x0
    const/16 v16, 0x0
    const/16 v17, 0x0
    const/16 v18, 0x0
    const/16 v19, 0x0
    const/16 v20, 0x0
    const/16 v21, 0x0
    move-object/from16 v22, p1
    const/16 v23, 0x0
    const/16 v24, 0x0
    const v25, 0x3fffe
    invoke-static/range {{v0 .. v25}}, {MATERIAL}TextKt;->Text-Nvy7gAk(Ljava/lang/String;{MODIFIER}JLandroidx/compose/foundation/text/TextAutoSize;JLandroidx/compose/ui/text/font/FontStyle;Landroidx/compose/ui/text/font/FontWeight;Landroidx/compose/ui/text/font/FontFamily;JLandroidx/compose/ui/text/style/TextDecoration;Landroidx/compose/ui/text/style/TextAlign;JIZII{FN}1;Landroidx/compose/ui/text/TextStyle;{COMPOSER}III)V
    return-void
.end method
"""


def apply(root):
    screen = Path(root) / "smali_classes14/app/lawnchair/ui/preferences/destinations"
    editor = screen / "DockPreferencesKt.smali"
    folder = screen / "ComposableSingletons$FolderPreferencesKt.smali"
    search = Path(root) / "smali_classes12/app/lawnchair/ui/preferences/components/search/DockSearchPreferencesKt.smali"
    effects = Path(root) / "smali_classes16/app/lawnchair/ui/preferences/visual/SurfaceEditor.smali"
    adapters = Path(root) / "smali_classes14/app/lawnchair/preferences/PreferenceAdapterKt.smali"
    updates = {
        editor: dock(editor.read_text()),
        folder: durable(folders(folder.read_text()), 5),
        search: durable(search.read_text(), 3),
        effects: background_link(effects.read_text()),
        adapters: grid_adapter(adapters.read_text()),
    }
    for path, text in updates.items():
        path.write_text(text)
        print("Settings tabs:", path.name)


if __name__ == "__main__":
    apply(sys.argv[1])
