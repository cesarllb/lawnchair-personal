"""Place the curated rail in the existing Estilos column. Use Studio's draft callback."""
from pathlib import Path
import sys
from apply import STUDIO, replace

root = Path(sys.argv[1]) / STUDIO
page = root / 'Page.smali'
# The preview has its own immutable Page per visible design. Sharing the
# desktop's six-entry art pool with scrolling thumbnails evicts the desktop.
page.write_text(replace(page.read_text(), '.class final Lapp/lawnchair/studio/Page;',
                        '.class public final Lapp/lawnchair/studio/Page;'))

shelf = root / 'StudioCanvasKt.smali'
src = shelf.read_text()
canvas = 'Lapp/lawnchair/studio/StudioCanvasKt;'
gallery = 'Lapp/lawnchair/personal/StudioGallery;'
design = 'Lapp/lawnchair/studio/Design;'
function = 'Lkotlin/jvm/functions/Function1;'
modifier = 'Landroidx/compose/ui/Modifier;'
composer = 'Landroidx/compose/runtime/Composer;'
signature = f'flowCollection({design}{function}{composer})V'
entry = '    .line 212\n    :cond_b\n'
src = replace(src, entry, entry + f'    invoke-static {{v2, v4, v13}}, {canvas}->{signature}\n')
shelf.write_text(src + f"""
.method private static {signature}
    .locals 6
    invoke-static {{}}, {gallery}->factory(){function}
    move-result-object v0
    sget-object v1, {modifier}->Companion:Landroidx/compose/ui/Modifier$Companion;
    const/4 v2, 0x0
    const/4 v3, 0x1
    const/4 v4, 0x0
    invoke-static {{v1, v2, v3, v4}}, Landroidx/compose/foundation/layout/SizeKt;->fillMaxWidth$default({modifier}FILjava/lang/Object;){modifier}
    move-result-object v1
    invoke-static {{p0, p1}}, {gallery}->bind({design}{function}){function}
    move-result-object v2
    move-object v3, p2
    const/4 v4, 0x0
    const/4 v5, 0x0
    invoke-static/range {{v0 .. v5}}, Landroidx/compose/ui/viewinterop/AndroidView_androidKt;->AndroidView({function}{modifier}{function}{composer}II)V
    return-void
.end method
""")
