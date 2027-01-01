"""Connect Personalize's built-in wallpaper strip to its process cache."""
from pathlib import Path
import sys

POPUP = Path("smali_classes5/app/lawnchair/ui/popup")
CACHE = "Lapp/lawnchair/personal/WallpaperThumbnails;"
SCENE = "Lapp/lawnchair/ui/popup/WallpaperScene;"
LIST = "Ljava/util/List;"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected Personal v6 thumbnail call site: {old}")
    return text.replace(old, new)


def apply(root):
    launcher = root / "smali_classes17/app/lawnchair/LawnchairLauncher.smali"
    sheet = root / POPUP / "HomeStyleSheetKt.smali"
    worker = root / POPUP / "HomeStyleSheetKt$showHomeStyleSheet$1$1$featured$2$1$1.smali"

    # v6's static featured list contains only artwork enums. Avoid capturing
    # the activity or waiting for the first sheet composition to start the job.
    checkpoint = "    invoke-virtual {v1}, Lapp/lawnchair/data/AppDatabase;->checkpointSync()V"
    startup = once(launcher.read_text(), checkpoint, checkpoint + f"""
    invoke-static {{}}, {SCENE}->access$getFeatured$cp(){LIST}
    move-result-object v1
    invoke-static {{v1}}, {CACHE}->warm({LIST})V""")

    content = once(sheet.read_text(),
                   f"Lkotlin/collections/CollectionsKt;->emptyList(){LIST}",
                   f"{CACHE}->initial(){LIST}")

    # Keep the existing cancellable produceState and dispatch context. Only
    # replace the body of its non-suspending map over the five featured scenes.
    source = worker.read_text()
    start = "    check-cast v0, Ljava/lang/Iterable;"
    end = "    return-object v2"
    if source.count(start) != 1 or source.count(end) != 1:
        raise ValueError("Unexpected Personal v6 featured wallpaper mapping")
    before, body = source.split(start)
    mapping, after = body.split(end)
    if f"{SCENE}->render(II)Landroid/graphics/Bitmap;" not in mapping:
        raise ValueError("Expected the original scene renderer")
    updated = before + f"""    invoke-static {{v0}}, {CACHE}->load({LIST}){LIST}
    move-result-object v0
    return-object v0""" + after

    launcher.write_text(startup)
    sheet.write_text(content)
    worker.write_text(updated)


if __name__ == "__main__":
    apply(Path(sys.argv[1]))
