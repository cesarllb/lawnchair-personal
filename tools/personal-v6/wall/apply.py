"""Tune the Personal-v6 Studio renderer in a disposable apktool tree."""
from pathlib import Path
import sys

STUDIO = Path("smali_classes11/app/lawnchair/studio")


def replace(src, needle, repl):
    if src.count(needle) != 1:
        raise ValueError(f"Expected exactly one v6 match for {needle!r}")
    return src.replace(needle, repl)


def studio(src):
    src = replace(src, '.field private waiting:Z', '''.field private waiting:Z

.field private artScene:Lapp/lawnchair/studio/Scene;

.field private keyScratch:Lkotlin/jvm/internal/Ref$LongRef;

.field private hasDecor:Z''')
    # Preserve the existing lifecycle, power-save and motion gates, including
    # cancellation via View.removeCallbacks. Use the next vsync during a pulse.
    src = replace(src, '''    const-wide/16 v2, 0x28

    invoke-virtual {v0, v1, v2, v3}, Lcom/android/launcher3/LauncherRootView;->postDelayed(Ljava/lang/Runnable;J)Z''', '''    invoke-static {}, Landroid/os/SystemClock;->uptimeMillis()J
    move-result-wide v2
    iget-wide v4, p0, Lapp/lawnchair/studio/StudioLayer;->interactiveStart:J
    sub-long/2addr v2, v4
    const-wide/16 v4, 0x4e3
    cmp-long v6, v2, v4
    if-gez v6, :studio_idle

    invoke-virtual {v0, v1}, Landroid/view/View;->postOnAnimation(Ljava/lang/Runnable;)V
    goto :cond_5

    :studio_idle
    const-wide/16 v2, 0x19
    invoke-virtual {v0, v1, v2, v3}, Landroid/view/View;->postOnAnimationDelayed(Ljava/lang/Runnable;J)V''')
    # An invisible foreground contributes only the static sky. Animated
    # per-icon ornaments still get their own check at cond_0.
    src = replace(src, '    if-gtz v0, :cond_4\n\n    :cond_0', '''    if-lez v0, :cond_0
    iget-object v0, p0, Lapp/lawnchair/studio/StudioLayer;->design:Lapp/lawnchair/studio/Design;
    invoke-virtual {v0}, Lapp/lawnchair/studio/Design;->getOpacity()I
    move-result v0
    if-gtz v0, :cond_4

    :cond_0''')
    src = replace(src, '''    new-instance v1, Lkotlin/jvm/internal/Ref$LongRef;

    invoke-direct {v1}, Lkotlin/jvm/internal/Ref$LongRef;-><init>()V''', '''    iget-object v1, p0, Lapp/lawnchair/studio/StudioLayer;->keyScratch:Lkotlin/jvm/internal/Ref$LongRef;
    if-nez v1, :studio_has_key
    new-instance v1, Lkotlin/jvm/internal/Ref$LongRef;
    invoke-direct {v1}, Lkotlin/jvm/internal/Ref$LongRef;-><init>()V
    iput-object v1, p0, Lapp/lawnchair/studio/StudioLayer;->keyScratch:Lkotlin/jvm/internal/Ref$LongRef;
    :studio_has_key''')
    # While a page is sliding, rebuilding the procedural wallpaper per pixel
    # regenerates random placements, contour paths and nearest-neighbor edges.
    # Keep one stable background but always move ornaments with their targets.
    src = replace(src, '.method private final layoutKey()J', '''.method private final inTransition()Z
    .locals 2
    iget-object v0, p0, Lapp/lawnchair/studio/StudioLayer;->launcher:Lapp/lawnchair/LawnchairLauncher;
    invoke-virtual {v0}, Lapp/lawnchair/LawnchairLauncher;->getWorkspace()Lcom/android/launcher3/Workspace;
    move-result-object v1
    invoke-virtual {v1}, Lcom/android/launcher3/PagedView;->isPageInTransition()Z
    move-result v1
    if-nez v1, :moving
    iget-boolean v1, p0, Lapp/lawnchair/studio/StudioLayer;->hasDecor:Z
    if-eqz v1, :studio_drag
    invoke-virtual {v0}, Lapp/lawnchair/LawnchairLauncher;->getHotseat()Lcom/android/launcher3/Hotseat;
    move-result-object v1
    invoke-virtual {v1}, Lcom/android/launcher3/Hotseat;->getPagedView()Lapp/lawnchair/hotseat/HotseatPagedView;
    move-result-object v1
    invoke-virtual {v1}, Lcom/android/launcher3/PagedView;->isPageInTransition()Z
    move-result v1
    if-nez v1, :moving
    :studio_drag
    invoke-virtual {v0}, Lapp/lawnchair/LawnchairLauncher;->getDragController()Lcom/android/launcher3/dragndrop/LauncherDragController;
    move-result-object v1
    invoke-virtual {v1}, Lcom/android/launcher3/dragndrop/LauncherDragController;->isDragging()Z
    move-result v1
    :moving
    return v1
.end method

.method private final layoutKey()J''')
    # Only individually applied ornaments track a moving hotseat. A wallpaper
    # without those ornaments doesn't need to remeasure on every dock swipe.
    dock = '    invoke-virtual {v2}, Lapp/lawnchair/LawnchairLauncher;->getHotseat()Lcom/android/launcher3/Hotseat;'
    src = replace(src, dock, '''    iget-boolean v3, p0, Lapp/lawnchair/studio/StudioLayer;->hasDecor:Z
    if-eqz v3, :cond_4
''' + dock)
    src = replace(src, '    iput-object v1, p0, Lapp/lawnchair/studio/StudioLayer;->signature:Ljava/lang/Long;', '''    iput-object v1, p0, Lapp/lawnchair/studio/StudioLayer;->signature:Ljava/lang/Long;
    iput-object v1, p0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;
    sget-object v1, Lapp/lawnchair/studio/StudioStore;->INSTANCE:Lapp/lawnchair/studio/StudioStore;
    iget-object v2, p0, Lapp/lawnchair/studio/StudioLayer;->launcher:Lapp/lawnchair/LawnchairLauncher;
    invoke-virtual {v1, v2}, Lapp/lawnchair/studio/StudioStore;->hasDecor$lawnchair(Landroid/content/Context;)Z
    move-result v1
    iput-boolean v1, p0, Lapp/lawnchair/studio/StudioLayer;->hasDecor:Z
    const/4 v1, 0x0''')
    src = replace(src, '    invoke-direct {v0}, Lapp/lawnchair/studio/StudioLayer;->layoutKey()J', '''    iget-object v1, v0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;
    if-eqz v1, :studio_measure
    iget-boolean v1, v0, Lapp/lawnchair/studio/StudioLayer;->hasDecor:Z
    if-nez v1, :studio_measure
    invoke-direct {v0}, Lapp/lawnchair/studio/StudioLayer;->inTransition()Z
    move-result v1
    if-eqz v1, :studio_measure
    return v2

    :studio_measure
    invoke-direct {v0}, Lapp/lawnchair/studio/StudioLayer;->layoutKey()J''')
    src = replace(src, '    iput-object v5, v0, Lapp/lawnchair/studio/StudioLayer;->scene:Lapp/lawnchair/studio/Scene;', '''    iput-object v5, v0, Lapp/lawnchair/studio/StudioLayer;->scene:Lapp/lawnchair/studio/Scene;
    iget-object v6, v0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;
    if-eqz v6, :studio_select
    invoke-direct {v0}, Lapp/lawnchair/studio/StudioLayer;->inTransition()Z
    move-result v6
    if-nez v6, :studio_keep
    :studio_select
    iput-object v5, v0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;
    :studio_keep''')
    # Scrolling may already have reached the final pixel while the pager
    # still reports a transition. Commit the last capture even for equal keys.
    src = replace(src, '''    :cond_c
    move/from16 v18, v2''', '''    :cond_c
    iget-object v5, v0, Lapp/lawnchair/studio/StudioLayer;->scene:Lapp/lawnchair/studio/Scene;
    iget-object v6, v0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;
    if-eq v5, v6, :studio_unchanged
    invoke-direct {v0}, Lapp/lawnchair/studio/StudioLayer;->inTransition()Z
    move-result v1
    if-nez v1, :studio_unchanged
    iput-object v5, v0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;
    iget-object v1, v0, Lapp/lawnchair/studio/StudioLayer;->root:Lcom/android/launcher3/LauncherRootView;
    invoke-virtual {v1}, Landroid/view/View;->invalidate()V
    :studio_unchanged
    move/from16 v18, v2''')
    src = replace(src, '    iget-object v3, v0, Lapp/lawnchair/studio/StudioLayer;->scene:Lapp/lawnchair/studio/Scene;', '    iget-object v3, v0, Lapp/lawnchair/studio/StudioLayer;->artScene:Lapp/lawnchair/studio/Scene;')
    return src


