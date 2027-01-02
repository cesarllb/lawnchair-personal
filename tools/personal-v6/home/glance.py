"""Let the Smartspace pin share the first row and the wallpaper beneath it."""
from pathlib import Path
import sys

import glance_migration

GRID = 'Lcom/android/launcher3/CellLayout;'
VIEW = 'Landroid/view/View;'
LAYOUT = 'Lapp/lawnchair/personal/GlanceLayout;'
WORKSPACE = 'Lcom/android/launcher3/Workspace;'
PIN = WORKSPACE + '->mFirstPagePinnedItem:' + VIEW


def once(s, old, new):
    if s.count(old) != 1:
        raise ValueError('Unexpected At a Glance hook: ' + old)
    return s.replace(old, new)


def workspace(s):
    anchor = '    .line 699\n    .local v0, "cellHSpan":I'
    s = once(s, anchor, f'''    iget-object v3, p0, {PIN}
    invoke-static {{v3, v2}}, {LAYOUT}->bind({VIEW}{GRID})I
    move-result v0
{anchor}''')
    return s + f"""
.method public fitGlanceForItem({GRID}II)V
    .locals 1
    iget-object v0, p0, {PIN}
    invoke-static {{v0, p1, p2, p3}}, {LAYOUT}->beforeBind({VIEW}{GRID}II){VIEW}
    move-result-object v0
    iput-object v0, p0, {PIN}
    return-void
.end method
"""


def launcher(s):
    anchor = f'    invoke-virtual {{v7, v8, v9}}, {GRID}->isOccupied(II)Z'
    return once(s, anchor, f'''    invoke-virtual {{v0, v7, v8, v9}}, {WORKSPACE}->fitGlanceForItem({GRID}II)V
{anchor}''')


def loader(s):
    # Do not mark synthetic views as database items. The loader discards
    # conflicting records permanently. Keep every real vs real check intact.
    start = s.index('    .line 667\n    .local v16, "screen":')
    end = s.index('    .line 675', start)
    removed = s[start:end]
    if '->numSearchContainerColumns:I' not in removed or removed.count('->markCells(') != 1:
        raise ValueError('Unexpected Smartspace occupancy in LoaderCursor')
    return s[:start] + '    .local v16, "screen":Lcom/android/launcher3/util/GridOccupancy;\n' + s[end:]


def preview(s):
    anchor = f'    invoke-virtual {{v3}}, {GRID}->getCountX()I\n\n    move-result v0'
    return once(s, anchor, f'''    invoke-static {{v4, v3}}, {LAYOUT}->previewSpan({VIEW}{GRID})I
    move-result v0
    if-eqz v0, :cond_0''')


def settings(s):
    # This branch is exclusive to the pinned widget. The separate, movable
    # AppWidget uses Android's resize handles and has no first-page width.
    start = s.index('.method private static final SmartspacePreferences$lambda$0$1(')
    end = s.index('.end method', start)
    body = s[start:end]
    body = once(body, '    :goto_1\n    nop', '''    :goto_1
    sget-object v0, Lapp/lawnchair/personal/GlanceOptions;->FACTORY:Lkotlin/jvm/functions/Function1;
    const/4 v1, 0x0
    const/4 v2, 0x0
    move-object v3, v5
    const/4 v4, 0x6
    const/4 v5, 0x6
    invoke-static/range {v0 .. v5}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView(Lkotlin/jvm/functions/Function1;Landroidx/compose/ui/Modifier;Lkotlin/jvm/functions/Function1;Landroidx/compose/runtime/Composer;II)V
    move-object/from16 v5, p4''')
    return s[:start] + body + s[end:]


def sample(s):
    anchor = '    invoke-virtual {v1, v0}, Lapp/lawnchair/smartspace/SmartspaceViewContainer;->setLayoutParams(Landroid/view/ViewGroup$LayoutParams;)V'
    return once(s, anchor, anchor + f'\n    invoke-static {{v1}}, {LAYOUT}->preview({VIEW})V')


def studio(s):
    # Capture happens on layout changes only. A transparent pin must not
    # become *either* a pattern obstacle or a clip-out region in Page.
    anchor = '    invoke-virtual/range {p5 .. p5}, Landroid/view/View;->getVisibility()I'
    return once(s, anchor, '''    invoke-virtual/range {p5 .. p5}, Landroid/view/View;->getId()I
    move-result v0
    sget v1, Lcom/android/launcher3/R$id;->search_container_workspace:I
    if-eq v0, v1, :glance
    invoke-virtual/range {p5 .. p5}, Landroid/view/View;->getTag()Ljava/lang/Object;
    move-result-object v0
    instance-of v1, v0, Lcom/android/launcher3/model/data/LauncherAppWidgetInfo;
    if-eqz v1, :capture_view
    check-cast v0, Lcom/android/launcher3/model/data/LauncherAppWidgetInfo;
    iget-object v0, v0, Lcom/android/launcher3/model/data/LauncherAppWidgetInfo;->providerName:Landroid/content/ComponentName;
    sget-object v1, Lapp/lawnchair/smartspace/SmartspaceAppWidgetProvider;->componentName:Landroid/content/ComponentName;
    invoke-virtual {v1, v0}, Landroid/content/ComponentName;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :capture_view
    :glance
    invoke-static/range {p5 .. p5}, Lapp/lawnchair/personal/GlanceLayout;->transparent(Landroid/view/View;)Z
    move-result v0
    if-eqz v0, :capture_view
    return-void
    :capture_view
''' + anchor)


def apply(root):
    prefs = 'smali_classes14/app/lawnchair/ui/preferences/destinations/'
    launcher3 = 'smali_classes7/com/android/launcher3/'
    for path, change in [
        (launcher3 + 'Workspace', workspace),
        (launcher3 + 'Launcher', launcher),
        ('smali_classes16/com/android/launcher3/model/LoaderCursor', loader),
        ('smali_classes6/com/android/launcher3/preview/LauncherPreviewRenderer', preview),
        (prefs + 'SmartspacePreferencesKt', settings),
        (prefs + 'ComposableSingletons$SmartspacePreferencesKt', sample),
        ('smali_classes11/app/lawnchair/studio/StudioRuntime', studio),
    ]:
        file = root / (path + '.smali')
        file.write_text(change(file.read_text()))
    glance_migration.apply(root)


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
