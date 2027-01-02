"""Verify Material tab dispatch, state and effects navigation in the compiled APK."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


def method(code, name):
    _, found, rest = code.partition(name + ":(")
    assert found, name
    return rest.split("      catches ", 1)[0]


def ordered(code, *items):
    for item in items:
        _, found, code = code.partition(item)
        assert found, item


def destination(code, branch):
    address = re.search(branch + r" ([0-9a-f]+)", code)[1]
    return code.split("|" + address + ":", 1)[1]


def verify(apk, work):
    tool = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"

    def read(index):
        dex = apk.extract(f"classes{index}.dex", work)
        return subprocess.check_output([tool, "-d", dex], encoding="utf-8", errors="replace")

    launcher = read(7)
    sizes = method(launcher, "DeviceProfile.updateHotseatSizes")
    ordered(sizes, ".getHotseatBottomFactor:", "move v9, v8", ".isVerticalBarLayout:",
            ".isQsbInline:", ".isQsbOnTop:", "DockMetrics;.row:", ".hotseatCellHeightPx:",
            "instance-of v0, v2, Lapp/lawnchair/hotseat/QuickHotseat;", "if-eqz v0,",
            "QuickGeometry;.<init>:", "QuickGeometry;.bottom:", ".hotseatBarBottomSpacePx:",
            "move v3, v4", "goto ", ".getQsbHeight:", "DockMetrics;.height:", ".hotseatBarSizePx:")
    native = sizes.split("instance-of v0, v2, Lapp/lawnchair/hotseat/QuickHotseat;")[1]
    assert "QuickGeometry;" not in destination(native, "if-eqz v0,")
    ordered(method(launcher, "DeviceProfile.updateInsets"), ".set:", ".quickGeometry:", "if-eqz",
            ".hotseatBarSizePx:", "if-lez", "sub-int/2addr", "QuickGeometry;.bottom:",
            ".hotseatBarBottomSpacePx:", "add-int/2addr", ".hotseatBarSizePx:")
    ordered(method(launcher, "Hotseat.onMeasure"), ".quickGeometry:", "if-eqz", "QuickGeometry;.height:",
            "goto ", ".getQsbHeight:", "PillSlot;.measure:")
    ordered(method(launcher, "Hotseat.onLayout"), ".quickGeometry:", "if-eqz", "QuickGeometry;.layout:",
            "return-void", "PillSlot;.layout:")
    screens = read(14)
    outer = method(screens, "DockPreferencesKt.DockPreferencesPreview$lambda$0$0")
    assert ".clipToBottomPercentage:" not in outer and ".DummyLauncherBox:" not in outer
    preview = method(screens, "DockPreferencesKt.DockPreferencesPreview$lambda$0$0$0")
    assert ".WallpaperPreview:" not in preview and ".toArray:" not in preview
    ordered(preview, ".startMovableGroup:", ".createPreviewIdp:", ".createPreviewView:",
            "DockControls;.preview:", ".AndroidView:", ".endMovableGroup:", ".endMovableGroup:")
    dock = method(screens, "DockPreferencesKt.DockPreferences$lambda$0$0")
    ordered(dock, ".DockPreferencesPreview:", ".dock:", "if-eqz v2,", "if-ne v2, v13,",
            ".startReplaceGroup:", "DockControls;.title:", ".PreferenceGroup-", "goto ")
    dock = dock.split(".dock:", 1)[1]
    ordered(destination(dock, "if-eqz v2,"), ".startReplaceGroup:", ".dockLayout:", ".GridSettings:",
            ".icons:I", ".PreferenceGroup-", ".endReplaceGroup:")
    gallery = method(screens, "DockPreferencesKt.dockLayout")
    ordered(gallery, "DockControls;.floating:", ".getHotseatBackgroundCornerRadius:", ".getDockAdapter:",
            ".getHotseatBGHorizontalInsetLeft:", ".getHotseatBGVerticalInsetTop:",
            ".getHotseatBGHorizontalInsetRight:", ".getHotseatBGVerticalInsetBottom:",
            ".getHotseatBottomFactor:", ".getDockAdapter:", ".getPageIndicatorHeightFactor:",
            ".getDockAdapter:", ".getHotseatMode:", ".getDockAdapter:", ".getHotseatColumns:",
            ".getHotseatRows:", "DockGallery;.bind:", "DockGallery;.factory:", ".AndroidView:")
    assert gallery.count(".getAdapter:") == 6
    background = method(screens, "DockPreferencesKt.HotseatBackgroundSettings$lambda$0")
    ordered(background, ".getHotseatBackgroundColor:", ".ColorPreference:", "DockControls;.effects:")
    assert ".SliderPreference:" not in background
    grid = method(screens, "DockPreferencesKt.GridSettings$lambda$0")
    assert ".getHotseatBottomFactor:" not in grid and ".getPageIndicatorHeightFactor:" not in grid
    ordered(destination(dock, "if-ne v2, v13,"), ".startReplaceGroup:", ".DockSearchPreference:", "goto ")
    assert dock.count(".DockSearchPreference:") == 1
    folders = method(screens, "ComposableSingletons$FolderPreferencesKt.lambda_912492455$lambda$0")
    ordered(folders, ".VisualHelp:", ".folders:", "if-nez v3,", ".startReplaceGroup:",
            ".general_label:I", ".PreferenceGroup-", "goto ")
    layout = destination(folders.split(".folders:", 1)[1], "if-nez v3,")
    ordered(layout, ".startReplaceGroup:", ".grid:I", ".PreferenceGroup-", ".getDockAdapter:",
            ".icons:I", ".PreferenceGroup-", ".endReplaceGroup:")
    ordered(method(screens, "PreferenceAdapterKt.folderColumnsAdapter"),
            ".collectAsStateWithLifecycle:", ".getDockWriteScope$lawnchair:", ".updateRememberedValue:")
    for name, flags, call in [("Row", "#3e", ".PrimaryTabRow-"), ("", "#1ec", ".Tab-"),
                              ("Text", "#0003fffe", ".Text-")]:
        ordered(method(screens, "DockPreferencesKt.preferenceTab" + name), flags, call)

    surfaces = read(16)
    assert "DockSample;.wallpaperRoot:" in surfaces and "DockSample;.wallpaperOffset:" in surfaces
    ordered(method(surfaces, "SurfaceEditor.redirectDock"),
            ".createIntent:", ".fromEffects:", ".startActivity:")
    helper = read(25)
    ordered(method(helper, "QuickGeometry.layout"), ".getParent:", ".getWidth:", ".getHeight:",
            ".bottom:", ".getPaddingBottom:", ".measure:", ".layout:")
    ordered(method(helper, "DockBackdrop.rebuild"), "DockShape;.update:", "DockShape;.fitShortcuts:")
    ordered(method(helper, "DockGallery$Sketch.shortcuts"), "QuickGeometry;.margin:",
            "DockMetrics;.height:", "DockShape;.update:", "DockShape;.fitShortcuts:")
    assert "DockShape;.shortcutRadius:" in method(helper, "QuickBar.outline")
    ordered(method(helper, "DockSample.onMeasure"), ".findViewById:", ".setVisibility:", ".measure:",
            ".getMeasuredHeight:", ".setMeasuredDimension:")
    ordered(method(helper, "PreferenceTabs.row"), ".rememberSaveable:", ".getIntValue:", ".preferenceTabRow:")
    ordered(method(helper, "PreferenceTabs.dock"), ".getBooleanExtra:", ".SideEffect:", ".row:")
    for label in ["Diseño", "Fondo", "Barra", "Estilo", "Layout", "Bar", "Style"]:
        assert f'"{label}"' in method(helper, "PreferenceTabs.<clinit>")
    assert ".getAdapter:(Lcom/patrykmichalik/opto/" not in method(
        read(12), "DockSearchPreferencesKt.DockSearchPreference")


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as source, tempfile.TemporaryDirectory() as tmp:
        verify(source, tmp)
    print("Dock, folders, search, tab persistence and effects entry verified in DEX 12/14/16/25")
