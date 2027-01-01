"""Personal 7.3 Studio. Retain LC1 and enum compatibility with existing libraries."""
from pathlib import Path
import sys

from apply import STUDIO, replace

ART = 'Lapp/lawnchair/studio/Art;'
PAGE = 'Lapp/lawnchair/studio/Page;'
DESIGN = 'Lapp/lawnchair/studio/Design;'
FLOW = 'Lapp/lawnchair/personal/FlowArt;'
DUST = 'Lapp/lawnchair/personal/StudioDust;'


def between(src, start, end, value):
    if src.count(start) != 1:
        raise ValueError(f'Expected one Studio v6 block at {start!r}')
    index = src.index(start)
    return src[:index] + value + src[src.index(end, index):]


def design(src):
    # Both StudioStore and the LC1 decoder create Design. No writes to stored
    # presets, and users retain seed, hue, base, density, motion and opacity.
    assign = f'    iput-object p1, p0, {DESIGN}->art:{ART}'
    return replace(src, assign, f'''    sget-object v0, {ART}->GLASS:{ART}
    if-ne p1, v0, :current_style
    sget-object p1, {ART}->FLOW:{ART}
    :current_style
''' + assign)


def shelf(src):
    # Filter before computing columns, measuring names or starting thumbnail jobs.
    src = replace(src, '    if-ne v15, v3, :cond_c', f'''    if-eq v15, v3, :cond_d
    sget-object v3, {ART}->GLASS:{ART}
    if-ne v15, v3, :cond_c''')
    return replace(src, 'const v2, 0x3f733333    # 0.95f', 'const/high16 v2, 0x3f400000    # 0.75f')


def tile(src):
    # Match the upright 3:4 tile. Transform from scene to output pixel bounds
    # with a centered crop for both landscape and portrait sources.
    src = replace(src, '    const/16 v0, 0xf8', '    const/16 v0, 0xc0\n    const/16 v6, 0x100')
    src = replace(src, 'invoke-static {v0, v0, v1}, Landroid/graphics/Bitmap;->createBitmap',
                  'invoke-static {v0, v6, v1}, Landroid/graphics/Bitmap;->createBitmap')
    src = between(src, '    invoke-static {v3, v5}, Ljava/lang/Math;->min(II)I',
                  '    int-to-float v3, v0', '''    int-to-float v3, v3
    int-to-float v5, v5
    int-to-float v6, v6
    div-float/2addr v2, v3
    div-float v5, v6, v5
    invoke-static {v2, v5}, Ljava/lang/Math;->max(FF)F
    move-result v2
''')
    return replace(src, '    int-to-float v6, v0', '')


def store(src):
    for register in ('v5', 'v12'):  # clearDecor, setDecor
        apply = '    invoke-interface {' + register + '}, Landroid/content/SharedPreferences$Editor;->apply()V'
        src = replace(src, apply, apply + '\n    invoke-static {}, Lapp/lawnchair/personal/PreviewOrnaments;->invalidate()V')
    return src


def preview(src):
    # Scene is immutable. Resolve the decorated subset on change, never per frame.
    src = between(src, '    .line 40\n    invoke-virtual {p3}, Lapp/lawnchair/studio/Scene;->getTargets()',
                  '    .line 44\n    :cond_4',
                  '    invoke-static/range {p1 .. p5}, Lapp/lawnchair/personal/PreviewOrnaments;->draw('
                  'Landroid/graphics/Canvas;Landroid/content/Context;Lapp/lawnchair/studio/Scene;'
                  'Lapp/lawnchair/studio/Design;F)V\n')
    return replace(src, '.restart local v4    # "item":Lapp/lawnchair/studio/Target;',
                   '.local v4, "item":Lapp/lawnchair/studio/Target;')


