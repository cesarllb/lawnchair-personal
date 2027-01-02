"""Keep Folder's native lifecycle, but return to the actual preview geometry."""
from pathlib import Path
import sys


root = Path(sys.argv[1]) / 'smali_classes17/com/android/launcher3/folder'
base = 'Lcom/android/launcher3/folder/'
folder = base + 'Folder;'
icon = base + 'FolderIcon;'
creator = base + 'FolderAnimationCreator;'
motion = 'Lapp/lawnchair/personal/FolderMotion;'
animator = 'Landroid/animation/AnimatorSet;'
canvas = 'Landroid/graphics/Canvas;'
paths = {base + name + ';': root / (name + '.smali')
         for name in ('Folder', 'FolderIcon', 'Folder$4', 'Folder$5', 'PreviewBackground')}
files = {owner: path.read_text() for owner, path in paths.items()}


def edit(owner, method, before, after):
    text = files[owner]
    first = text.index('.method ' + method) if method else 0
    last = text.index('.end method', first) if method else text.index('.method ')
    if text.count(before, first, last) != 1:
        raise ValueError(f'Unexpected {owner} {method}: {before}')
    files[owner] = text[:first] + text[first:last].replace(before, after) + text[last:]


def block(owner, method, start, stop, replacement):
    text = files[owner]
    left = text.index(start, text.index('.method ' + method))
    right = text.index(stop, left)
    edit(owner, method, text[left:right], replacement + '\n')


# Keep the original start/end listeners, keyboard, drop targets, accessibility,
# page state, and hardware-layer teardown for either style of animation.
edit(folder, '', '# instance fields', f'# instance fields\n.field private motion:{motion}')
files[folder] += f'''
.method private transition(Z){animator}
    .locals 3
    iget-object v0, p0, {folder}->motion:{motion}
    if-nez v0, :ready
    new-instance v0, {motion}
    invoke-direct {{v0}}, {motion}-><init>()V
    iput-object v0, p0, {folder}->motion:{motion}
    :ready
    iget-object v1, p0, {folder}->mFolderIcon:{icon}
    iget v2, p0, {folder}->mShelfHeight:I
    invoke-virtual {{v0, p0, v1, v2, p1}}, {motion}->create(Landroid/view/View;{icon}IZ){animator}
    move-result-object v0
    if-nez v0, :done
    invoke-direct {{p0}}, {folder}->getFolderAnimationManager(){creator}
    move-result-object v0
    invoke-interface {{v0, p1}}, {creator}->createAnimatorSet(Z){animator}
    move-result-object v0
    :done
    return-object v0
.end method
'''
opening = 'private animateOpen(Ljava/util/List;I)V'
closing = 'private animateClosed()V'
for method, reg in ((opening, 'v3'), (closing, 'v1')):
    block(folder, method, f'    invoke-direct {{p0}}, {folder}->getFolderAnimationManager(){creator}',
          f'    .local {reg}, "animatorSet":{animator}',
          f'''    invoke-direct {{p0, v2}}, {folder}->transition(Z){animator}
    move-result-object {reg}''')

# Finish a pending close *before* rebinding the items. Otherwise its end
# listener removes the newly opened panel and unbinds the new page.
cancel = f'    invoke-direct {{p0}}, {folder}->cancelRunningAnimations()V'
start = f'    iget-object v0, p0, {folder}->mActivityContext:Lcom/android/launcher3/views/ActivityContext;'
edit(folder, opening, start, f'''    iget-boolean v0, p0, {folder}->mIsAnimatingClosed:Z
    if-eqz v0, :bind_folder
{cancel}
    iget-boolean v0, p0, {folder}->mDestroyed:Z
    if-eqz v0, :bind_folder
    return-void
    :bind_folder
''' + start)

# Repeated Back/Home and a cancelled entry must complete exactly once, even
# when only a single shortcut remains after a drag.
handle = 'protected handleClose(Z)V'
start = f'    iget-object v0, p0, {folder}->mContent:{base}FolderPagedView;'
edit(folder, handle, start, f'''    iget-boolean v0, p0, {folder}->mIsAnimatingClosed:Z
    if-eqz v0, :first_close
    if-nez p1, :already_closing
{cancel}
    :already_closing
    return-void
    :first_close
''' + start)
block(folder, closing, f'    invoke-virtual {{p0}}, {folder}->isInAppDrawer()Z',
      '    :cond_1', cancel)
for number in (4, 5):
    listener = base + f'Folder${number};'
    edit(listener, '', '# instance fields', '# instance fields\n.field private cancelled:Z')
    files[listener] += f'''
.method public onAnimationCancel(Landroid/animation/Animator;)V
    .locals 1
    const/4 v0, 0x1
    iput-boolean v0, p0, {listener}->cancelled:Z
    return-void
.end method
'''
    marker = '    .end annotation'
    edit(listener, 'public onAnimationEnd(', marker, marker + f'''
    iget-boolean v0, p0, {listener}->cancelled:Z
    if-eqz v0, :opened
    return-void
    :opened''')

