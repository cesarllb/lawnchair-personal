"""Connect Studio's SPLATS enum to the renderer and to the launcher's visibility gates."""
from pathlib import Path
import sys
from selector import apply, once, ART, STUDIO, DESIGN

root = Path(sys.argv[1])
apply(root)
renderer = 'Lapp/lawnchair/personal/SplatRenderer;'
art = root / STUDIO / 'ArtRenderer.smali'
marker = f'    sget-object v3, {ART}->OFF:{ART}'
art.write_text(once(art.read_text(), marker, f'''    sget-object v3, {ART}->SPLATS:{ART}
    if-ne v0, v3, :other_pattern
    invoke-static/range {{p1 .. p5}}, {renderer}->draw(Landroid/graphics/Canvas;Lapp/lawnchair/studio/Scene;{DESIGN}FLapp/lawnchair/studio/Pulse;)V
    return-void

    :other_pattern
''' + marker))

layer = root / STUDIO / 'StudioLayer.smali'
src = layer.read_text()
# v14 is the existing activity/visibility/drag/power-save gate. v1 and v13
# are scratch registers until the elapsed time and motion mode are read.
gate = '    .local v14, "animate":Z'
src = once(src, gate, gate + f'''
    iget-object v1, v0, Lapp/lawnchair/studio/StudioLayer;->launcher:Lapp/lawnchair/LawnchairLauncher;
    iget-object v13, v0, Lapp/lawnchair/studio/StudioLayer;->design:{DESIGN}
    invoke-static {{v1, v13, v14}}, {renderer}->sensors(Landroid/content/Context;{DESIGN}Z)V''')
for method in ['.method private final stop()V', '.method public final refresh$lawnchair()V']:
    start = src.index(method)
    pos = src.index('\n', src.index('    .locals ', start))
    src = src[:pos] + f'\n    invoke-static {{}}, {renderer}->stop()V' + src[pos:]
# If power saving takes effect between frames the tick exits without a draw.
start = src.index('.method static final tick$lambda$0(')
end = src.index('.end method', start)
src = src[:start] + once(src[start:end], '    if-eqz v0, :cond_0', f'''    if-nez v0, :tick_visible
    invoke-static {{}}, {renderer}->stop()V
    return-void
    :tick_visible''') + src[end:]
# Reuse the Studio's fast path during tilt and return to idle once settled.
src = once(src, '    if-gez v6, :studio_idle', f'''    if-ltz v6, :studio_fast
    invoke-static {{}}, {renderer}->isPanning()Z
    move-result v6
    if-eqz v6, :studio_idle
    :studio_fast''')
layer.write_text(src)
