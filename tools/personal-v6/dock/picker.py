"""Add the compact search mode to the v6 dock picker. Run after dock/apply.py."""
from pathlib import Path
import sys


HOTSEAT = "Lapp/lawnchair/hotseat/"
MODE = HOTSEAT + "HotseatMode;"
WIDE = HOTSEAT + "LawnchairHotseat;"
PILL = HOTSEAT + "PillHotseat;"
QUICK = HOTSEAT + "QuickHotseat;"
COMPOSER = "Landroidx/compose/runtime/Composer;"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Expected one Personal v6 match for {old!r}")
    return text.replace(old, new)


def pill(text):
    # Reuse the original hotseat's layout, availability and singleton ABI.
    # A valid existing string is the fallback for non-Compose consumers.
    if "->search_container_hotseat:I" not in text or text.count(WIDE) != 7:
        raise ValueError("Unexpected Lawnchair search mode")
    text = text.replace(WIDE, PILL)
    text = once(text, 'const-string v0, "lawnchair"', 'const-string v0, "pill"')
    return once(text, "->hotseat_mode_lawnchair:I", "->dock_edit_search:I")


def sealed_modes(text):
    # Append descriptor indices 24 and 25 to the Kotlin metadata string table, keeping
    # all the other indices stable. Two four-byte records grow 64 to 72.
    text = once(text, r'"\u0000@\n', r'"\u0000H\n')
    text = once(text, r'\n\u0000\u00087\u0018', r'\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\u00087\u0018')
    text = once(text, r'\u0082\u0001\u0004\u0011\u0012\u0013\u0014',
                r'\u0082\u0001\u0006\u0011\u0012\u0013\u0018\u0019\u0014')
    return once(text, '        "parameters"\n', f'        "parameters",\n        "{PILL}",\n        "{QUICK}"\n')


def choices(text):
    # The native DataStore adapter serializes by toString(). Keep the old
    # hash switch, including its fallback to Lawnchair on unknown values.
    lookup = "    invoke-virtual {p1}, Ljava/lang/String;->hashCode()I"
    text = once(text, lookup, f"""    const-string v0, "pill"
    invoke-virtual {{p1, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :try_quick
    sget-object v0, {PILL}->INSTANCE:{PILL}
    return-object v0
    :try_quick
    const-string v0, "quick"
    invoke-virtual {{p1, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :existing_mode
    sget-object v0, {QUICK}->INSTANCE:{QUICK}
    return-object v0
    :existing_mode
""" + lookup)
    # Place the three built-in modes together. The existing picker still
    # checks each mode's isAvailable(context), including the Google widget.
    text = once(text, "    const/4 v0, 0x4", "    const/4 v0, 0x6")
    text = once(text, "    const/4 v2, 0x3", "    const/4 v2, 0x5")
    text = once(text, "    const/4 v2, 0x2", "    const/4 v2, 0x4")
    google = HOTSEAT + "GoogleSearchHotseat;"
    entry = f"    sget-object v1, {google}->INSTANCE:{google}"
    return once(text, entry, f"""    sget-object v1, {PILL}->INSTANCE:{PILL}
    const/4 v2, 0x2
    aput-object v1, v0, v2
    sget-object v1, {QUICK}->INSTANCE:{QUICK}
    const/4 v2, 0x3
    aput-object v1, v0, v2

""" + entry)


