"""Install the optional home rail and expose the editor in both native home menus."""
from pathlib import Path
import sys


def insert(path, anchor, call, before=False):
    text = path.read_text()
    if text.count(anchor) != 1:
        raise ValueError(f"Unexpected Personal v6 code at {path}: {anchor!r}")
    path.write_text(text.replace(anchor, call + anchor if before else anchor + call))


root = Path(sys.argv[1])
launcher = root / "smali_classes17/app/lawnchair/LawnchairLauncher.smali"
insert(launcher, "    invoke-super {p0, p1}, Lcom/android/launcher3/uioverrides/QuickstepLauncher;->onCreate(Landroid/os/Bundle;)V",
       "\n\n    invoke-static {p0}, Lapp/lawnchair/personal/SliderRail;->install(Lcom/android/launcher3/Launcher;)V")
sheet = root / "smali_classes5/app/lawnchair/ui/popup/HomeStyleSheetKt.smali"
insert(sheet, "    invoke-static {v0}, Lcom/android/launcher3/views/OptionsPopupView;->getOptions(Lcom/android/launcher3/Launcher;)Ljava/util/ArrayList;\n\n    move-result-object v0",
       "\n\n    invoke-static {p0, v0}, Lapp/lawnchair/personal/SliderEntry;->add(Lcom/android/launcher3/Launcher;Ljava/util/ArrayList;)V")
settings = root / "smali_classes14/app/lawnchair/ui/preferences/destinations/HomeScreenPreferencesKt.smali"
insert(settings, "    .line 93\n    sget v0, Lcom/android/launcher3/R$string;->general_label:I",
       "    invoke-static {v13}, Lapp/lawnchair/ui/preferences/destinations/HomeScreenPreferencesKt;->sliderSettings(Landroidx/compose/runtime/Composer;)V\n\n", before=True)
with settings.open("a") as out:
    out.write("""
.method private static sliderSettings(Landroidx/compose/runtime/Composer;)V
    .locals 6
    invoke-static {}, Lapp/lawnchair/personal/SliderEntry;->settings()Lkotlin/jvm/functions/Function1;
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
""")
