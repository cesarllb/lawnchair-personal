"""Check that the folder hooks survive DEX assembly, signing and packaging."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile


def ordered(code, name, *steps):
    _, found, rest = code.partition(name + ":(")
    assert found, name
    body = rest.split("      catches ", 1)[0]
    for step in steps:
        _, found, body = body.partition(step)
        assert found, (name, step)


def check(apk, tmp):
    tool = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"

    def dump(index):
        dex = apk.extract(f"classes{index}.dex", tmp)
        return subprocess.check_output([tool, "-d", dex], encoding="utf-8", errors="replace")

    code = dump(5)
    ordered(code, "ItemClickHandler.onClickFolderIcon", ".isDestroyed:", ".launchCoverApp:",
            "RadialFolder;.tryOpen:", "if-nez", "Folder;.animateOpen:")
    code = dump(17)
    ordered(code, "ExpandedFolderPreview.<init>", "FolderLook;.large:", "if-eqz", "LargeFolderPanel;.<init>")
    ordered(code, "ExpandedFolderPreview$Page.draw", "LargeFolderPanel;.badges:")
    ordered(code, "ExpandedFolderGrid.appAt", ".indexAt:", ".mLargeGrid:", "if-eqz", "return ")
    ordered(code, "FolderIcon.updateDotInfo", "LargeFolderPanel;.reset:", "LargeFolderPanel;.record:")
    code = dump(18)
    ordered(code, "FolderLongPress.startLongPressAction", "FolderResize;.dragItem:",
            "if-eqz", ".action_resize:", ".clickListener:", ".editableDock:", ".dock_edit_title:",
            "FolderOptions;.title:", "FolderOptions;.<init>", ".v5_widgets:", "#int 4 ",
            "FolderOptions;.<init>", ".homeLocked:", ".home_screen_unlock:",
            "OptionsPopupView;.show:", ".deep_shortcuts_start_drag_threshold:")
    ordered(code, "FolderLongPress.editableDock", ".container:", ".isAttachedToWindow:",
            ".isWorkspaceLocked:", "DockEditor;.canEdit$lawnchair:")
    ordered(code, "FolderLongPress.onLongClick", ".homeLocked:", "if-eqz", "OptionsPopupView;.$r8$")
    ordered(code, "FolderLongPress$startLongPressAction$1.onPreDragEnd", ".setIconVisible:",
            "if-eqz", ".close:", ".setVisibility:")
    for index, tab in enumerate((0, 4)):
        ordered(code, f"FolderLongPress.bindFooter$lambda${index}", f"#int {tab} ",
                "FolderOptions;.<init>", "FolderOptions;.onLongClick:")
    ordered(code, "FolderResize.dragItem", ".canEdit:", "if-nez", "return-object")
    ordered(code, "FolderResize.dragItem$lambda$0", ".post:")
    ordered(code, "FolderResize.dragItem$lambda$0$0", ".canEdit:", "if-eqz",
            "FolderResizeFrame;.<init>", "FolderResizeFrame;.show:")
    ordered(code, "FolderResize.fits", ".canEdit:", "if-eqz", ".placement:", "if-eqz")
    ordered(code, "FolderResize.resizeTo", ".canEdit:", "if-eqz", ".placement:", "if-eqz", ".resize:")
    ordered(code, "FolderResize.resize", ".canEdit:", ".canPlace:", ".modifyItemInDatabase:",
            ".markCellsAsOccupiedForView:", ".onItemsChanged:")
    ordered(code, "FolderCoverModeGestureListener.onSwipeTop", ".isDestroyed:",
            "RadialFolder;.tryOpen:", "if-nez", "Folder;.animateOpen:")
    code = dump(25)
    ordered(code, "FolderOptions.onLongClick", ".closeAllOpenViews:", "FolderSession;.<init>",
            "FolderSession;.editable:", "FolderOptions$Editor;.<init>", ".show:")
    for page in ("size", "style", "opening", "decorations", "widgets"):
        ordered(code, "FolderOptions$Editor.render", "FolderSample;.showTab:", f"Editor;.{page}:")
    ordered(code, "FolderOptions$Editor.pick", "FolderSession;.editable:", ".available:",
            "DockWidgetPickerActivity$Companion;.open$lawnchair:")
    ordered(code, "FolderSession.apply", ".editable:", "FolderResize;.resizeTo:", ".setTitle:",
            ".onTitleChanged:", ".reapplyItemInfo:", ".option:", "StudioStore;.setDecor:",
            "SurfaceEffects;.save:", ".onItemsChanged:")
    ordered(code, "RadialFolder.tryOpen", "FolderLook;.circular:", ".isTouchExplorationEnabled:",
            ".getContents:", "OrbitLayout;.fit:", ".showAtLocation:")
    ordered(code, "RadialFolder.openFullFolder", ".dismiss:", ".current:", "Folder;.animateOpen:")
    ordered(code, "RadialFolder.dispatchTouchEvent", ".finishEntry:", ".isRunning:", ".stopMotion:",
            "OrbitWheel;.begin:", "OrbitWheel;.move:", "OrbitWheel;.dragged:", "OrbitWheel;.release:",
            ".performClick:", ".settle:")
    ordered(code, "RadialFolder.drawWheel", "OrbitWheel;.item:", ".bind:", "OrbitWheel;.angle:",
            ".setTranslationX:", ".setTranslationY:", "OrbitWheel;.opacity:")
    ordered(code, "RadialFolder.settle", ".areAnimatorsEnabled:", "OrbitWheel;.duration:",
            ".addUpdateListener:", "ValueAnimator;.start:")
    ordered(code, "RadialFolder.stopMotion", "ValueAnimator;.cancel:")
    assert "ItemClickHandler;.onClickAppShortcut:" in code


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        check(apk, tmp)
    print("Folder style, drawing, touch, swipe, rotation and inertia verified")
