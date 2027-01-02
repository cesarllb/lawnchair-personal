"""Route folder actions to the native resize frame and one folder editor."""
from pathlib import Path
import re
import sys


folder = "Lapp/lawnchair/gestures/folder/FolderResize;"
long_press = "Lapp/lawnchair/gestures/folder/FolderLongPress;"
option = "Lcom/android/launcher3/views/OptionsPopupView$OptionItem;"
controls = "Lapp/lawnchair/personal/FolderOptions;"
event = "Lcom/android/launcher3/logging/StatsLogManager$EventEnum;"
ignore = "Lcom/android/launcher3/logging/StatsLogManager$LauncherEvent;"
launcher = "Lcom/android/launcher3/Launcher;"
icon = "Lcom/android/launcher3/folder/FolderIcon;"
info = "Lcom/android/launcher3/model/data/FolderInfo;"
rect = "Landroid/graphics/Rect;"
dock = "Lapp/lawnchair/hotseat/DockEditor;"
view = "Landroid/view/View;"
click = "Landroid/view/View$OnLongClickListener;"
context = "Landroid/content/Context;"
drawable = "Landroid/graphics/drawable/Drawable;"
prefs = "Lapp/lawnchair/preferences2/PreferenceManager2;"
pref = "Lcom/patrykmichalik/opto/core/PreferenceImpl;"
label = "Ljava/lang/CharSequence;"
row = f"{option}-><init>({label}{drawable}{event}{click})V"
resource_row = f"{option}-><init>({context}II{event}{click})V"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected folder popup around {old}")
    return text.replace(old, new)


