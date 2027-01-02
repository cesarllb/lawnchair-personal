"""Use an AndroidView inside Tune's existing restart group and scrolling column."""
from pathlib import Path
import sys
from apply import STUDIO, replace

file = Path(sys.argv[1]) / STUDIO / 'StudioControlsKt.smali'
source = file.read_text()
start = source.index('.method public static final Tune(')
end = source.index('.end method', start)
body = source[start:end]
panel = 'Lapp/lawnchair/personal/StudioAdjust;'
design = 'Lapp/lawnchair/studio/Design;'
f0 = 'Lkotlin/jvm/functions/Function0;'
f1 = 'Lkotlin/jvm/functions/Function1;'
modifier = 'Landroidx/compose/ui/Modifier;'
composer = 'Landroidx/compose/runtime/Composer;'
# Preserve the dirty flags, trace, skip and updateScope callback. v1/v2/v0/v15
# hold design, onStyles, onClear, update. v12 holds the group's Composer.
begin = body.index('    :cond_a\n    new-array v4, v11, [Ljava/lang/Object;')
tail = body.index('    :goto_29\n', begin)
footer = body[tail:body.index('    :pswitch_data_0', tail)]
footer = replace(footer, '    .end local v7    # "clearing$delegate":Landroidx/compose/runtime/MutableState;\n', '')
body = body[:begin] + f"""    :cond_a
    invoke-static {{}}, {panel}->factory(){f1}
    move-result-object v6
    sget-object v7, {modifier}->Companion:Landroidx/compose/ui/Modifier$Companion;
    const/4 v8, 0x0
    const/4 v9, 0x1
    const/4 v10, 0x0
    invoke-static {{v7, v8, v9, v10}}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth$default({modifier}FILjava/lang/Object;){modifier}
    move-result-object v7
    invoke-static {{v1, v2, v0, v15}}, {panel}->bind({design}{f0}{f0}{f1}){f1}
    move-result-object v8
    move-object v9, v12
    const/4 v10, 0x0
    const/4 v11, 0x0
    invoke-static/range {{v6 .. v11}}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView({f1}{modifier}{f1}{composer}II)V
    move-object v3, v0
    move v0, v5
    .end local v5    # "$dirty":I
    .local v0, "$dirty":I
""" + footer
file.write_text(source[:start] + body + source[end:])
