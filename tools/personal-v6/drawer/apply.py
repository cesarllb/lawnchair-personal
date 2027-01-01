"""Bind All Apps, the effects editor and the scene to the v6 launcher."""
from pathlib import Path
import sys
import editor
import hooks

root = Path(sys.argv[1])
editor.apply(root)
hooks.apply(root)

file = root / 'smali_classes16/app/lawnchair/ui/preferences/visual/SurfaceEffects.smali'
src = file.read_text()
# Skip both the wallpaper read and the old live-blur overlay for this mode.
# ScrimView can ask for the backdrop twice on a sheet. Neither call paints
# the scene here. The All Apps hook paints once, above the panel color.
pos = src.index('.method public static final backdrop(')
end = src.index('.end method', pos)
body = src[pos:end]
assert body.count('.locals 0') == 1 and '->photo(' in body
body = body.replace('.locals 0', '.locals 1')
anchor = '    invoke-static {p0, p1, p2, p3}, Lapp/lawnchair/ui/preferences/visual/SurfaceEffects;->photo('
assert body.count(anchor) == 1
body = body.replace(anchor, '''    const-string v0, "drawer"
    invoke-virtual {v0, p2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :normal_backdrop
    invoke-static {p0}, Lapp/lawnchair/personal/DrawerScene;->enabled(Landroid/view/View;)Z
    move-result v0
    if-eqz v0, :normal_backdrop
    return-void
    :normal_backdrop
''' + anchor)
src = src[:pos] + body + src[end:]
anchor = '    invoke-static {}, Lapp/lawnchair/personal/LiveBackdrop;->refresh()V'
assert src.count(anchor) == 1
src = src.replace(anchor, anchor + '\n    invoke-static {}, Lapp/lawnchair/personal/DrawerScene;->refresh()V')
file.write_text(src)

# Reload the selected Studio preset even if the system wallpaper id is unchanged.
layer = root / 'smali_classes11/app/lawnchair/studio/StudioLayer.smali'
src = layer.read_text()
start = src.index('.method public final refresh$lawnchair()V')
anchor = '    invoke-static {}, Lapp/lawnchair/personal/SplatRenderer;->stop()V'
pos = src.index(anchor, start, src.index('.end method', start)) + len(anchor)
layer.write_text(src[:pos] + '\n    invoke-static {}, Lapp/lawnchair/personal/DrawerScene;->refresh()V' + src[pos:])
