"""Refresh cached folder surfaces and Studio bindings without rebuilding the pager."""
from pathlib import Path
import sys


root = Path(sys.argv[1])
folder = 'Lcom/android/launcher3/folder/Folder;'
preview = 'Lcom/android/launcher3/folder/PreviewBackground;'
layer = 'Lapp/lawnchair/studio/StudioLayer;'
live = 'Lapp/lawnchair/personal/LiveBackdrop;'
utils = 'Lapp/lawnchair/util/LawnchairUtilsKt;'
gradient = 'Landroid/graphics/drawable/GradientDrawable;'
context = 'Landroid/content/Context;'
paths = {c: root / f'smali_classes{dex}/{c[1:-1]}.smali'
         for c, dex in ((folder, 17), (preview, 17), (layer, 11))}
files = {owner: path.read_text() for owner, path in paths.items()}


def replace(owner, method, old, new):
    body = files[owner]
    start = body.index('.method ' + method) if method else 0
    end = body.index('.end method', start) if method else body.index('.method ')
    if body.count(old, start, end) != 1:
        raise ValueError(f'Unexpected {owner} {method} around {old}')
    files[owner] = body[:start] + body[start:end].replace(old, new) + body[end:]


# The editor changes the shared finish while other icons and already inflated
# folders remain alive. Resolve colors only once per surface revision. Keep
# FolderAnimationManager in charge of the animated gradient colors.
for owner in (preview, folder):
    replace(owner, '', '# instance fields', '# instance fields\n.field private surfaceRevision:I')

mark = f'    iput v3, p0, {preview}->mBgColor:I'
replace(preview, 'public setup(', mark, mark + f'''
    invoke-static {{}}, {live}->revision()I
    move-result v3
    iput v3, p0, {preview}->surfaceRevision:I''')

replace(preview, 'public getBgColor()I', '    .locals 1', f'''    .locals 2
    invoke-static {{}}, {live}->revision()I
    move-result v0
    iget v1, p0, {preview}->surfaceRevision:I
    if-eq v0, v1, :color_ready
    iput v0, p0, {preview}->surfaceRevision:I
    iget-object v0, p0, {preview}->mContext:{context}
    invoke-static {{v0}}, {utils}->resolveFolderPreviewColor({context})I
    move-result v0
    iput v0, p0, {preview}->mBgColor:I
    :color_ready''')

# In native mode compact icons skip SurfaceEffects.backdrop entirely. Register
# the view even then, so the first switch to a custom tint updates every icon.
guard = f'''    iget-object v0, p0, {preview}->mInvalidateDelegate:Landroid/view/View;

    if-eqz v0, :cond_0'''
replace(preview, 'public drawBackground(', guard, guard + f'''
    invoke-static {{v0}}, {live}->watch(Landroid/view/View;)V''')

alpha = f'    invoke-virtual {{v3, v2}}, {gradient}->setAlpha(I)V'
replace(folder, 'protected onFinishInflate()V', alpha, alpha + f'''
    invoke-static {{}}, {live}->revision()I
    move-result v3
    iput v3, p0, {folder}->surfaceRevision:I''')
draw = '    .line 2086'
replace(folder, 'protected dispatchDraw(', draw, f'''    invoke-static {{p0}}, {live}->watch(Landroid/view/View;)V
    invoke-static {{}}, {live}->revision()I
    move-result v0
    iget v1, p0, {folder}->surfaceRevision:I
    if-eq v0, v1, :alpha_ready
    iput v0, p0, {folder}->surfaceRevision:I
    invoke-virtual {{p0}}, {folder}->getContext(){context}
    move-result-object v0
    invoke-static {{v0}}, {utils}->getFolderBackgroundAlpha({context})I
    move-result v0
    iget-object v1, p0, {folder}->mBackground:{gradient}
    invoke-virtual {{v1, v0}}, {gradient}->setAlpha(I)V
    :alpha_ready
''' + draw)

# Studio resets artScene on refresh but may retain the previous scene while
# the drawer is open. Only defer capture if draw() can actually use the frame.
reset = f'    iput-object v1, p0, {layer}->artScene:Lapp/lawnchair/studio/Scene;'
replace(layer, 'public final refresh$lawnchair()V', reset, reset + f'''
    invoke-static {{}}, {live}->rebind()V''')
guard = f'''    iget-object v1, v0, {layer}->scene:Lapp/lawnchair/studio/Scene;

    if-eqz v1, :cond_1'''
replace(layer, 'public onPreDraw()Z', guard, guard.replace('->scene:', '->artScene:'))

for owner, path in paths.items():
    path.write_text(files[owner])
