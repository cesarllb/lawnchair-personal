"""Adapt the original widget host and folder measurements without replacing the picker."""
from pathlib import Path
import sys

ROOT = Path(sys.argv[1])
PANEL = 'Lapp/lawnchair/peek/PeekWidgets$WidgetPanel;'
PEEK = 'Lapp/lawnchair/peek/PeekWidgets;'
FOLDER = 'Lcom/android/launcher3/folder/Folder;'
HELPER = 'Lapp/lawnchair/personal/FolderShelf;'
DOCK = 'Lapp/lawnchair/hotseat/DockWidgets;'
PICKER = 'Lapp/lawnchair/hotseat/DockWidgetPickerActivity'
LIST = 'Ljava/util/List;'
CTX = 'Landroid/content/Context;'
PREFS = 'Landroid/content/SharedPreferences;'
VIEW = 'Landroid/view/View;'
STR = 'Ljava/lang/String;'


def patch(dex, name, edits):
    file = ROOT / f'smali_classes{dex}' / (name[1:-1] + '.smali')
    source = file.read_text()
    for marker, body in edits:
        if source.count(marker) != 1:
            raise ValueError(f'Expected one match in {file} for {marker!r}')
        source = source.replace(marker, body)
    file.write_text(source)


# The picker and delete flow already persist IDs here. Save the slot identity
# after that edit, never while a binding prompt or provider setup is pending.
commit = '    invoke-interface {v5}, Landroid/content/SharedPreferences$Editor;->apply()V'
patch(13, DOCK, [(commit, commit + f'''
    invoke-static {{p1, v0, p3, p4}}, {HELPER}->changed({CTX}{PREFS}{STR}I)V''')])

# Reuse the enlarged dialog for every bound folder slot. Icon swipes retain
# their original singleton key. The pencil uses the selected provider after
# the existing lock check, while the footer still offers the general picker.
single = f'    invoke-static {{p2}}, Lkotlin/collections/CollectionsKt;->listOf(Ljava/lang/Object;){LIST}'
edit = f'''    invoke-direct {{v0, p0, v1}}, {PEEK}->editFolder(Lcom/android/launcher3/Launcher;I)V

    .line 144'''
patch(14, PEEK, [
    (single, f'''    sget-object v5, {DOCK}->INSTANCE:{DOCK}
    invoke-virtual {{v5, p1}}, {DOCK}->prefs({CTX}){PREFS}
    move-result-object v5
    invoke-static {{v5, p2}}, {HELPER}->dialogKeys({PREFS}{STR}){LIST}'''),
    (edit, f'''    invoke-static {{p0, v1}}, {HELPER}->current({CTX}I){STR}
    move-result-object v2
    if-eqz v2, :all_slots
    sget-object v0, {PICKER};->Companion:{PICKER}$Companion;
    const/4 v1, 0x0
    invoke-virtual {{v0, p0, v2, v1}}, {PICKER}$Companion;->open$lawnchair({CTX}{STR}{STR})V
    goto :cond_0
    :all_slots
''' + edit),
])

# If the current provider vanished, keep Peek's add/replace callback and
# permissions, but draw the fallback list on the same surface as the editor.
builder = 'Landroid/app/AlertDialog$Builder;'
action = 'Landroid/content/DialogInterface$OnClickListener;'
labels = '[Ljava/lang/CharSequence;'
patch(14, PEEK, [
    (f'''    new-instance v5, {builder}

    move-object v7, v0

    check-cast v7, {CTX}

    invoke-direct {{v5, v7}}, {builder}-><init>({CTX})V

    .line 109
    sget v7, Lcom/android/launcher3/R$string;->peek_in_folder:I

    invoke-virtual {{v5, v7}}, {builder}->setTitle(I){builder}

    move-result-object v5''', '    sget v5, Lcom/android/launcher3/R$string;->peek_in_folder:I'),
    (f'''    invoke-virtual {{v5, v7, v8}}, {builder}->setItems({labels}{action}){builder}

    move-result-object v5

    .line 114
    const/high16 v7, 0x1040000

    const/4 v8, 0x0

    invoke-virtual {{v5, v7, v8}}, {builder}->setNegativeButton(I{action}){builder}

    move-result-object v5

    .line 115
    invoke-virtual {{v5}}, {builder}->show()Landroid/app/AlertDialog;''',
     f'    invoke-static {{v0, v5, v7, v8}}, Lapp/lawnchair/personal/PersonalPopup;->widgets({CTX}I{labels}{action})V'),
])