def art(src):
    src = replace(src, '.field private final accent:I', f'''.field private final accent:I
.field private ribbons:{FLOW}
.field private dust:{DUST}''')
    # Analogous palette with one warm accent. Keep the chosen hue and allow
    # empty space between flowers, paper shapes, stars and hand-drawn motifs.
    for old, new in [
        ('v6, 0x42680000    # 58.0f', 'v6, 0x42000000    # 32.0f'),
        ('v6, 0x432d0000    # 173.0f', 'v6, 0x43100000    # 144.0f'),
        ('v6, 0x3f051eb8    # 0.52f', 'v6, 0x3ea3d70a    # 0.32f'),
        ('v12, 0x42580000    # 54.0f', 'v12, 0x42100000    # 36.0f'),
        ('.line 167\n    const/high16 v4, 0x41b80000    # 23.0f',
         '.line 167\n    const/high16 v4, 0x41800000    # 16.0f'),
        ('const/16 v1, 0x16b', 'const/16 v1, 0xb4'),
        ('const/16 v1, 0x53', 'const/16 v1, 0x27'),
    ]:
        src = replace(src, old, new)
    # Do not allocate a Spot or run three trig functions per star per frame.
    src = between(src, '    .line 197\n    .local v1, "count":I', '    :goto_c\n    iget-object v1, v0, ' + PAGE + '->items:', f'''    :goto_a
    int-to-float v1, v1
    iget v2, v0, {PAGE}->coverage:F
    mul-float/2addr v1, v2
    const/high16 v2, 0x41400000
    add-float/2addr v1, v2
    iget v2, v0, {PAGE}->scale:F
    mul-float/2addr v1, v2
    float-to-int v4, v1
    new-instance v1, {DUST}
    iget v2, v0, {PAGE}->w:F
    iget v3, v0, {PAGE}->h:F
    iget v5, v0, {PAGE}->phase:F
    iget v6, v0, {PAGE}->size:F
    iget v7, v0, {PAGE}->opacity:F
    iget v8, v0, {PAGE}->amplitude:F
    iget v9, v0, {PAGE}->gold:I
    invoke-direct/range {{v1 .. v9}}, {DUST}-><init>(FFIFFFFI)V
    iput-object v1, v0, {PAGE}->dust:{DUST}

''')
    src = between(src, '.method private final stardust(', '.end method', f'''.method private final stardust(Landroid/graphics/Canvas;)V
    .locals 2
    iget-object v0, p0, {PAGE}->dust:{DUST}
    iget v1, p0, {PAGE}->t:F
    invoke-virtual {{v0, p1, v1}}, {DUST}->draw(Landroid/graphics/Canvas;F)V
    return-void
''')
    # Only Constellation and Material Shapes read the nearest-neighbor graph.
    entry = '    :goto_c\n    iget-object v1, v0, ' + PAGE + '->items:Ljava/util/List;'
    src = replace(src, entry, f'''    :goto_c
    iget-object v1, v0, {PAGE}->design:{DESIGN}
    invoke-virtual {{v1}}, {DESIGN}->getArt(){ART}
    move-result-object v1
    sget-object v2, {ART}->MATERIAL:{ART}
    if-eq v1, v2, :studio_links
    sget-object v2, {ART}->CONSTELLATION:{ART}
    if-ne v1, v2, :cond_16
    :studio_links
    iget-object v1, v0, {PAGE}->items:Ljava/util/List;''')
    src = replace(src, f'    invoke-direct {{v0}}, {PAGE}->prepareContours()V', f'''    new-instance v1, {FLOW}
    iget v2, v0, {PAGE}->w:F
    iget v3, v0, {PAGE}->h:F
    iget v4, v0, {PAGE}->palette:F
    iget v5, v0, {PAGE}->phase:F
    iget-object v6, v0, {PAGE}->design:{DESIGN}
    iget-object v7, v0, {PAGE}->items:Ljava/util/List;
    invoke-direct/range {{v1 .. v7}}, {FLOW}-><init>(FFFF{DESIGN}Ljava/util/List;)V
    iput-object v1, v0, {PAGE}->ribbons:{FLOW}''')

    # Draw the soft ribbons below objects. Hard cutouts could expose a second
    # outline under transparent icons and non-rectangular folder shapes.
    visible = '    .line 286\n    :cond_5'
    src = replace(src, visible, visible + f'''
    iget-object v2, v0, {PAGE}->ribbons:{FLOW}
    if-eqz v2, :studio_motifs
    move-object v3, v1
    iget v4, v0, {PAGE}->t:F
    iget v5, v0, {PAGE}->progress:F
    iget v6, v0, {PAGE}->touchX:F
    iget v7, v0, {PAGE}->touchY:F
    invoke-virtual/range {{v2 .. v7}}, {FLOW}->draw(Landroid/graphics/Canvas;FFFF)V
    return-void
    :studio_motifs''')
    # The ornament editor already owns frames. Remove the unconditional
    # widget/folder frame and halo pass without modifying individual decor.
    src = between(src, '    .line 287\n    :cond_6', '    .line 303\n    :cond_9',
                  '''    :cond_6
    const v14, -0x4040a
    const v3, 0x3f68f5c3
''')
    for name in ('flow', 'glass'):
        call = f'    invoke-direct/range {{p0 .. p1}}, {PAGE}->{name}(Landroid/graphics/Canvas;)V'
        src = replace(src, call + '\n\n    goto :goto_5', '    return-void')
    for name in ('flow', 'prepareContours', 'glass', 'droplet', 'bridge'):
        start = src.index('.method private final ' + name + '(')
        src = src[:start] + src[src.index('.end method', start) + len('.end method'):]
    return src


if __name__ == '__main__':
    folder = Path(sys.argv[1]) / STUDIO
    for name, edit in [('Design', design), ('StudioCanvasKt', shelf),
                       ('StudioPreview', preview), ('StudioStore', store),
                       ('StudioCanvasKt$Study$thumbnail$2$1$1', tile), ('Page', art)]:
        path = folder / (name + '.smali')
        path.write_text(edit(path.read_text()))