def shortcuts(popup, toggle):
    # The popup already has a pre-drag listener. Leave the threshold and drag
    # lifecycle untouched. Only a tap on the resize action starts its frame,
    # which would otherwise intercept touches meant for the popup or dragging.
    start = popup.index('    const/4 v7, 0x6', popup.index('.method public final startLongPressAction('))
    end = popup.index('    invoke-static {v7}, Lkotlin/collections/CollectionsKt;->listOfNotNull', start)
    old = popup[start:end]
    if ('->dragItem(' not in old or '->menuItem(' not in old
            or 'FolderLongPress$$ExternalSyntheticLambda7;' not in old or controls in popup):
        raise ValueError('Unexpected Personal folder actions')

    # v0 icon, v1 info, v2 launcher, v4 null, v5 activity and v6 target rect
    # belong to the caller. v9 must stay true when the popup is shown.
    actions = f"""    const/4 v7, 0x4
    new-array v7, v7, [{option}
    const/4 v9, 0x1
    iget v8, v1, {info}->container:I
    const/16 v10, -0x64
    if-ne v8, v10, :check_dock

    sget-object v8, {folder}->INSTANCE:{folder}
    invoke-virtual {{v8, v2, v0}}, {folder}->dragItem({launcher}{icon}){option}
    move-result-object v8
    if-eqz v8, :check_lock

    # Keep the native click listener, drawable and analytics event.
    sget v11, Lcom/android/launcher3/R$string;->action_resize:I
    const-string v12, "Cambiar tamaño"
    invoke-static {{v2, v11, v12}}, {long_press}->actionLabel({context}I{label}){label}
    move-result-object v11
    iget-object v12, v8, {option}->icon:{drawable}
    iget-object v13, v8, {option}->eventId:{event}
    iget-object v14, v8, {option}->clickListener:{click}
    new-instance v10, {option}
    invoke-direct {{v10, v11, v12, v13, v14}}, {row}
    const/4 v8, 0x0
    aput-object v10, v7, v8
    goto :editor

    :check_dock
    const/16 v10, -0x65
    if-ne v8, v10, :no_actions
    invoke-static {{v2, v0}}, {long_press}->editableDock({launcher}{icon})Z
    move-result v8
    if-eqz v8, :check_lock

    new-instance v10, {option}
    move-object v11, v2
    sget v12, Lcom/android/launcher3/R$string;->dock_edit_title:I
    sget v13, Lcom/android/launcher3/R$drawable;->ic_dock:I
    sget-object v14, {ignore}->IGNORE:{ignore}
    new-instance v15, Lapp/lawnchair/gestures/folder/FolderLongPress$$ExternalSyntheticLambda7;
    invoke-direct {{v15, v2}}, Lapp/lawnchair/gestures/folder/FolderLongPress$$ExternalSyntheticLambda7;-><init>({launcher})V
    invoke-direct/range {{v10 .. v15}}, {resource_row}
    const/4 v8, 0x0
    aput-object v10, v7, v8

    :editor
    invoke-static {{v2}}, {controls}->title({context})Ljava/lang/String;
    move-result-object v11
    sget v12, Lcom/android/launcher3/R$drawable;->ic_edit:I
    invoke-virtual {{v2, v12}}, {launcher}->getDrawable(I){drawable}
    move-result-object v12
    sget-object v13, {ignore}->IGNORE:{ignore}
    new-instance v14, {controls}
    invoke-direct {{v14, v2, v0}}, {controls}-><init>({launcher}{icon})V
    new-instance v10, {option}
    invoke-direct {{v10, v11, v12, v13, v14}}, {row}
    aput-object v10, v7, v9

    iget v8, v1, {info}->container:I
    const/16 v10, -0x64
    if-ne v8, v10, :show_folder_actions
    iget v8, v1, {info}->id:I
    if-ltz v8, :show_folder_actions
    new-instance v10, {option}
    move-object v11, v2
    sget v12, Lcom/android/launcher3/R$string;->v5_widgets:I
    sget v13, Lcom/android/launcher3/R$drawable;->ic_dock_widgets:I
    sget-object v14, {ignore}->IGNORE:{ignore}
    new-instance v15, {controls}
    const/4 v8, 0x4
    invoke-direct {{v15, v2, v0, v8}}, {controls}-><init>({launcher}{icon}I)V
    invoke-direct/range {{v10 .. v15}}, {resource_row}
    const/4 v8, 0x2
    aput-object v10, v7, v8

    invoke-static {{v2}}, Lapp/lawnchair/personal/NestedFolders;->label({context})Ljava/lang/String;
    move-result-object v11
    sget v12, Lcom/android/launcher3/R$drawable;->ic_folder:I
    invoke-virtual {{v2, v12}}, {launcher}->getDrawable(I){drawable}
    move-result-object v12
    sget-object v13, {ignore}->IGNORE:{ignore}
    new-instance v14, Lapp/lawnchair/personal/NestedFolders;
    invoke-direct {{v14, v2, v0}}, Lapp/lawnchair/personal/NestedFolders;-><init>({launcher}{icon})V
    new-instance v10, {option}
    invoke-direct {{v10, v11, v12, v13, v14}}, {row}
    const/4 v8, 0x3
    aput-object v10, v7, v8
    goto :show_folder_actions

    :check_lock
    invoke-virtual {{v2}}, {launcher}->isWorkspaceLocked()Z
    move-result v8
    if-nez v8, :no_actions
    invoke-static {{v2}}, {long_press}->homeLocked({context})Z
    move-result v8
    if-eqz v8, :no_actions
    sget v11, Lcom/android/launcher3/R$string;->home_screen_unlock:I
    const-string v12, "Desbloquear escritorio"
    invoke-static {{v2, v11, v12}}, {long_press}->actionLabel({context}I{label}){label}
    move-result-object v11
    sget v12, Lcom/android/launcher3/R$drawable;->ic_lock_open:I
    invoke-virtual {{v2, v12}}, {launcher}->getDrawable(I){drawable}
    move-result-object v12
    sget-object v13, {ignore}->IGNORE:{ignore}
    sget-object v14, {long_press}->INSTANCE:{long_press}
    new-instance v10, {option}
    invoke-direct {{v10, v11, v12, v13, v14}}, {row}
    const/4 v8, 0x0
    aput-object v10, v7, v8
    goto :show_folder_actions

    :no_actions
    return-object v4

    :show_folder_actions
"""
    popup = popup[:start] + actions + popup[end:]
    # The singleton is a stateless listener for the explicit unlock row.
    # Check the preference again to avoid relocking from a stale popup.
    source = '.source "FolderLongPress.kt"'
    popup = once(popup, source, source + f'\n.implements {click}')
    return popup + f"""
.method private static actionLabel({context}I{label}){label}
    .locals 2
    invoke-virtual {{p0}}, {context}->getResources()Landroid/content/res/Resources;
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
    if-eqz v0, :native
    return-object p2
    :native
    invoke-virtual {{p0, p1}}, {context}->getText(I){label}
    move-result-object v0
    return-object v0
.end method

.method private static editableDock({launcher}{icon})Z
    .locals 2
    iget-object v0, p1, {icon}->mInfo:{info}
    iget v0, v0, {info}->container:I
    const/16 v1, -0x65
    if-ne v0, v1, :no
    invoke-virtual {{p1}}, {icon}->isAttachedToWindow()Z
    move-result v0
    if-eqz v0, :no
    invoke-virtual {{p0}}, {launcher}->isWorkspaceLocked()Z
    move-result v0
    if-nez v0, :no
    sget-object v0, {dock}->INSTANCE:{dock}
    invoke-virtual {{v0, p0}}, {dock}->canEdit$lawnchair({launcher})Z
    move-result v0
    return v0
    :no
    const/4 v0, 0x0
    return v0
.end method

.method private static homeLocked({context})Z
    .locals 1
    invoke-static {{p0}}, {prefs}->getInstance({context}){prefs}
    move-result-object v0
    invoke-virtual {{v0}}, {prefs}->getLockHomeScreen(){pref}
    move-result-object v0
    invoke-static {{v0}}, Lapp/lawnchair/preferences2/PreferenceCacheExtensionsKt;->firstCached({pref})Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Ljava/lang/Boolean;
    invoke-virtual {{v0}}, Ljava/lang/Boolean;->booleanValue()Z
    move-result v0
    return v0
.end method

.method public final onLongClick({view})Z
    .locals 1
    invoke-virtual {{p1}}, {view}->getContext(){context}
    move-result-object v0
    invoke-static {{v0}}, {long_press}->homeLocked({context})Z
    move-result v0
    if-eqz v0, :done
    invoke-static {{p1}}, Lcom/android/launcher3/views/OptionsPopupView;->{toggle}({view})Z
    :done
    const/4 v0, 0x1
    return v0
.end method
"""