# Only the inline panel uses the 48dp header and 96..220dp content bounds.
# The original measured free space still caps the total panel height.
source = '.source "PeekWidgets.kt"'
init = '    :goto_c\n    nop\n\n    .line 168'
key = '    .line 264\n    .local v0, "key":Ljava/lang/String;'
enlarge = f'    invoke-static {{v0, v1, v2, v3}}, {PEEK}->access$showDialog('
attach = '    invoke-virtual {v5, v6, v7}, Landroid/widget/FrameLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V'
methods = '# virtual methods'
patch(14, PANEL, [
    (source, source + '\n.implements Lapp/lawnchair/personal/FolderShelf$Panel;'),
    ('.field private current:I', '.field private current:I\n.field private shelfDialog:Z'),
    (enlarge, '''    const/4 p1, 0x1
    iput-boolean p1, p0, Lapp/lawnchair/peek/PeekWidgets$WidgetPanel;->shelfDialog:Z
''' + enlarge),
    ('    const/16 v3, 0x74', '    const/16 v3, 0x86'),
    ('    const/16 v2, 0x28', '    const/16 v2, 0x30'),
    ('    const/16 v5, 0x56', '    const/16 v5, 0x60'),
    ('    const/16 v6, 0xa4', '    const/16 v6, 0xdc'),
    (init, init + f'''
    move-object/from16 v0, p2
    move/from16 v2, p3
    move/from16 v3, p4
    invoke-static {{v1, v0, v2, v3}}, {HELPER}->bind(Landroid/widget/LinearLayout;{LIST}IZ)I
    move-result v0
    iput v0, v1, {PANEL}->current:I'''),
    (key, key + f'''
    iget-object v1, p0, {PANEL}->launcher:Lcom/android/launcher3/Launcher;
    invoke-static {{v1, v0}}, {HELPER}->displayed({CTX}{STR})V'''),
    (attach, f'    invoke-static {{v5, v6, v7, v0}}, {HELPER}->mount(Landroid/widget/FrameLayout;{VIEW}Landroid/view/ViewGroup$LayoutParams;{STR})V'),
    (methods, methods + f'''
.method public onWindowFocusChanged(Z)V
    .locals 2
    invoke-super {{p0, p1}}, Landroid/widget/LinearLayout;->onWindowFocusChanged(Z)V
    if-eqz p1, :done
    iget-boolean v0, p0, {PANEL}->shelfDialog:Z
    if-eqz v0, :done
    const/4 v0, 0x0
    iput-boolean v0, p0, {PANEL}->shelfDialog:Z
    iget-object v0, p0, {PANEL}->keys:{LIST}
    iget-object v1, p0, {PANEL}->host:Landroid/appwidget/AppWidgetHost;
    invoke-static {{p0, v0, v1}}, {HELPER}->resume(Landroid/widget/LinearLayout;{LIST}Landroid/appwidget/AppWidgetHost;)I
    move-result v0
    iput v0, p0, {PANEL}->current:I
    invoke-direct {{p0}}, {PANEL}->render()V
    :done
    return-void
.end method

.method public final stepShelf(I)V
    .locals 2
    iget-object v0, p0, {PANEL}->keys:{LIST}
    invoke-interface {{v0}}, {LIST}->size()I
    move-result v0
    if-lez v0, :done
    iget v1, p0, {PANEL}->current:I
    add-int/2addr v1, v0
    add-int/2addr v1, p1
    rem-int/2addr v1, v0
    iput v1, p0, {PANEL}->current:I
    invoke-direct {{p0}}, {PANEL}->render()V
    :done
    return-void
.end method
'''),
])

# A tap outside opening/closing animations updates both measured height and
# parent coordinates in one layout pass. Never reduce the app grid to expand.
insert = f'    invoke-virtual {{p0, v2, v3}}, {FOLDER}->addView({VIEW}I)V'
width = '    if-nez v2, :cond_1\n\n    iget-object v2, p0, ' + FOLDER + '->mContent:Lcom/android/launcher3/folder/FolderPagedView;'
patch(17, FOLDER, [
    ('# interfaces', '# interfaces\n.implements Lapp/lawnchair/personal/FolderShelf$Container;'),
    (width, '''    if-eqz v2, :ordinary_width
    const/16 v2, 0x148
    goto :goto_0
    :ordinary_width
''' + width.split('\n\n')[1]),
    (insert, insert + f'''
    iget-object v3, p0, {FOLDER}->mFooter:Landroid/widget/LinearLayout;
    sget v1, Lcom/android/launcher3/R$id;->folder_quick_widgets:I
    invoke-virtual {{v3, v1}}, Landroid/widget/LinearLayout;->findViewById(I){VIEW}
    move-result-object v3
    invoke-static {{v2, v3}}, {HELPER}->fallback({VIEW}{VIEW})V'''),
    (methods, methods + f'''
.method public final resizeShelf({VIEW}I)Z
    .locals 3
    iget-object v0, p0, {FOLDER}->mWidgetShelf:{VIEW}
    if-ne v0, p1, :skip
    iget v0, p0, {FOLDER}->mState:I
    const/4 v1, 0x2
    if-ne v0, v1, :skip
    iget v1, p0, {FOLDER}->mShelfHeight:I
    if-le p2, v1, :resize
    invoke-virtual {{p0}}, {FOLDER}->getMaxContentAreaHeight()I
    move-result v0
    add-int/2addr v0, v1
    iget-object v2, p0, {FOLDER}->mContent:Lcom/android/launcher3/folder/FolderPagedView;
    invoke-virtual {{v2}}, Lcom/android/launcher3/folder/FolderPagedView;->getDesiredHeight()I
    move-result v2
    sub-int/2addr v0, v2
    if-lt v0, p2, :skip
    :resize
    iput p2, p0, {FOLDER}->mShelfHeight:I
    invoke-direct {{p0}}, {FOLDER}->centerAboutIcon()V
    invoke-virtual {{p0}}, {FOLDER}->requestLayout()V
    const/4 v0, 0x1
    return v0
    :skip
    const/4 v0, 0x0
    return v0
.end method
'''),
])
