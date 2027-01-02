"""Avoid desktop recapture during overlays and fill the stock folder pool at idle."""
from pathlib import Path
import sys

root = Path(sys.argv[1])
base = 'Lcom/android/launcher3/'
pool = base + 'util/ViewCache;'
entry = pool[:-1] + '$CacheEntry;'
context = 'Landroid/content/Context;'
view = 'Landroid/view/View;'
activity = 'Landroid/app/Activity;'
frames = 'Lapp/lawnchair/personal/TransitionFrames;'
warm = 'Lapp/lawnchair/personal/FolderWarmup;'
layer = 'Lapp/lawnchair/studio/StudioLayer;'


def insert(file, marker, before='', after=''):
    text = file.read_text()
    if text.count(marker) != 1:
        raise ValueError(f'Unexpected {file.name} at {marker}')
    file.write_text(text.replace(marker, before + marker + after))


ui = root / 'smali_classes17/com/android/launcher3'
insert(ui / 'folder/Folder.smali', '    .line 787\n    iget-object v0, p0, ' + base + 'folder/Folder;->mLauncherDelegate:',
       before=f'    invoke-static {{p0, p1}}, {frames}->watch({view}Landroid/animation/Animator;)V\n')
insert(ui / 'allapps/AllAppsTransitionController.smali',
       '    invoke-static {v4, v5}, Lapp/lawnchair/personal/DrawerScene;->transition(Landroid/content/Context;F)V',
       after=f'\n    invoke-static {{v4, v5}}, {frames}->drawer({activity}F)V')

studio = root / 'smali_classes11/app/lawnchair/studio/StudioLayer.smali'
insert(studio, '.method private final canAnimate()Z\n    .locals 3', after=f'''
    iget-object v0, p0, {layer}->root:{base}LauncherRootView;
    invoke-static {{v0}}, {frames}->busy({view})Z
    move-result v0
    if-eqz v0, :normal_clock
    const/4 v0, 0x0
    return v0
    :normal_clock''')
# Always let the first valid capture through. When the animation ends, the
# existing signature check commits the final workspace position and decorations.
insert(studio, '    if-eqz v1, :studio_measure\n    iget-boolean v1, v0, ' + layer + '->hasDecor:Z',
       before=f'''    if-eqz v1, :studio_measure
    iget-object v1, v0, {layer}->root:{base}LauncherRootView;
    invoke-static {{v1}}, {frames}->busy({view})Z
    move-result v1
    if-eqz v1, :check_desktop
    return v2
    :check_desktop
    iget-object v1, v0, {layer}->artScene:Lapp/lawnchair/studio/Scene;
''')

# Use the normal pool, tag and recycle path. Never take a cached view out of
# circulation, and stop on a capacity or contents change between idle slices.
cache = root / 'smali_classes4/com/android/launcher3/util/ViewCache.smali'
src = cache.read_text()
if '->cache_entry_tag_id:I' not in src or 'warmFolderIcon' in src:
    raise ValueError('Unexpected ViewCache')
cache.write_text(src + f'''
.method public final warmFolderIcon(I{context}I)Z
    .locals 4
    iget-object v0, p0, {pool}->mCache:Landroid/util/SparseArray;
    invoke-virtual {{v0, p1}}, Landroid/util/SparseArray;->get(I)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, {entry}
    if-eqz v0, :skip
    iget v1, v0, {entry}->mCurrentSize:I
    if-ne v1, p3, :skip
    iget v1, v0, {entry}->mMaxSize:I
    if-ge p3, v1, :skip
    invoke-static {{p2}}, Landroid/view/LayoutInflater;->from({context})Landroid/view/LayoutInflater;
    move-result-object v1
    const/4 v2, 0x0
    const/4 v3, 0x0
    invoke-virtual {{v1, p1, v2, v3}}, Landroid/view/LayoutInflater;->inflate(ILandroid/view/ViewGroup;Z){view}
    move-result-object v1
    sget v2, {base}R$id;->cache_entry_tag_id:I
    invoke-virtual {{v1, v2, v0}}, {view}->setTag(ILjava/lang/Object;)V
    invoke-virtual {{p0, p1, v1}}, {pool}->recycleView(I{view})V
    const/4 v0, 0x1
    return v0
    :skip
    const/4 v0, 0x0
    return v0
.end method
''')
model = root / 'smali_classes7/com/android/launcher3/ModelCallbacks.smali'
insert(model, f'    .line 179\n    invoke-virtual {{v4, v5, v6}}, {pool}->setCacheSize(II)V',
       before=f'''    move v7, v6
    invoke-static {{v6}}, {warm}->capacity(I)I
    move-result v6
''', after=f'''
    iget-object v6, p0, {base}ModelCallbacks;->launcher:{base}Launcher;
    invoke-static {{v6, v4, v5, v7}}, {warm}->schedule({activity}{pool}II)V''')