def footer(popup):
    # A dock folder gets only the pencil. Reserve the widgets tab for the desktop.
    guard = f'    invoke-virtual {{v3, p0, p1}}, {folder}->canEdit({launcher}{icon})Z\n\n    move-result v3'
    popup = once(popup, guard, guard + f"""
    if-nez v3, :footer_ready
    invoke-static {{p0, p1}}, {long_press}->editableDock({launcher}{icon})Z
    move-result v3
    :footer_ready""")
    show = f'    invoke-virtual {{v2, v4}}, {view}->setVisibility(I)V'
    popup = once(popup, show, f"""    iget-object v5, p1, {icon}->mInfo:{info}
    iget v6, v5, {info}->id:I
    if-ltz v6, :hide_widgets
    iget v5, v5, {info}->container:I
    const/16 v6, -0x64
    if-eq v5, v6, :widget_visibility
    :hide_widgets
    const/16 v4, 0x8
    :widget_visibility
""" + show)
    for index, tab in enumerate((0, 4)):
        start = popup.index(f'.method static final bindFooter$lambda${index}(')
        end = popup.index('.end method', start)
        body = popup.index('    .locals', start, end)
        popup = popup[:body] + f"""    .locals 2
    new-instance v0, {controls}
    const/4 v1, 0x{tab:x}
    invoke-direct {{v0, p0, p1, v1}}, {controls}-><init>({launcher}{icon}I)V
    invoke-virtual {{v0, p2}}, {controls}->onLongClick({view})Z
    return-void
""" + popup[end:]
    return popup


def dimensions(resize):
    placement = f"placement({launcher}{icon}II){rect}"
    commit = f"resize({launcher}{icon}{rect})Z"
    if (f".method private final {placement}" not in resize or
            f".method public final {commit}" not in resize or "resizeTo(" in resize):
        raise ValueError("Unexpected Personal folder placement logic")
    # Verify again at commit time. A nearby cell may have become occupied
    # after the editor rendered the possible sizes.
    for name in ('fits', 'resizeTo'):
        accepted = '    const/4 v0, 0x1'
        if name == 'resizeTo':
            accepted = f"""    invoke-virtual {{p0, p1, p2, v0}}, {folder}->{commit}
    move-result v0"""
        resize += f"""
.method public final {name}({launcher}{icon}II)Z
    .locals 1
    if-lez p3, :unavailable
    if-lez p4, :unavailable
    const/4 v0, 0x3
    if-gt p3, v0, :unavailable
    if-gt p4, v0, :unavailable
    invoke-virtual {{p0, p1, p2}}, {folder}->canEdit({launcher}{icon})Z
    move-result v0
    if-eqz v0, :unavailable
    invoke-direct {{p0, p1, p2, p3, p4}}, {folder}->{placement}
    move-result-object v0
    if-eqz v0, :unavailable
{accepted}
    return v0
    :unavailable
    const/4 v0, 0x0
    return v0
.end method
"""
    return resize


def apply(root):
    root = Path(root)
    directory = root / "smali_classes18/app/lawnchair/gestures/folder"
    press = directory / "FolderLongPress.smali"
    size = directory / "FolderResize.smali"
    options = root / "smali_classes15/com/android/launcher3/views/OptionsPopupView.smali"
    # Call the existing home-screen unlock action through its public bridge.
    matches = re.findall(r'\.method public static synthetic (\S+)\(Landroid/view/View;\)Z\s+'
                         r'\.locals 0\s+invoke-static \{p0\}, [^\n]+->toggleHomeScreenLock\(',
                         options.read_text())
    if len(matches) != 1:
        raise ValueError('Unexpected native home lock action')
    popup = footer(shortcuts(press.read_text(), matches[0]))
    resize = dimensions(size.read_text())
    press.write_text(popup)
    size.write_text(resize)


if __name__ == "__main__":
    apply(sys.argv[1])
