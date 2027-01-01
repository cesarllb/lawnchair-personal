"""Check that the v6.8 hooks survive DEX assembly, signing and packaging."""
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
    ordered(code, "FolderLongPress.startLongPressAction", "FolderResize;.menuItem:",
            "if-eqz", "FolderOptions;.title:", "FolderOptions;.<init>")
    ordered(code, "FolderResize.resizeSquare", ".placement:", "if-eqz", ".resize:")
    ordered(code, "FolderCoverModeGestureListener.onSwipeTop", ".isDestroyed:",
            "RadialFolder;.tryOpen:", "if-nez", "Folder;.animateOpen:")
    code = dump(25)
    ordered(code, "FolderOptions.apply", ".editable:", ".resizeSquare:", ".noSpace:",
            ".setOption:", ".setOption:", ".onItemsChanged:")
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