def picker(text):
    # v38 is free between the mode group and the provider lambda. Observe
    # the same adapter once, so selection, preview and controls stay in sync.
    widget = HOTSEAT + "WidgetHotseat;"
    entry = f"    sget-object v2, {widget}->INSTANCE:{widget}"
    capture = "    move-object/from16 v38, p8"
    block = text[text.index(entry):text.index(capture)]
    if "v38" in block or "    move-object/from16 v34, p2" not in block:
        raise ValueError("Unexpected v6 search mode captures")
    text = once(text, entry, f"""    instance-of v2, v1, {QUICK}
    if-eqz v2, :other_mode
    const v2, 0x6498d0a
    invoke-interface {{v3, v2}}, {COMPOSER}->startReplaceGroup(I)V
    invoke-static {{v3}}, Lapp/lawnchair/ui/preferences/components/search/DockSearchPreferencesKt;->quickSettings({COMPOSER})V
    const/4 v1, 0x1
    const/4 v8, 0x0
    const/16 v38, 0x0
    goto :goto_3
    :other_mode
    instance-of v2, v1, {PILL}
    move/from16 v38, v2
""" + entry)
    # The full launcher preview observes the hotseat mode already. Hide
    # just the extra wide-bar preview in pill mode.
    skip = "    if-nez v1, :cond_7"
    text = once(text, skip, skip + "\n    if-nez v38, :cond_7")

    # v8 expands the native search settings. The first style adapter
    # (v34) is captured as p1; null suppresses the whole style section,
    # leaving the provider adapter and all saved bar values untouched.
    text = once(text, capture, """    if-eqz v38, :provider_ready
    const/4 v8, 0x1
    const/16 v34, 0x0
    :provider_ready
""" + capture)
    style = "    sget v0, Lcom/android/launcher3/R$string;->style:I"
    end = ("    .line 100\n    invoke-static/range {v30 .. v30}, "
           f"Landroidx/compose/runtime/ComposerKt;->sourceInformationMarkerEnd({COMPOSER})V")
    text = once(text, style, f"""    move-object/from16 v0, p1
    if-eqz v0, :pill_style
    const v0, 0x6498d08
    invoke-interface {{v2, v0}}, {COMPOSER}->startReplaceGroup(I)V
""" + style)
    text = once(text, end, f"""    goto :style_done
    :pill_style
    const v0, 0x6498d09
    invoke-interface {{v2, v0}}, {COMPOSER}->startReplaceGroup(I)V
    :style_done
    invoke-interface {{v2}}, {COMPOSER}->endReplaceGroup()V
""" + end)

    # Keep the binary resources and other mode labels intact. This label
    # lambda supplies both the selected value and the options in the dialog.
    start = f"    invoke-virtual {{p0}}, {MODE}->getNameResourceId()I"
    pos = text.index(start)
    trace = "    invoke-static {}, Landroidx/compose/runtime/ComposerKt;->isTraceInProgress()Z"
    label = text[pos:text.index(trace, pos)]
    if "->stringResource(" not in label:
        raise ValueError("Missing v6 mode title")
    return once(text, label, f"""    instance-of v2, p0, {QUICK}
    if-nez v2, :localize
    instance-of v2, p0, {PILL}
    if-nez v2, :localize
    instance-of v0, p0, {WIDE}
    if-eqz v0, :resource
    :localize
    invoke-static {{}}, Landroidx/compose/ui/platform/AndroidCompositionLocals_androidKt;->getLocalConfiguration()Landroidx/compose/runtime/ProvidableCompositionLocal;
    move-result-object v0
    invoke-interface {{p1, v0}}, {COMPOSER}->consume(Landroidx/compose/runtime/CompositionLocal;)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Landroid/content/res/Configuration;
    invoke-virtual {{v0}}, Landroid/content/res/Configuration;->getLocales()Landroid/os/LocaleList;
    move-result-object v0
    const/4 v1, 0x0
    invoke-virtual {{v0, v1}}, Landroid/os/LocaleList;->get(I)Ljava/util/Locale;
    move-result-object v0
    if-eqz v0, :english
    invoke-virtual {{v0}}, Ljava/util/Locale;->getLanguage()Ljava/lang/String;
    move-result-object v0
    const-string v1, "es"
    invoke-virtual {{v1, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :english
    instance-of v1, p0, {QUICK}
    if-eqz v1, :other_es
    const-string v0, "Barra de accesos"
    goto :mode_label
    :other_es
    if-eqz v2, :wide_es
    const-string v0, "Píldora de búsqueda"
    goto :mode_label
    :wide_es
    const-string v0, "Barra grande · Lawnchair"
    goto :mode_label
    :english
    instance-of v1, p0, {QUICK}
    if-eqz v1, :other_en
    const-string v0, "Shortcut bar"
    goto :mode_label
    :other_en
    if-eqz v2, :wide_en
    const-string v0, "Search pill"
    goto :mode_label
    :wide_en
    const-string v0, "Full bar · Lawnchair"
    goto :mode_label
    :resource
{label}    :mode_label
""")


QUICK_SETTINGS = """
.method private static quickSettings(Landroidx/compose/runtime/Composer;)V
    .locals 6
    invoke-static {}, Lapp/lawnchair/personal/QuickBar;->settings()Lkotlin/jvm/functions/Function1;
    move-result-object v0
    sget-object v1, Landroidx/compose/ui/Modifier;->Companion:Landroidx/compose/ui/Modifier$Companion;
    const/high16 v2, 0x3f800000
    invoke-static {v1, v2}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth(Landroidx/compose/ui/Modifier;F)Landroidx/compose/ui/Modifier;
    move-result-object v1
    const/4 v2, 0x0
    move-object v3, p0
    const/4 v4, 0x0
    const/4 v5, 0x4
    invoke-static/range {v0 .. v5}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView(Lkotlin/jvm/functions/Function1;Landroidx/compose/ui/Modifier;Lkotlin/jvm/functions/Function1;Landroidx/compose/runtime/Composer;II)V
    return-void
.end method
"""


def apply(root):
    hotseat = Path(root) / "smali_classes13/app/lawnchair/hotseat"
    search = Path(root) / "smali_classes12/app/lawnchair/ui/preferences/components/search/DockSearchPreferencesKt.smali"
    mode = hotseat / "HotseatMode.smali"
    companion = hotseat / "HotseatMode$Companion.smali"
    new = hotseat / "PillHotseat.smali"
    quick = hotseat / "QuickHotseat.smali"
    if quick.exists():
        raise FileExistsError(quick)
    if new.exists():
        raise FileExistsError(new)
    edits = {
        new: pill((hotseat / "LawnchairHotseat.smali").read_text()),
        quick: pill((hotseat / "LawnchairHotseat.smali").read_text()).replace(PILL, QUICK).replace('"pill"', '"quick"'),
        mode: sealed_modes(mode.read_text()),
        companion: choices(companion.read_text()),
        search: picker(search.read_text()) + QUICK_SETTINGS,
    }
    for path, text in edits.items():
        path.write_text(text)
        print("Search pill:", path.name)


if __name__ == "__main__":
    apply(sys.argv[1])
