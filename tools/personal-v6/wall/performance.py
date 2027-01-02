"""Last StudioLayer pass. Run after wall, splat, drawer and folder hooks."""
from pathlib import Path
import sys

LAYER = 'Lapp/lawnchair/studio/StudioLayer;'
CLOCK = 'Lapp/lawnchair/personal/StudioFrames;'
DESIGN = 'Lapp/lawnchair/studio/Design;'
FRAME = 'Lapp/lawnchair/personal/LiveBackdrop$Frame;'
MOTION = 'Landroid/view/MotionEvent;'


def once(s, old, new):
    if s.count(old) != 1:
        raise ValueError(f'Expected one StudioLayer match for {old!r}')
    return s.replace(old, new)


def patch(s):
    def block(start, end, replacement, marker):
        nonlocal s
        a = s.index(start)
        b = s.index(end, a)
        assert marker in s[a:b] and '.end method' not in s[a:b]
        s = s[:a] + replacement + s[b:]

    field = f'{LAYER}->frames:{CLOCK}'
    anchor = '.field private waiting:Z'
    s = once(s, anchor, anchor + f'\n.field private final frames:{CLOCK}')
    anchor = '    invoke-direct {p0}, Ljava/lang/Object;-><init>()V'
    s = once(s, anchor, anchor + f'''
    new-instance v0, {CLOCK}
    invoke-direct {{v0}}, {CLOCK}-><init>()V
    iput-object v0, p0, {field}''')

    # Keep Studio's focus, visibility, motion, animation-scale and resumed checks.
    # Do not start a second loop in the drawer or an overview drag.
    block('    if-nez v0, :cond_0\n\n    iget-object v0, p0, ' + LAYER + '->launcher:',
          '    :cond_0\n    invoke-static {}, Landroid/animation/ValueAnimator;',
          '    if-eqz v0, :cond_2\n', '->isDragging()Z')
    block(f'    iget-object v0, p0, {LAYER}->power:',
          '    :cond_2\n    :goto_1', f'''    iget-object v0, p0, {LAYER}->power:Landroid/os/PowerManager;
    iget-object v2, p0, {LAYER}->root:Lcom/android/launcher3/LauncherRootView;
    invoke-static {{v2, v0}}, {CLOCK}->visible(Landroid/view/View;Landroid/os/PowerManager;)Z
    move-result v1
''', '->isPowerSaveMode()Z')
    # Only the first DOWN can begin a pulse. No synthetic interaction from
    # recapturing a page, long-press animation, moving an icon or dropping it.
    touch = f'.method public final touch({MOTION})V'
    block(touch, '.end method', f'''{touch}
    .locals 4
    iget-object v0, p0, {field}
    invoke-virtual {{v0, p1}}, {CLOCK}->press({MOTION})Z
    move-result v0
    if-eqz v0, :done
    invoke-direct {{p0}}, {LAYER}->canAnimate()Z
    move-result v0
    if-eqz v0, :done
    invoke-direct {{p0}}, {LAYER}->inTransition()Z
    move-result v0
    if-nez v0, :done
    invoke-virtual {{p1}}, {MOTION}->getX()F
    move-result v0
    iput v0, p0, {LAYER}->tx:F
    invoke-virtual {{p1}}, {MOTION}->getY()F
    move-result v0
    iput v0, p0, {LAYER}->ty:F
    invoke-static {{}}, Landroid/os/SystemClock;->uptimeMillis()J
    move-result-wide v2
    iput-wide v2, p0, {LAYER}->interactiveStart:J
    invoke-direct {{p0}}, {LAYER}->invalidate()V
    :done
    return-void
''', '->getActionMasked()I')
    block('    :studio_keep\n', '    :cond_7\n    invoke-static {v3, v4}, Ljava/lang/Long;',
          '    :studio_keep\n', '->interactiveStart:J')

    # Keep capture and per-icon styling in place, but avoid per-item pairs,
    # hash lookups and decoration preference reads when no ornaments exist.
    anchor = '    check-cast v9, Ljava/util/Collection;'
    s = once(s, anchor, anchor + f'''
    iget-boolean v10, v0, {LAYER}->hasDecor:Z
    if-eqz v10, :cond_b''')
    anchor = f'    iget-object v1, p0, {LAYER}->tick:Ljava/lang/Runnable;'
    block(anchor + '\n\n    invoke-static {}, Landroid/os/SystemClock;', '    .line 189',
          anchor + f'''
    iget-object v2, p0, {field}
    invoke-virtual {{v2, v0, v1}}, {CLOCK}->post(Landroid/view/View;Ljava/lang/Runnable;)V
''', ':studio_fast')
    for name in ('private final stop()V', 'public final refresh$lawnchair()V'):
        a = s.index('.method ' + name)
        marker = '    invoke-static {}, Lapp/lawnchair/personal/SplatRenderer;->stop()V'
        b = s.index(marker, a, s.index('.end method', a)) + len(marker)
        s = s[:b] + f'''
    iget-object v0, p0, {field}
    invoke-virtual {{v0}}, {CLOCK}->reset()V
''' + s[b:]

    anchor = f'    iget-wide v4, v0, {LAYER}->interactiveStart:J'
    block('    invoke-static {}, Landroid/os/SystemClock;->uptimeMillis()J\n\n    move-result-wide v7',
          '    sub-long v9, v7, v4', f'''{anchor}
    iget-object v1, v0, {field}
    iget-object v6, v0, {LAYER}->design:{DESIGN}
    invoke-virtual {{v1, v6, v4, v5}}, {CLOCK}->sample({DESIGN}J)J
    move-result-wide v7
''', anchor)
    art = next(line for line in s.splitlines() if 'LiveBackdrop;->art(' in line)
    assert '{v1 .. v6}' in art and art.endswith('Pulse;)V')
    return once(s, art, f'''    iget-object v7, v0, {field}
    iget-object v7, v7, {CLOCK}->frame:{FRAME}
''' + art.replace('v1 .. v6', 'v1 .. v7')[:-2] + FRAME + ')V')


if __name__ == '__main__':
    file = Path(sys.argv[1]) / 'smali_classes11/app/lawnchair/studio/StudioLayer.smali'
    file.write_text(patch(file.read_text()))
