"""Add per-folder style and opening choices to the existing Personal popup."""
from pathlib import Path
import sys


folder = "Lapp/lawnchair/gestures/folder/FolderResize;"
option = "Lcom/android/launcher3/views/OptionsPopupView$OptionItem;"
controls = "Lapp/lawnchair/personal/FolderOptions;"
event = "Lcom/android/launcher3/logging/StatsLogManager$EventEnum;"
launcher = "Lcom/android/launcher3/Launcher;"
icon = "Lcom/android/launcher3/folder/FolderIcon;"
rect = "Landroid/graphics/Rect;"


def apply(root):
    directory = Path(root) / "smali_classes18/app/lawnchair/gestures/folder"
    press = directory / "FolderLongPress.smali"
    size = directory / "FolderResize.smali"
    popup = press.read_text()
    resize = size.read_text()

    # Index 0 is occupied by Edit dock only for hotseat folders. Index 1
    # is non-null only on editable desktop folders. Use the empty slot and
    # keep v9 (the popup's arrow flag), the drag listener and all rows intact.
    anchor = f"""    invoke-virtual {{v8, v2, v0}}, {folder}->menuItem({launcher}{icon}){option}

    move-result-object v8

    const/4 v9, 0x1

    aput-object v8, v7, v9"""
    if popup.count(anchor) != 1 or controls in popup:
        raise ValueError("Unexpected Personal folder popup")
    popup = popup.replace(anchor, anchor + f"""
    if-eqz v8, :skip_folder_options
    const/4 v15, 0x0
    aget-object v10, v7, v15
    if-nez v10, :skip_folder_options
    new-instance v10, {option}
    invoke-static {{v2}}, {controls}->title(Landroid/content/Context;)Ljava/lang/String;
    move-result-object v11
    sget v12, Lcom/android/launcher3/R$drawable;->ic_folder:I
    invoke-virtual {{v2, v12}}, {launcher}->getDrawable(I)Landroid/graphics/drawable/Drawable;
    move-result-object v12
    iget-object v13, v8, {option}->eventId:{event}
    new-instance v14, {controls}
    invoke-direct {{v14, v2, v0}}, {controls}-><init>({launcher}{icon})V
    invoke-direct {{v10, v11, v12, v13, v14}}, {option}-><init>(Ljava/lang/CharSequence;Landroid/graphics/drawable/Drawable;{event}Landroid/view/View$OnLongClickListener;)V
    aput-object v10, v7, v15
    :skip_folder_options""")

    # Use the same placement search and final validation as the 1..3 editor.
    # A failed attempt must leave the size and both choices untouched.
    placement = f"placement({launcher}{icon}II){rect}"
    commit = f"resize({launcher}{icon}{rect})Z"
    if (f".method private final {placement}" not in resize or
            f".method public final {commit}" not in resize or "resizeSquare(" in resize):
        raise ValueError("Unexpected Personal folder placement logic")
    resize += f"""
.method public final resizeSquare({launcher}{icon}I)Z
    .locals 1
    invoke-direct {{p0, p1, p2, p3, p3}}, {folder}->{placement}
    move-result-object v0
    if-eqz v0, :no_space
    invoke-virtual {{p0, p1, p2, v0}}, {folder}->{commit}
    move-result v0
    return v0
    :no_space
    const/4 v0, 0x0
    return v0
.end method
"""
    press.write_text(popup)
    size.write_text(resize)


if __name__ == "__main__":
    apply(sys.argv[1])
