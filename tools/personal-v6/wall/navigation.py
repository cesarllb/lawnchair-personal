"""Keep Studio's Compose preview and own the editor state for a single activity."""
from pathlib import Path
import sys

from apply import STUDIO, replace

root = Path(sys.argv[1]) / STUDIO
activity = root / 'StudioActivity.smali'
canvas = root / 'StudioCanvasKt.smali'
composer = 'Landroidx/compose/runtime/Composer;'
state = 'Landroidx/compose/runtime/MutableState;'
tab = 'Landroidx/compose/runtime/MutableIntState;'
modifier = 'Landroidx/compose/ui/Modifier;'
owner = 'Lapp/lawnchair/studio/StudioActivity;'
design = 'Lapp/lawnchair/studio/Design;'
f0 = 'Lkotlin/jvm/functions/Function0;'
f1 = 'Lkotlin/jvm/functions/Function1;'
history = 'Lapp/lawnchair/personal/StudioHistory;'
tabs = 'Lapp/lawnchair/personal/StudioTabs;'
toolbar = 'Lapp/lawnchair/personal/StudioToolbar;'


def clean(body):
    # Old local-variable ranges often pointed into the removed UI branches.
    return ''.join(line for line in body.splitlines(True) if not line.lstrip().startswith(
        ('.local ', '.end local ', '.restart local ')))


def bridge(cls, params, registers):
    return f"""
    invoke-static {{}}, {cls}->factory(){f1}
    move-result-object v0
    sget-object v1, {modifier}->Companion:Landroidx/compose/ui/Modifier$Companion;
    const/4 v2, 0x0
    const/4 v3, 0x1
    const/4 v4, 0x0
    invoke-static {{v1, v2, v3, v4}}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth$default({modifier}FILjava/lang/Object;){modifier}
    move-result-object v1
    invoke-static/range {{{registers}}}, {cls}->bind({params}){f1}
    move-result-object v2
    move-object/from16 v3, p0
    const/4 v4, 0x0
    const/4 v5, 0x0
    invoke-static/range {{v0 .. v5}}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView({f1}{modifier}{f1}{composer}II)V
    return-void
.end method
"""


s = activity.read_text()
source = '.source "StudioActivity.kt"'
s = replace(s, source, source + '\n.implements Lapp/lawnchair/personal/StudioHistory$Owner;')
s = replace(s, '# instance fields', f'# instance fields\n.field private final studioHistory:{history}')
base = '    invoke-direct {p0}, Landroidx/activity/ComponentActivity;-><init>()V'
s = replace(s, base, base + f"""
    new-instance v0, {history}
    invoke-direct {{v0}}, {history}-><init>()V
    iput-object v0, p0, {owner}->studioHistory:{history}
""")
# Attach to the original rememberSaveable. No second set of preferences.
anchor = '    .local v4, "design$delegate":' + state + '\n    new-array v2, v9, [Ljava/lang/Object;'
s = replace(s, anchor, f"""    move-object/from16 v2, p0
    iget-object v2, v2, {owner}->studioHistory:{history}
    invoke-virtual {{v2, v4}}, {history}->attach({state})V
""" + anchor)
s += f"""
.method public final studioHistory(){history}
    .locals 1
    iget-object v0, p0, {owner}->studioHistory:{history}
    return-object v0
.end method

.method private static studioTabs({composer}{tab}I)V
    .locals 6
""" + bridge(tabs, tab + 'I', 'p1 .. p2')

# The previous Row scroll modifier would offer unbounded width to AndroidView.
start = s.index('.method private static final Workshop$lambda$34$5(')
end = s.index('.end method', start)
body = s[start:end]
a = body.index('    .line 166\n')
b = body.index('    const/4 v6, 0x4\n', a)
assert 'horizontalScroll$default' in body[a:b] and 'move-result-object v54' in body[:a]
body = body[:a] + '    move-object/from16 v5, v54\n' + body[b:]
a = body.index('    sget v5, Lcom/android/launcher3/R$string;->studio_styles:I')
b = body.index('    invoke-interface {v10}, Landroidx/compose/runtime/Composer;->endReplaceGroup()V', body.index('    :cond_c\n', a))
assert '->studio_library:I' in body[a:b] and '->studio_tune:I' in body[a:b]
# The old tab loop also loaded a string used by remember() in all three
# branches below it. Leaving the tab index in v5 makes ART reject Workshop.
remember_marker, = (line for line in body[a:b].splitlines()
                    if line.startswith('    const-string v5, "CC(remember):'))
body = body[:a] + f"""    invoke-interface {{v0}}, {tab}->getIntValue()I
    move-result v5
    invoke-static {{v10, v0, v5}}, {owner}->studioTabs({composer}{tab}I)V
{remember_marker}
""" + body[b:]
s = s[:start] + clean(body) + s[end:]
# A restored design is ready to tune. The separate Apply button remains the commit.
start = s.index('.method private static final Workshop$lambda$34$5$0$1$5$0(')
end = s.index('.end method', start)
s = s[:start] + replace(s[start:end], '    const/4 v0, 0x0', '    const/4 v0, 0x1') + s[end:]
activity.write_text(s)

# The left side still uses StudioScreen. Keep the original weighted, scrollable
# right column, its restart group and all page, fullscreen and shuffle callbacks.
s = canvas.read_text()
start = s.index('.method public static final StudioHero(')
end = s.index('.end method', start)
body = s[start:end]
a = body.index('    move-result-object v75\n', body.index('->studioLabel('))
b = body.index('    .line 96\n    invoke-static/range {v20 .. v20}', a)
assert '->StudioNote(' in body[a:b] and '->StudioScreen(' in body[:a]
params = f'Ljava/lang/String;{design}ZII{f0}{f0}{f1}{f0}'
# v11 holds the current composer. The original epilogue used several aliases
# for the same composer, some of which were created in the removed controls.
epilogue = body[b:body.index('    .line 403\n', b)]
for reg in [20, 65, 75, 52, 4, 25, 71, 67, 23, 37]:
    epilogue = epilogue.replace(f'v{reg} .. v{reg}', 'v11 .. v11')
epilogue = epilogue.replace('{v4}', '{v11}')
assert epilogue.count('->endNode()V') == 2
body = body[:a] + f"""    move-result-object v76
    move-object/from16 v75, v11
    move-object/from16 v77, p2
    move/from16 v78, p4
    move/from16 v79, p6
    move/from16 v80, p7
    move-object/from16 v81, p9
    move-object/from16 v82, p10
    move-object/from16 v83, p11
    move-object/from16 v84, p12
    invoke-static/range {{v75 .. v84}}, Lapp/lawnchair/studio/StudioCanvasKt;->studioToolbar({composer}{params})V
""" + epilogue + body[body.index('    .line 403\n', b):]
canvas.write_text(s[:start] + clean(body) + s[end:] + f"""
.method private static studioToolbar({composer}{params})V
    .locals 6
""" + bridge(toolbar, params, 'p1 .. p9'))
