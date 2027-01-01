"""Add the drawer's optional 3D scene to the existing Personal v6 effects editor."""
from pathlib import Path

VISUAL = "app/lawnchair/ui/preferences/visual"
TOGGLE = f"L{VISUAL}/DrawerToggle;"
FINISH = f"L{VISUAL}/Finish;"
CONTEXT = "Landroid/content/Context;"
STATE = "Landroidx/compose/runtime/MutableState;"
COMPOSER = "Landroidx/compose/runtime/Composer;"
BITMAP = "Landroid/graphics/Bitmap;"


def apply(root):
    visual = Path(root) / "smali_classes16" / VISUAL
    file = visual / "SurfaceEditor.smali"
    toggle = visual / "DrawerToggle.smali"
    text = file.read_text()

    def patch(before, after):
        nonlocal text
        if text.count(before) != 1:
            raise ValueError(f"Expected one SurfaceEditor match for {before!r}")
        text = text.replace(before, after)

    # The editor already saves a mutable int[] across rotation. Append one flag
    # after the mode/tint/radius triples so 'apply to all' leaves it alone.
    init = """    invoke-static {v2}, Lkotlin/collections/CollectionsKt;->toIntArray(Ljava/util/Collection;)[I

    move-result-object v0"""
    patch(init, init + f"""
    invoke-static {{v0, p1}}, {TOGGLE}->initial([I{CONTEXT})[I
    move-result-object v0""")
    # Commit only on Save. SurfaceEffects.save then increments the revision and
    # refreshes both caches with the new value, including the 3D flag.
    save = f"    invoke-virtual {{v0, v1, v5}}, L{VISUAL}/SurfaceEffects;->save({CONTEXT}Ljava/util/Map;)V"
    patch(save, f"    invoke-static {{v1, p3}}, {TOGGLE}->save({CONTEXT}{STATE})V\n" + save)

    # Don't enqueue a second CPU wallpaper blur for every change of 3D depth.
    # Leaving this group disposes the previous job. Turning 3D off launches
    # the stock job again even if the source and the radius have not changed.
    blur = ("    invoke-static/range {v2 .. v7}, Landroidx/compose/runtime/EffectsKt;->LaunchedEffect("
            f"Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Lkotlin/jvm/functions/Function2;{COMPOSER}I)V")
    patch(blur, f"""    move-object/from16 v7, v17
    invoke-static {{v15, v7}}, {TOGGLE}->active({STATE}{STATE})Z
    move-result v7
    if-eqz v7, :drawer_blur
    invoke-virtual {{v9}}, {FINISH}->getMode()I
    move-result v7
    add-int/lit8 v7, v7, -0x2
    if-nez v7, :drawer_blur
    const v7, 0x5bf0569b
    invoke-interface {{v6, v7}}, {COMPOSER}->startReplaceGroup(I)V
    goto :drawer_blur_done
    :drawer_blur
    const v7, 0x5bf0569c
    invoke-interface {{v6, v7}}, {COMPOSER}->startReplaceGroup(I)V
    const/4 v7, 0x0
{blur}
    :drawer_blur_done
    invoke-interface {{v6}}, {COMPOSER}->endReplaceGroup()V""")

    # Editor$lambda$26: mode 2 is already established here. Prefer the current
    # 3D scene before selecting the blurred or raw wallpaper. Keep the same
    # illustration, icon overlay and opacity preview used by the other modes.
    photo = f"    invoke-static/range {{p8 .. p8}}, L{VISUAL}/SurfaceEditor;->Editor$lambda$16({STATE}){BITMAP}"
    patch(photo, f"""    invoke-static {{v5, v6}}, {TOGGLE}->active({STATE}{STATE})Z
    move-result v2
    if-eqz v2, :drawer_photo
    invoke-virtual/range {{p7 .. p7}}, {FINISH}->getRadius()I
    move-result v2
    invoke-static {{v8, v2}}, Lapp/lawnchair/personal/DrawerScene;->preview({CONTEXT}I){BITMAP}
    move-result-object v2
    if-nez v2, :goto_b
    :drawer_photo
""" + photo)

    # The boolean returned from the row bypasses the unavailable-wallpaper
    # warning only for this drawer scene. Keep the original Compose groups.
    loaded = f"    invoke-static/range {{p10 .. p10}}, L{VISUAL}/SurfaceEditor;->Editor$lambda$10({STATE})Z"
    patch(loaded, f"""    invoke-static {{v8, v5, v3, v4, v6}}, {TOGGLE}->row({CONTEXT}{FINISH}{STATE}{STATE}{COMPOSER})Z
    move-result v0
    if-nez v0, :cond_23
""" + loaded)

    # Give the depth slider a distinct argument so Compose also re-renders
    # Level on a toggle when its numeric value didn't change. Resource id zero
    # is internal only. Always call stringResource with a real resource.
    radius = "    sget v1, Lcom/android/launcher3/R$string;->v5_radius:I"
    patch(radius, radius + f"""
    invoke-static {{v12, v13}}, {TOGGLE}->active({STATE}{STATE})Z
    move-result v0
    if-eqz v0, :drawer_radius
    const/4 v1, 0x0
    :drawer_radius""")
    label = f"""    invoke-static {{v2, v4, v1}}, Landroidx/compose/ui/res/StringResources_androidKt;->stringResource(I{COMPOSER}I)Ljava/lang/String;

    move-result-object v59"""
    patch(label, """    move v0, v2
    if-nez v0, :drawer_resource
    sget v0, Lcom/android/launcher3/R$string;->v5_radius:I
    :drawer_resource
""" + label.replace("{v2,", "{v0,") + f"""
    if-nez v2, :drawer_label
    invoke-static/range {{p0 .. p0}}, {TOGGLE}->depthLabel({CONTEXT})Ljava/lang/String;
    move-result-object v59
    :drawer_label""")
    if toggle.exists():
        raise FileExistsError(toggle)
    toggle.write_text(ROW)
    file.write_text(text)


