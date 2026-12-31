"""Wire the live Studio art, background sample and editor into the v6 effects."""
from pathlib import Path
import sys

root = Path(sys.argv[1])
visual = root / 'smali_classes16/app/lawnchair/ui/preferences/visual'
bridge = 'Lapp/lawnchair/personal/LiveBackdrop;'
studio = 'Lapp/lawnchair/studio/'
effects = 'Lapp/lawnchair/ui/preferences/visual/SurfaceEffects;'
view = 'Landroid/view/View;'
canvas = 'Landroid/graphics/Canvas;'
bitmap = 'Landroid/graphics/Bitmap;'
context = 'Landroid/content/Context;'

def patch(file, before, after):
    text = file.read_text()
    assert text.count(before) == 1, (file, before)
    file.write_text(text.replace(before, after))

launcher = root / 'smali_classes7/com/android/launcher3/LauncherRootView.smali'
home = f'invoke-static {{p0, p1}}, {effects}->home({view}{canvas})V'
patch(launcher, home, f'invoke-static {{p0, p1}}, {bridge}->begin({view}{canvas})V\n    ' + home)
scrim = 'iget-object v0, p0, Lcom/android/launcher3/LauncherRootView;->mSysUiScrim:Lcom/android/launcher3/graphics/SysUiScrim;'
anchor = ':cond_0\n    ' + scrim
patch(launcher, anchor, f':cond_0\n    invoke-static {{p1}}, {bridge}->end({canvas})V\n    ' + scrim)

layer = root / 'smali_classes11/app/lawnchair/studio/StudioLayer.smali'
art = studio + 'ArtRenderer;'
sig = f'{canvas}{studio}Scene;{studio}Design;F{studio}Pulse;'
patch(layer, f'invoke-virtual/range {{v1 .. v6}}, {art}->draw({sig})V',
      f'invoke-static/range {{v1 .. v6}}, {bridge}->art({art}{sig})V')

fx = visual / 'SurfaceEffects.smali'
patch(fx, 'invoke-virtual {p1, v1}, Landroid/graphics/Canvas;->drawColor(I)V',
      f'invoke-static {{v1}}, {bridge}->tint(I)V')
args = f'({view}{canvas}Ljava/lang/String;Landroid/graphics/Path;)V'
method = '.method public static final backdrop' + args
patch(fx, method, method + f"""
    .locals 0
    .annotation runtime Lkotlin/jvm/JvmStatic;
    .end annotation
    invoke-static {{p0, p1, p2, p3}}, {effects}->photo{args}
    invoke-static {{p0, p1, p2, p3}}, {bridge}->overlay{args}
    return-void
.end method

.method private static final photo{args}""")
anchor = '.method private final refresh()V\n    .locals 6'
patch(fx, anchor, anchor + f'\n    invoke-static {{}}, {bridge}->refresh()V')
patch(fx, f'.line 94\n    invoke-direct {{p0, p1}}, {effects}->wallpaperId({context})I', f"""
    invoke-static {{p1}}, {bridge}->resume({context})Z
    move-result v0
    if-eqz v0, :check_id
    const/4 v0, -0x2
    sput v0, {effects}->sourceId:I
    :check_id
    invoke-direct {{p0, p1}}, {effects}->wallpaperId({context})I""")
patch(fx, 'if-eqz p1, :cond_1\n\n    .line 180', f"""
    invoke-virtual {{p2}}, Lapp/lawnchair/ui/preferences/visual/Finish;->getRadius()I
    move-result v0
    const/4 v1, 0x0
    if-nez p1, :photo_status
    const/4 v1, 0x1
    :photo_status
    invoke-static {{v1, v0}}, {bridge}->sourceResult(ZI)V
    if-eqz p1, :cond_1

    .line 180""")
patch(fx, 'const/16 v0, 0x140', f'invoke-static {{p2}}, {bridge}->sampleEdge(I)I\n    move-result v0')
patch(fx, 'const v5, 0x44b54000    # 1450.0f', 'const v5, 0x443e0000    # 760.0f')
preview = visual / 'SurfaceEditor$Editor$1$1$1.smali'
anchor = f'->readSource$default({effects}{context}IILjava/lang/Object;){bitmap}\n\n    move-result-object v0'
patch(preview, anchor, anchor + f"""
    invoke-static {{v1, v0}}, {bridge}->preview({context}{bitmap}){bitmap}
    move-result-object v0""")
