"""Expose Dock in the effects editor as a link, without sharing its draft."""
from pathlib import Path
import sys


VISUAL = "Lapp/lawnchair/ui/preferences/visual/"
EDITOR = VISUAL + "SurfaceEditor;"
PREFS = "Lapp/lawnchair/ui/preferences/"
DOCK = PREFS + "navigation/Dock;"
CONTEXT = "Landroid/content/Context;"
STRING = "Ljava/lang/String;"
COMPOSER = "Landroidx/compose/runtime/Composer;"
REDIRECT = f"{EDITOR}->redirectDock({CONTEXT}{STRING})Z"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Expected one Personal v6 match for {old!r}")
    return text.replace(old, new)


def editor(text):
    # Compose remembers a Function0 per chip. Use the native EffectLink
    # callback for Dock instead of updating the selected area. The activity
    # (v8) remains on the stack with its original selection and unsaved values.
    chip = VISUAL + "SurfaceEditor$$ExternalSyntheticLambda11;"
    link = VISUAL + "IllustrationKt$$ExternalSyntheticLambda0;"
    create = (f"    new-instance v2, {chip}\n\n"
              f"    invoke-direct {{v2, v0, v6}}, {chip}-><init>({STRING}Landroidx/compose/runtime/MutableState;)V")
    text = once(text, create, f"""    const-string v2, "dock"
    invoke-virtual {{v2, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :choose_area
    new-instance v2, {link}
    invoke-direct {{v2, v8, v0}}, {link}-><init>({CONTEXT}{STRING})V
    goto :chip_ready
    :choose_area
{create}
    :chip_ready""")

    title = f"""    invoke-static/range {{p0 .. p0}}, {VISUAL}IllustrationKt;->areaTitle({STRING})I

    move-result v2

    invoke-static {{v2, v0, v4}}, Landroidx/compose/ui/res/StringResources_androidKt;->stringResource(I{COMPOSER}I){STRING}

    move-result-object v2"""
    text = once(text, title, title + """
    move-object/from16 v1, p0
    const-string v3, "dock"
    invoke-virtual {v3, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v3
    if-eqz v3, :chip_label
    const-string v3, " ↗"
    invoke-virtual {v2, v3}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    :chip_label""")

    # Old intents can bypass Companion.show. Forward once, before setting
    # Compose content, and remove only this forwarding activity from history.
    create = "    invoke-super {p0, p1}, Landroidx/activity/ComponentActivity;->onCreate(Landroid/os/Bundle;)V"
    text = once(text, create, create + f"""
    invoke-virtual {{p0}}, {EDITOR}->getIntent()Landroid/content/Intent;
    move-result-object v0
    const-string v1, "area"
    invoke-virtual {{v0, v1}}, Landroid/content/Intent;->getStringExtra({STRING}){STRING}
    move-result-object v0
    invoke-static {{p0, v0}}, {REDIRECT}
    move-result v0
    if-eqz v0, :edit_effects
    invoke-virtual {{p0}}, {EDITOR}->finish()V
    return-void
    :edit_effects""")

    # A restored pre-upgrade selection can still be "dock". Keep the saved
    # array layout intact, including all old triples and DrawerToggle's flag.
    area = "    check-cast v0, Ljava/lang/String;\n\n    .line 66\n    return-object v0"
    text = once(text, area, """    check-cast v0, Ljava/lang/String;
    const-string v1, "dock"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :area_ready
    const-string v0, "home"
    :area_ready
    return-object v0""")

    # Exclude Dock both when copying into the draft and when saving. The
    # original save loop serializes even untouched areas. Its stale Dock
    # entry would otherwise undo edits made while this activity was paused.
    copy = ("    if-nez p4, :cond_1\n\n"
            f"    invoke-static {{p2}}, {EDITOR}->Editor$lambda$2(Landroidx/compose/runtime/MutableState;){STRING}")
    text = once(text, copy, """    const-string v9, "dock"
    invoke-virtual {v9, v7}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v9
    if-nez v9, :goto_1
""" + copy)
    save = f"    invoke-virtual {{v0, v1, v5}}, {VISUAL}SurfaceEffects;->save({CONTEXT}Ljava/util/Map;)V"
    text = once(text, save, """    const-string v2, "dock"
    invoke-interface {v5, v2}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
""" + save)
    return text + f"""
.method static redirectDock({CONTEXT}{STRING})Z
    .locals 2
    const-string v0, "dock"
    invoke-virtual {{v0, p1}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :done
    sget-object v1, {DOCK}->INSTANCE:{DOCK}
    invoke-static {{p0, v1}}, {PREFS}PreferenceActivity;->createIntent({CONTEXT}{PREFS}navigation/PreferenceRoute;)Landroid/content/Intent;
    move-result-object v1
    invoke-virtual {{p0, v1}}, {CONTEXT}->startActivity(Landroid/content/Intent;)V
    :done
    return v0
.end method
"""


def companion(text):
    # Covers the chip, EffectLink and legacy SurfaceEditor.show(ctx, "dock").
    intent = "    new-instance v1, Landroid/content/Intent;"
    return once(text, intent, f"""    invoke-static {{p1, p2}}, {REDIRECT}
    move-result v1
    if-eqz v1, :effects_intent
    return-void
    :effects_intent
""" + intent)


def copy_labels(text):
    # Update the action, confirmation title and body. Use the active Compose
    # locale, since the launcher's language can differ from the system one.
    for key, flag in (("v5_all", "v4"), ("v5_all", "v5"), ("v5_all_note", "v4")):
        original = (f"    sget v2, Lcom/android/launcher3/R$string;->{key}:I\n\n"
                    f"    invoke-static {{v2, v0, {flag}}}, Landroidx/compose/ui/res/StringResources_androidKt;->stringResource(I{COMPOSER}I){STRING}")
        text = once(text, original, f"""    const/4 v2, {int(key == 'v5_all_note'):#x}
    invoke-static {{v0, v2}}, {VISUAL}ComposableSingletons$SurfaceEditorKt;->copyLabel({COMPOSER}Z){STRING}""")
    return text + f"""
.method private static copyLabel({COMPOSER}Z){STRING}
    .locals 2
    invoke-static {{}}, Landroidx/compose/ui/platform/AndroidCompositionLocals_androidKt;->getLocalConfiguration()Landroidx/compose/runtime/ProvidableCompositionLocal;
    move-result-object v0
    invoke-interface {{p0, v0}}, {COMPOSER}->consume(Landroidx/compose/runtime/CompositionLocal;)Ljava/lang/Object;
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
    if-nez p1, :note_es
    const-string v0, "Copiar a todas las zonas salvo el dock"
    return-object v0
    :note_es
    const-string v0, "El dock conservará su estilo. Pulsa Aplicar para guardar el efecto en las demás zonas."
    return-object v0
    :english
    if-nez p1, :note_en
    const-string v0, "Copy to all areas except the dock"
    return-object v0
    :note_en
    const-string v0, "The dock will keep its style. Tap Apply to save this effect in the other areas."
    return-object v0
.end method
"""


def apply(root):
    visual = Path(root) / "smali_classes16" / VISUAL[1:]
    changes = {}
    for name, patch in (("SurfaceEditor", editor), ("SurfaceEditor$Companion", companion),
                        ("ComposableSingletons$SurfaceEditorKt", copy_labels)):
        path = visual / (name + ".smali")
        changes[path] = patch(path.read_text())
    for path, text in changes.items():
        path.write_text(text)
        print("Dock link:", path.name)


if __name__ == "__main__":
    apply(sys.argv[1])