# The native close path restored the clip before drawing its children. This
# leaked icons, footer controls and widgets outside the shrinking outline.
draw = f'protected dispatchDraw({canvas})V'
block(folder, draw, '    .line 2092', '    .line 2102', f'''    invoke-super/range {{p0 .. p1}}, Lcom/android/launcher3/AbstractFloatingView;->dispatchDraw({canvas})V
    invoke-virtual {{p1, v8}}, {canvas}->restoreToCount(I)V
    .end local v8
    goto :goto_0''')

complete = 'private closeComplete(Z)V'
clear = f'    invoke-virtual {{p0}}, {folder}->clearFocus()V'
edit(folder, complete, clear, clear + f'''
    iget-object v2, p0, {folder}->mFooter:Landroid/widget/LinearLayout;
    const/high16 v3, 0x3f800000
    invoke-virtual {{v2, v3}}, Landroid/view/View;->setAlpha(F)V
    invoke-virtual {{v2, v0}}, Landroid/view/View;->setTranslationY(F)V
    iget-object v2, p0, {folder}->mFolderName:{base}FolderNameEditText;
    invoke-virtual {{v2}}, Landroid/view/View;->animate()Landroid/view/ViewPropertyAnimator;
    move-result-object v3
    invoke-virtual {{v3}}, Landroid/view/ViewPropertyAnimator;->cancel()V
    invoke-virtual {{v2, v0}}, Landroid/view/View;->setTranslationX(F)V''')
# The real badges already faded in with the live preview. Do not blink them
# off and replay the compact icon's shadow/dot animation on the last frame.
marker = '    .line 1157'
edit(folder, complete, marker, f'''    iget-object v2, p0, {folder}->motion:{motion}
    if-eqz v2, :stock_badges
    invoke-virtual {{v2}}, {motion}->custom()Z
    move-result v2
    if-nez v2, :cond_2
    :stock_badges
''' + marker)

# FolderMotion owns the entire workspace preview, including the child that
# draws its name. Keep FrameLayout.dispatchDraw in the original draw method
# so the label fades with the plate, without changing size or visibility.
# Reset on closeComplete too: an immediate close has no final animation frame.
edit(icon, '', '# instance fields', '# instance fields\n.field public previewFade:I')
restore = f'    invoke-virtual {{v2, v3}}, {icon}->setIconVisible(Z)V'
edit(folder, complete, restore, f'    iput v0, v2, {icon}->previewFade:I\n' + restore)
files[icon] = files[icon].replace('.method ' + draw, f'''.method private drawPreviewContent({canvas})V''')
files[icon] += f'''
.method {draw}
    .locals 2
    iget v0, p0, {icon}->previewFade:I
    if-eqz v0, :normal
    rsub-int v0, v0, 0xff
    if-lez v0, :done
    const/4 v1, 0x0
    invoke-virtual {{p1, v1, v0}}, {canvas}->saveLayerAlpha(Landroid/graphics/RectF;I)I
    move-result v0
    invoke-direct {{p0, p1}}, {icon}->drawPreviewContent({canvas})V
    invoke-virtual {{p1, v0}}, {canvas}->restoreToCount(I)V
    return-void
    :normal
    invoke-direct {{p0, p1}}, {icon}->drawPreviewContent({canvas})V
    :done
    return-void
.end method
'''
# The tap entry point is independent of the drag-and-drop open path.
# Keep the full native editor and widget shelf reachable from any silhouette.
info = 'Lcom/android/launcher3/model/data/FolderInfo;'
opening = 'public animateOpen()V'
edit(folder, opening, '.method ' + opening, '.method public openStandard()V')
files[folder] += f"""
.method {opening}
    .locals 1
    iget-object v0, p0, {folder}->mFolderIcon:{icon}
    invoke-static {{v0}}, Lapp/lawnchair/personal/FolderPopup;->open({icon})Z
    move-result v0
    if-nez v0, :done
    invoke-virtual {{p0}}, {folder}->openStandard()V
    :done
    return-void
.end method
"""

# Select the anchor before the native bounding box and inset constraints.
marker = '    .line 1448'
edit(folder, 'private centerAboutIcon()V', marker, f"""    iget-object v11, v0, {folder}->mInfo:{info}
    invoke-static {{v11}}, Lapp/lawnchair/personal/FolderPresentation;->contextual({info})Z
    move-result v11
    if-eqz v11, :keep_center
    move v9, v7
    move v10, v8
    :keep_center
""" + marker)

# Constrain the native 1x1 preview before the layout rule receives its size.
# Updating the background and rule together keeps the reveal and tap bounds aligned.
background = base + 'PreviewBackground;'
size = '    iget v4, v3, Lcom/android/launcher3/DeviceProfile;->folderIconSizePx:I'
edit(background, 'public setup(', size, size + """
    iget v5, v3, Lcom/android/launcher3/DeviceProfile;->folderIconOffsetYPx:I
    invoke-static {p3, v4, v5}, Lapp/lawnchair/personal/FolderPopup;->compactSize(Landroid/view/View;II)I
    move-result v4""")

for owner, path in paths.items():
    path.write_text(files[owner])
