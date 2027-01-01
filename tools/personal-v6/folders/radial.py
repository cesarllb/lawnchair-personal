"""Intercept only the open actions, after the original cover and state guards."""
from pathlib import Path
import sys


def apply(root):
    base = Path(root)
    click = base / "smali_classes5/com/android/launcher3/touch/ItemClickHandler.smali"
    swipe = base / "smali_classes18/app/lawnchair/gestures/folder/FolderCoverModeGestureListener.smali"
    icon = "Lcom/android/launcher3/folder/FolderIcon;"
    gesture = "Lapp/lawnchair/gestures/folder/FolderCoverModeGestureListener;"
    radial = f"Lapp/lawnchair/personal/RadialFolder;->tryOpen({icon})Z"
    original = "    invoke-virtual {v0}, Lcom/android/launcher3/folder/Folder;->animateOpen()V"
    for path, method, guard, hook in [
        (click, "onClickFolderIcon(Landroid/view/View;)V", "->launchCoverApp(", f"""
    invoke-static {{v2}}, {radial}
    move-result v1
    if-nez v1, :opened_folder"""),
        (swipe, "onSwipeTop(F)Z", "->animateSwipe(", f"""
    iget-object v1, p0, {gesture}->folderIcon:{icon}
    invoke-static {{v1}}, {radial}
    move-result v1
    if-nez v1, :opened_folder"""),
    ]:
        src = path.read_text()
        start = src.index(" " + method + "\n")
        end = src.index(".end method", start)
        body = src[start:end]
        if (body.count(original) != 1 or guard not in body.split(original)[0]
                or ":opened_folder" in src or radial in src):
            raise ValueError(f"Unexpected folder opener in {path}")
        # Keep the original statistics and the gesture's return value in both cases.
        body = body.replace(original, f"{hook}\n{original}\n    :opened_folder")
        path.write_text(src[:start] + body + src[end:])


if __name__ == "__main__":
    apply(sys.argv[1])
