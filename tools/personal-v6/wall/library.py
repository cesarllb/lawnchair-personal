"""Use one native Library in the existing scrollable Studio tab."""
from pathlib import Path
import sys

from apply import STUDIO

VIEW = "Lapp/lawnchair/personal/StudioLibrary;"
FUNCTION = "Lkotlin/jvm/functions/Function1;"
MODIFIER = "Landroidx/compose/ui/Modifier;"
COMPOSER = "Landroidx/compose/runtime/Composer;"
INPUTS = ("Lapp/lawnchair/studio/Scene;Lapp/lawnchair/studio/Design;Landroid/graphics/Bitmap;"
          "ZZLkotlin/jvm/functions/Function0;" + FUNCTION)


def patch(src):
    method = f".method public static final StudioLibrary({INPUTS}{COMPOSER}I)V"
    if src.count(method) != 1:
        raise ValueError("Unexpected StudioLibrary signature")
    start = src.index(method)
    end = src.index(".end method", start)
    begin = src.index("    :cond_11\n    invoke-static {}, Landroidx/compose/ui/platform/", start, end)
    resume = src.index("    invoke-interface/range {v22 .. v22}, Landroidx/compose/runtime/Composer;->endRestartGroup()", begin, end)
    # Retain the original restart group, skip predicate, tracing and updateScope.
    # v3 is the active Composer. Keep v10 and v11 intact for the recompose lambda.
    return src[:begin] + f"""    :cond_11
    .end local v4    # "$dirty":I
    invoke-static {{}}, {VIEW}->factory(){FUNCTION}
    move-result-object v0
    sget-object v1, {MODIFIER}->Companion:Landroidx/compose/ui/Modifier$Companion;
    const/4 v2, 0x0
    const/4 v4, 0x1
    const/4 v5, 0x0
    invoke-static {{v1, v2, v4, v5}}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth$default({MODIFIER}FILjava/lang/Object;){MODIFIER}
    move-result-object v1
    invoke-static/range {{p0 .. p6}}, {VIEW}->bind({INPUTS}){FUNCTION}
    move-result-object v2
    const/4 v4, 0x0
    const/4 v5, 0x0
    invoke-static/range {{v0 .. v5}}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView({FUNCTION}{MODIFIER}{FUNCTION}{COMPOSER}II)V
    invoke-static {{}}, Landroidx/compose/runtime/ComposerKt;->isTraceInProgress()Z
    move-result v0
    if-eqz v0, :library_done
    invoke-static {{}}, Landroidx/compose/runtime/ComposerKt;->traceEventEnd()V
    goto :library_done
    :cond_29
    invoke-interface {{v3}}, {COMPOSER}->skipToGroupEnd()V
    :library_done
    move-object/16 v22, v3
""" + src[resume:]


if __name__ == "__main__":
    file = Path(sys.argv[1]) / STUDIO / "StudioControlsKt.smali"
    file.write_text(patch(file.read_text()))