# Use the same SwitchPreference as the rest of Lawnchair, including the
# preference row tap target, TalkBack semantics and haptic feedback.
ROW = f""".class final {TOGGLE}
.super Ljava/lang/Object;
.implements Lkotlin/jvm/functions/Function1;

.field private final values:{STATE}

.method private constructor <init>({STATE})V
    .locals 0
    invoke-direct {{p0}}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, {TOGGLE}->values:{STATE}
    return-void
.end method

.method private static prefs({CONTEXT})Landroid/content/SharedPreferences;
    .locals 2
    const-string v0, "home_effects_v5"
    const/4 v1, 0x0
    invoke-virtual {{p0, v0, v1}}, {CONTEXT}->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    return-object v0
.end method

.method static initial([I{CONTEXT})[I
    .locals 3
    invoke-static {{p1}}, {TOGGLE}->prefs({CONTEXT})Landroid/content/SharedPreferences;
    move-result-object v0
    const-string v1, "drawer_3d"
    const/4 v2, 0x0
    invoke-interface {{v0, v1, v2}}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    move-result v0
    invoke-static {{p0, v0}}, {TOGGLE}->copy([IZ)[I
    move-result-object v0
    return-object v0
.end method

.method private static copy([IZ)[I
    .locals 3
    array-length v0, p0
    rem-int/lit8 v1, v0, 0x3
    if-nez v1, :has_flag
    add-int/lit8 v0, v0, 0x1
    :has_flag
    invoke-static {{p0, v0}}, Ljava/util/Arrays;->copyOf([II)[I
    move-result-object v2
    add-int/lit8 v0, v0, -0x1
    aput p1, v2, v0
    return-object v2
.end method

.method private static checked({STATE})Z
    .locals 3
    invoke-interface {{p0}}, Landroidx/compose/runtime/State;->getValue()Ljava/lang/Object;
    move-result-object v0
    check-cast v0, [I
    array-length v1, v0
    rem-int/lit8 v2, v1, 0x3
    if-nez v2, :has_flag
    const/4 v2, 0x0
    return v2
    :has_flag
    add-int/lit8 v1, v1, -0x1
    aget v2, v0, v1
    if-eqz v2, :off
    const/4 v2, 0x1
    return v2
    :off
    const/4 v2, 0x0
    return v2
.end method

.method static save({CONTEXT}{STATE})V
    .locals 3
    invoke-static {{p0}}, {TOGGLE}->prefs({CONTEXT})Landroid/content/SharedPreferences;
    move-result-object v0
    invoke-interface {{v0}}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;
    move-result-object v0
    const-string v1, "drawer_3d"
    invoke-static {{p1}}, {TOGGLE}->checked({STATE})Z
    move-result v2
    invoke-interface {{v0, v1, v2}}, Landroid/content/SharedPreferences$Editor;->putBoolean(Ljava/lang/String;Z)Landroid/content/SharedPreferences$Editor;
    invoke-interface {{v0}}, Landroid/content/SharedPreferences$Editor;->apply()V
    return-void
.end method

.method public final invoke(Ljava/lang/Object;)Ljava/lang/Object;
    .locals 3
    iget-object v0, p0, {TOGGLE}->values:{STATE}
    invoke-interface {{v0}}, Landroidx/compose/runtime/State;->getValue()Ljava/lang/Object;
    move-result-object v1
    check-cast v1, [I
    check-cast p1, Ljava/lang/Boolean;
    invoke-virtual {{p1}}, Ljava/lang/Boolean;->booleanValue()Z
    move-result v2
    invoke-static {{v1, v2}}, {TOGGLE}->copy([IZ)[I
    move-result-object v1
    invoke-interface {{v0, v1}}, {STATE}->setValue(Ljava/lang/Object;)V
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
.end method

.method private static isDrawer({STATE})Z
    .locals 2
    invoke-interface {{p0}}, Landroidx/compose/runtime/State;->getValue()Ljava/lang/Object;
    move-result-object v0
    const-string v1, "drawer"
    invoke-virtual {{v1, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    return v0
.end method

.method static active({STATE}{STATE})Z
    .locals 1
    invoke-static {{p1}}, {TOGGLE}->isDrawer({STATE})Z
    move-result v0
    if-eqz v0, :end
    invoke-static {{p0}}, {TOGGLE}->checked({STATE})Z
    move-result v0
    :end
    return v0
.end method

.method private static spanish({CONTEXT})Z
    .locals 2
    invoke-virtual {{p0}}, {CONTEXT}->getResources()Landroid/content/res/Resources;
    move-result-object v0
    invoke-virtual {{v0}}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
    move-result-object v0
    invoke-virtual {{v0}}, Landroid/content/res/Configuration;->getLocales()Landroid/os/LocaleList;
    move-result-object v0
    const/4 v1, 0x0
    invoke-virtual {{v0, v1}}, Landroid/os/LocaleList;->get(I)Ljava/util/Locale;
    move-result-object v0
    invoke-virtual {{v0}}, Ljava/util/Locale;->getLanguage()Ljava/lang/String;
    move-result-object v0
    const-string v1, "es"
    invoke-virtual {{v1, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    return v0
.end method

.method static depthLabel({CONTEXT})Ljava/lang/String;
    .locals 1
    invoke-static {{p0}}, {TOGGLE}->spanish({CONTEXT})Z
    move-result v0
    if-eqz v0, :en
    const-string v0, "Profundidad 3D"
    return-object v0
    :en
    const-string v0, "3D depth"
    return-object v0
.end method

.method static row({CONTEXT}{FINISH}{STATE}{STATE}{COMPOSER})Z
    .locals 10
    const/4 v0, 0x0
    invoke-virtual {{p1}}, {FINISH}->getMode()I
    move-result v1
    const/4 v2, 0x2
    if-ne v1, v2, :empty
    invoke-static {{p3}}, {TOGGLE}->isDrawer({STATE})Z
    move-result v1
    if-eqz v1, :empty
    const v1, 0x5bf0569d
    invoke-interface {{p4, v1}}, {COMPOSER}->startReplaceGroup(I)V
    invoke-static {{p2}}, {TOGGLE}->checked({STATE})Z
    move-result v0
    new-instance v1, {TOGGLE}
    invoke-direct {{v1, p2}}, {TOGGLE}-><init>({STATE})V
    const-string v2, "Gaussian Splatting 3D"
    const/4 v3, 0x0
    invoke-static {{p0}}, {TOGGLE}->spanish({CONTEXT})Z
    move-result v4
    if-eqz v4, :en
    const-string v4, "Simula profundidad con tu fondo o con sus colores si Android oculta la imagen."
    goto :render
    :en
    const-string v4, "Simulate depth using your wallpaper, or its colors if Android hides the image."
    :render
    const/4 v5, 0x1
    const/4 v6, 0x0
    move-object v7, p4
    const/4 v8, 0x0
    const/16 v9, 0x68
    invoke-static/range {{v0 .. v9}}, Lapp/lawnchair/ui/preferences/components/controls/SwitchPreferenceKt;->SwitchPreference(ZLkotlin/jvm/functions/Function1;Ljava/lang/String;Landroidx/compose/ui/Modifier;Ljava/lang/String;ZLkotlin/jvm/functions/Function0;{COMPOSER}II)V
    goto :end
    :empty
    const v1, 0x5bf0569e
    invoke-interface {{p4, v1}}, {COMPOSER}->startReplaceGroup(I)V
    :end
    invoke-interface {{p4}}, {COMPOSER}->endReplaceGroup()V
    return v0
.end method
"""