def runtime(src):
    # capture$collect already marks the apps on every dock page. The QSB is
    # added separately. Keep its preview marker, but pass inDock=true instead
    # of letting Kotlin's default-argument mask supply false.
    start = src.index('    invoke-virtual {v12}, Lcom/android/launcher3/Hotseat;->getQsb()Landroid/view/View;')
    end = src.index('    goto :goto_a', start)
    qsb = src[start:end]
    if '->capture$add$default(' not in qsb or '.end method' in qsb:
        raise ValueError('Unexpected Studio search bar capture')
    qsb = replace(qsb, 'const/16 v10, 0xc0', 'const/16 v10, 0x40')
    qsb = replace(qsb, 'const/4 v9, 0x0', 'const/4 v9, 0x1')
    return src[:start] + qsb + src[end:]


def scene(src):
    # Keep the immutable original available for StudioPreview markers and
    # StudioLayer.drawDock. Cache the selection on its owner, not globally.
    anchor = '.field private final width:I'
    src = replace(src, anchor, anchor + '\n.field private volatile wallpaper:Lapp/lawnchair/studio/Scene;')
    return src + '''
.method public final forWallpaper()Lapp/lawnchair/studio/Scene;
    .locals 1
    iget-object v0, p0, Lapp/lawnchair/studio/Scene;->wallpaper:Lapp/lawnchair/studio/Scene;
    if-nez v0, :ready
    invoke-static {p0}, Lapp/lawnchair/personal/WallpaperTargets;->select(Lapp/lawnchair/studio/Scene;)Lapp/lawnchair/studio/Scene;
    move-result-object v0
    iput-object v0, p0, Lapp/lawnchair/studio/Scene;->wallpaper:Lapp/lawnchair/studio/Scene;
    :ready
    return-object v0
.end method
'''


