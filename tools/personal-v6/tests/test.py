"""Exercise the live background pipeline with JVM test doubles, without a device."""
from pathlib import Path
import subprocess as sp
import tempfile
import os
import shutil

base = Path(__file__).resolve().parent
HELPER = base.parent / 'ui/java/app/lawnchair/personal/LiveBackdrop.java'
tmp = tempfile.TemporaryDirectory()
os.chdir(tmp.name)
JDK = Path(shutil.which("javac")).parent

def make(name,body):
    path=Path('stubs',name.replace('.','/')+'.java')
    path.parent.mkdir(parents=True,exist_ok=True)
    pkg,cls=name.rsplit('.',1)
    path.write_text(f'package {pkg};\npublic class {cls} '+'{\n'+body+'\n}\n')
make('android.os.Build','public static class VERSION { public static int SDK_INT = 33; }')
make('android.content.SharedPreferences','''
 public java.util.Map<String,Integer> data=new java.util.HashMap<>();
 public int getInt(String key,int fallback){return data.getOrDefault(key,fallback);}
 public boolean getBoolean(String key,boolean fallback){return data.getOrDefault(key,fallback?1:0)!=0;}
''')
make('android.content.Context','''
 public final SharedPreferences prefs=new SharedPreferences();
 public SharedPreferences getSharedPreferences(String key,int flags){
    assert key.equals("home_effects_v5"); return prefs;
 }
 public android.content.res.Resources getResources(){return new android.content.res.Resources();}
''')
make('android.content.res.Resources','public android.util.DisplayMetrics getDisplayMetrics(){return new android.util.DisplayMetrics();}')
make('android.util.DisplayMetrics','public int widthPixels=1080,heightPixels=2400;')
Path('stubs/android/util').mkdir(exist_ok=True, parents=True)
p=Path('stubs/android/util/SparseArray.java')
p.write_text('package android.util; public class SparseArray<E> extends java.util.HashMap<Integer,E>{public void put(int key,E value){super.put(key,value);}}')
make('android.view.View','''
 public View root=this;
 public android.content.Context context;
 public int w=1080,h=2400,x=3,y=5;
 public int windowX,windowY,invalidations;
 public View(android.content.Context c){context=c;}
 public void invalidate(){invalidations++;}
 public View getRootView(){return root;}
 public int getWidth(){return w;}public int getHeight(){return h;}
 public android.content.Context getContext(){return context;}
 public void getLocationInWindow(int[] loc){loc[0]=x;loc[1]=y;}
 public void getLocationOnScreen(int[] loc){loc[0]=x+windowX;loc[1]=y+windowY;}
''')
make('app.lawnchair.personal.DockSample','''
 public static void wallpaperOffset(android.view.View view,android.view.View root,int[] location){
    assert root==view.getRootView();
    view.getLocationInWindow(location);
 }
''')
make('android.view.Window','public int radius=-1; public void setBackgroundBlurRadius(int r){radius=r;}')
make('android.view.WindowManager','public boolean enabled=true; public boolean isCrossWindowBlurEnabled(){return enabled;}')
make('android.app.Activity','''
 public final android.view.Window window=new android.view.Window();
 public final android.view.WindowManager wm=new android.view.WindowManager();
 public boolean destroyed;
 public boolean isDestroyed(){return destroyed;}
 public android.view.Window getWindow(){return window;}
 public android.view.WindowManager getWindowManager(){return wm;}
''')
p=Path('stubs/android/app/Activity.java')
p.write_text(p.read_text().replace('class Activity {','class Activity extends android.content.Context {'))
make('android.graphics.Canvas','''
 public boolean accel=true;
 public int depth=0;
 public java.util.List<String> trace=new java.util.ArrayList<>();
 public java.util.List<RenderNode> nodes=new java.util.ArrayList<>();
 public Canvas(){}
 public Canvas(Bitmap b){accel=false;}
 public boolean isHardwareAccelerated(){return accel;}
 public void drawBitmap(Bitmap b,Object src,RectF r,Paint p){trace.add("bitmap");}
 public void drawColor(int argb){trace.add("tint"+Integer.toHexString(argb));}
 public void scale(float x,float y){assert x>0 && y>0;}
 public void translate(float x,float y){trace.add("move"+(int)x+","+(int)y);}
 public boolean clipPath(Path p){trace.add("clip");return true;}
 public int save(){return ++depth;}
 public void restoreToCount(int n){assert depth>=n;depth=n-1;}
 public void drawRenderNode(RenderNode n){assert accel && n.hasDisplayList();nodes.add(n);trace.add(n.label);}
''')
make('android.graphics.Bitmap','''
 public static class Config {public static Config ARGB_8888 = new Config();}
 public int w,h;
 public static Bitmap createBitmap(int w,int h,Config c){Bitmap b=new Bitmap();b.w=w;b.h=h;return b;}
 public int getWidth(){return w;} public int getHeight(){return h;}
''')
make('android.graphics.Paint','public static final int FILTER_BITMAP_FLAG=1; public Paint(int flags){}')
make('android.graphics.Shader','public static class TileMode {public static TileMode CLAMP=new TileMode();}')
make('android.graphics.RectF','public RectF(float l,float t,float r,float b){}')
make('android.graphics.Path','')
make('android.graphics.RenderEffect','''
 public float radius;
 public static RenderEffect createBlurEffect(float x,float y,Shader.TileMode mode){assert x>0 && x==y && mode==Shader.TileMode.CLAMP; RenderEffect e=new RenderEffect();e.radius=x;return e;}
''')
make('android.graphics.RenderNode','''
 public String label;
 public RenderEffect effect;
 public Canvas draw;
 public int recordings=0;
 public boolean valid=false;
 public static int created=0;
 public RenderNode(String name){label=name;created++;}
 public boolean setPosition(int l,int t,int r,int b){assert l<r && t<b;return true;}
 public Canvas beginRecording(){recordings++;valid=false;return draw=new Canvas();}
 public void endRecording(){assert draw!=null; valid=true;}
 public void discardDisplayList(){valid=false;}
 public boolean hasDisplayList(){return valid;}
 public boolean setRenderEffect(RenderEffect effect){this.effect=effect;return true;}
''')
make('app.lawnchair.studio.Scene','''
 private int width,height;
 public Scene(int w,int h,int page,java.util.List<?> items){width=w;height=h;}
 public int getWidth(){return width;} public int getHeight(){return height;}
''')
make('app.lawnchair.studio.Design','''
 public Art art=new Art();
 public boolean gradient;
 public Art getArt(){return art;}
 public boolean getGradient(){return gradient;}
''')
make('app.lawnchair.studio.Art','public static final Art OFF=new Art();')
make('app.lawnchair.studio.Pulse','')
make('app.lawnchair.studio.StudioStore','''
 public static final StudioStore INSTANCE=new StudioStore();
 public Design style=new Design(); public Design design(android.content.Context c){return style;}
''')
make('app.lawnchair.studio.ArtRenderer','''
 public static final ArtRenderer INSTANCE=new ArtRenderer();
 public int calls;
 public void draw(android.graphics.Canvas c,Scene s,Design d,float t,Pulse p){
    calls++; if(d.art!=Art.OFF)c.trace.add("art");
 }
''')
sp.run([str(JDK/'javac'),'-d','out',*map(str,Path('stubs').rglob('*.java')),str(HELPER),str(base/'Test.java'),str(base/'Legacy.java')],check=True)
sp.run([str(JDK/'java'),'-ea','-cp','out','Test'],check=True)
for name in ('RenderEffect','RenderNode'):
  f=Path('out/android/graphics/'+name+'.class')
  f.rename(f.with_suffix('.unused'))
sp.run([str(JDK/'java'),'-ea','-cp','out','Legacy'],check=True)