def renderer(src):
    # Filter before *both* the cache comparison and the layout copy. p2 also
    # feeds the splat renderer and the identity check on the most recent page.
    src = replace(src, '    move-object/from16 v2, p2', '''    invoke-virtual/range {p2 .. p2}, Lapp/lawnchair/studio/Scene;->forWallpaper()Lapp/lawnchair/studio/Scene;
    move-result-object p2
    move-object/from16 v2, p2''')
    # The pool is thread-local. Repeated snapshots are served from the MRU
    # without walking six layouts, copying targets or reordering the list.
    src = replace(src, '    check-cast v10, Ljava/util/ArrayList;', '''    check-cast v10, Ljava/util/ArrayList;
    invoke-virtual {v10}, Ljava/util/ArrayList;->size()I
    move-result v3
    if-eqz v3, :studio_search
    add-int/lit8 v3, v3, -0x1
    invoke-virtual {v10, v3}, Ljava/util/ArrayList;->get(I)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Lapp/lawnchair/studio/Page;
    iget-object v3, v0, Lapp/lawnchair/studio/Page;->recent:Lapp/lawnchair/studio/Scene;
    if-ne v3, v2, :studio_search
    invoke-virtual {v0}, Lapp/lawnchair/studio/Page;->getDesign()Lapp/lawnchair/studio/Design;
    move-result-object v3
    if-ne v3, v9, :studio_search
    move-object v2, v0
    goto/16 :studio_paint
    :studio_search''')
    src = replace(src, '    move-object v2, v0\n\n    .line 39', '''    move-object/from16 v3, p2
    iput-object v3, v0, Lapp/lawnchair/studio/Page;->recent:Lapp/lawnchair/studio/Scene;
    move-object v2, v0

    .line 39''')
    return replace(src, '    .line 40', '    :studio_paint\n    .line 40')


def page(src):
    src = replace(src, '.field private final accent:I', '''.field private final accent:I

.field recent:Lapp/lawnchair/studio/Scene;

.field private usedBodies:[Z''')
    src = replace(src, '    new-array v10, v2, [Z', '''    iget-object v10, v0, Lapp/lawnchair/studio/Page;->usedBodies:[Z
    if-nez v10, :studio_clear
    new-array v10, v2, [Z
    iput-object v10, v0, Lapp/lawnchair/studio/Page;->usedBodies:[Z
    goto :studio_ready
    :studio_clear
    const/4 v2, 0x0
    invoke-static {v10, v2}, Ljava/util/Arrays;->fill([ZZ)V
    :studio_ready''')
    # Coordinates come from finite float screen positions. Their squared
    # values cannot overflow double. The intrinsic sqrt avoids hypot's
    # general exponent-normalization path for every ripple sample.
    src = replace(src, '.method private final wave(FF)F', '''.method private static distance(DD)D
    .locals 0
    mul-double/2addr p0, p0
    mul-double/2addr p2, p2
    add-double/2addr p0, p2
    invoke-static {p0, p1}, Ljava/lang/Math;->sqrt(D)D
    move-result-wide p0
    return-wide p0
.end method

.method private final wave(FF)F''')
    if src.count('Ljava/lang/Math;->hypot(DD)D') != 5:
        raise ValueError("Unexpected radius computations")
    return src.replace('Ljava/lang/Math;->hypot(DD)D', 'Lapp/lawnchair/studio/Page;->distance(DD)D')


def apply(root):
    folder = Path(root) / STUDIO
    edits = {}
    for name, fn in [('StudioLayer', studio), ('StudioRuntime', runtime),
                     ('Scene', scene), ('Page', page), ('ArtRenderer', renderer)]:
        path = folder / (name + '.smali')
        edits[path] = fn(path.read_text())
    for path, data in edits.items():
        path.write_text(data)


if __name__ == '__main__':
    apply(sys.argv[1])
