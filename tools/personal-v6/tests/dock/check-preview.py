"""Check the native dock dimensions and preview crop on a plain JDK."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[4] / 'lawnchair/src/app/lawnchair/personal'
with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body, encoding='utf-8')

    stub('app.lawnchair.personal.QuickBar', '''
public class QuickBar extends android.view.View {
    boolean stacked;
    public QuickBar(android.content.Context c){super(c);}
    boolean stacked(int width,int touch){stacked=true;return false;}
}''')
    stub('android.util.DisplayMetrics', '''
public class DisplayMetrics {
    public int widthPixels = 1080, heightPixels = 2400;
    public float density = 3;
}''')
    stub('android.content.Context', '''
public class Context {
    public android.util.DisplayMetrics getDisplayMetrics() { return new android.util.DisplayMetrics(); }
}''')
    stub('android.graphics.Rect', '''
public class Rect {
    public int left,top,right,bottom;
    public void setEmpty() { left = top = 0; }
}''')
    stub('android.graphics.Canvas', 'public class Canvas { public void drawColor(int c) {} }')
    stub('android.graphics.Outline', 'public class Outline { public void setRoundRect(int l,int t,int r,int b,float f) {} }')
    stub('android.graphics.drawable.Drawable', '''
public class Drawable {
    public int left,top,right,bottom,draws;
    public static class ConstantState { public Drawable newDrawable(android.content.Context c){return new Drawable();} }
    public Drawable mutate(){return this;}
    public ConstantState getConstantState(){return null;}
    public int getIntrinsicWidth(){return 900;}
    public int getIntrinsicHeight(){return 1200;}
    public void setBounds(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
    public void draw(android.graphics.Canvas c){draws++;}
}''')
    stub('android.view.MotionEvent', 'public class MotionEvent {}')
    stub('android.view.ViewOutlineProvider', '''
public abstract class ViewOutlineProvider {
    public abstract void getOutline(View v, android.graphics.Outline o);
}''')
    stub('android.view.View', '''
import android.content.Context;
public class View {
    public static final int IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS=4, INVISIBLE=4;
    public static class MeasureSpec {
        public static final int EXACTLY = 1 << 30;
        public static int makeMeasureSpec(int size,int mode){return size|mode;}
    }
    public static int resolveSize(int n,int spec){return spec==0 ? n : spec & 0x3fffffff;}
    public final Context c;
    public ViewGroup parent;
    public ViewGroup.LayoutParams params;
    public int width,height,left,top,id,visibility,paddingBottom;
    public int scrollX,scrollY;
    public int getLeft(){return left;} public int getTop(){return top;}
    public int getScrollX(){return scrollX;} public int getScrollY(){return scrollY;}
    public float getScaleX(){return sx;} public float getScaleY(){return sy;}
    public int getPaddingBottom(){return paddingBottom;}
    public float sx=1,sy=1,dy;
    public View(Context c){this.c=c;}
    public Context getResources(){return c;}
    public ViewGroup.LayoutParams getLayoutParams(){return params;}
    public View getRootView(){return parent==null?this:parent.getRootView();}
    public Object getParent(){return parent;}
    public void getLocationInWindow(int[] loc){loc[0]=88;loc[1]=123;}
    public View findViewById(int key){return key==id?this:null;}
    public void measure(int w,int h){onMeasure(w,h);}
    protected void onMeasure(int w,int h){setMeasuredDimension(resolveSize(width,w),resolveSize(height,h));}
    public void setMeasuredDimension(int w,int h){width=w;height=h;}
    public int getMeasuredWidth(){return width;}
    public int getMeasuredHeight(){return height;}
    public int getWidth(){return width;}
    public int getHeight(){return height;}
    public void setVisibility(int v){visibility=v;}
    public void setScaleX(float s){sx=s;} public void setScaleY(float s){sy=s;}
    public void setPivotX(float x){} public void setPivotY(float y){}
    public void setTranslationY(float y){dy=y;}
    public void layout(int l,int t,int r,int b){left=l;top=t;onLayout(true,l,t,r,b);}
    protected void onLayout(boolean changed,int l,int t,int r,int b){}
    public void setWillNotDraw(boolean v){} public void setImportantForAccessibility(int i){}
    public void setOutlineProvider(ViewOutlineProvider p){} public void setClipToOutline(boolean b){}
    protected void onDraw(android.graphics.Canvas canvas){}
}''')
    stub('android.view.ViewGroup', '''
public class ViewGroup extends View {
    public static class LayoutParams { public int width,height; }
    public int draws;
    public ViewGroup(android.content.Context c){super(c);}
    private final java.util.ArrayList<View> children=new java.util.ArrayList<>();
    public void addView(View v){assert v.parent==null;v.parent=this;children.add(v);}
    public View getChildAt(int n){return children.get(n);}
    public int getChildCount(){return children.size();}
    public View findViewById(int key){
        for(View child:children){View result=child.findViewById(key);if(result!=null)return result;}
        return super.findViewById(key);
    }
    public void offsetDescendantRectToMyCoords(View v,android.graphics.Rect r){
        while(v!=this){r.left+=v.left;r.top+=v.top;v=v.parent;}
    }
    protected void dispatchDraw(android.graphics.Canvas c){draws++;}
    public boolean onInterceptTouchEvent(MotionEvent e){return false;}
}''')
    stub('android.widget.FrameLayout', '''
public class FrameLayout extends android.view.ViewGroup {
    public FrameLayout(android.content.Context c){super(c);}
}''')
    stub('com.android.launcher3.folder.Folder', '''
public class Folder extends android.view.ViewGroup {
    public Folder(android.content.Context c){super(c);}
    @Override public void getLocationInWindow(int[] loc){loc[0]=313;loc[1]=510;}
}''')
    stub('app.lawnchair.personal.CheckDock', '''
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import static android.view.View.MeasureSpec.*;

public class CheckDock {
    static void preview(int height,int screenWidth,int screenHeight) {
        Context context=new Context();
        Canvas canvas=new Canvas();
        Drawable photo=new Drawable();
        ViewGroup preview=new ViewGroup(context),renderer=new ViewGroup(context);
        View dock=new View(context),workspace=new View(context);
        DockSample sample=new DockSample(context,preview,photo,5);
        int width=screenWidth/2,spec=makeMeasureSpec(width,EXACTLY);
        sample.measure(spec,0);
        sample.dispatchDraw(canvas);
        assert sample.draws==0 : "Loading workspace exposed";
        renderer.params=new ViewGroup.LayoutParams();
        renderer.params.width=screenWidth;renderer.params.height=screenHeight;
        dock.id=5;dock.height=height;dock.top=screenHeight-height;
        preview.addView(renderer);renderer.addView(workspace);renderer.addView(dock);
        sample.measure(spec,0);sample.layout(0,0,width,sample.height);
        sample.onDraw(canvas);sample.dispatchDraw(canvas);
        assert sample.getChildCount()==1 && sample.draws==1 && photo.draws==1;
        assert workspace.visibility==View.INVISIBLE && dock.visibility==0;
        assert preview.sx==.5f && preview.sy==.5f && preview.height==screenHeight;
        assert sample.height==Math.round((height+36)*.5f);
        assert preview.dy+preview.height*.5f==sample.height;
        assert photo.left<=0 && photo.right>=width && photo.bottom>=sample.height;
        int[] offset=new int[2];
        for(int scroll:new int[]{0,-158,253}) {
            sample.top=scroll;
            assert DockSample.wallpaperRoot(dock)==preview;
            DockSample.wallpaperOffset(dock,preview,offset);
            assert offset[0]==0 && offset[1]==screenHeight-height : "Blur moved with editor";
        }
        View outer=new View(context);
        DockSample.wallpaperOffset(outer,DockSample.wallpaperRoot(outer),offset);
        assert offset[0]==88 && offset[1]==123 : "Changed normal launcher coordinates";
    }
    static void folderReveal() {
        Context c = new Context();
        ViewGroup layer = new ViewGroup(c);
        com.android.launcher3.folder.Folder panel = new com.android.launcher3.folder.Folder(c);
        layer.addView(panel);
        // Non-zero window origin and scroll. A sample taken at the right-hand
        // icon (x=313) would exhaust a 591 px wallpaper 73 px before the edge.
        layer.scrollX=18; layer.scrollY=23;
        panel.layout(50,332,401,748);
        int[] offset=new int[2];
        for(float scale : new float[]{.42f,.62f,.85f,.999f}) {
            panel.sx=panel.sy=scale;
            DockSample.wallpaperOffset(panel,layer,offset);
            assert offset[0]==120 && offset[1]==432;
            assert offset[0]+panel.width<=591 && offset[1]+panel.height<=1280;
        }
        panel.sx=panel.sy=1;
        DockSample.wallpaperOffset(panel,layer,offset);
        assert offset[0]==313 && offset[1]==510 : "Preserve actual position for IME shifts";
        panel.sx=panel.sy=.68f;
        panel.parent=null;
        DockSample.wallpaperOffset(panel,panel,offset);
        assert offset[0]==313 && offset[1]==510 : "Detached panel";
    }
    static int quickProfiles(){
        Context context = new Context();
        ViewGroup host = new ViewGroup(context);
        QuickBar bar = new QuickBar(context);
        host.addView(bar);
        android.graphics.Rect system = new android.graphics.Rect();
        int checked = 0;
        for(float d : new float[]{1, 1.625f, 2, 2.625f, 3.5f, 4}) {
            int touch = Math.round(48*d), width = Math.round(360*d);
            for(int rows = 1; rows <= 5; rows++) for(boolean labels : new boolean[]{true,false}) {
                int cell = DockMetrics.row(Math.round((rows % 2 == 0 ? 32 : 64)*d),
                        Math.round(15*d), labels, touch);
                int icons = cell * rows;
                int prior = -1;
                for(int step = 0; step <= 17; step++) {
                    float factor = step / 10f;
                    QuickGeometry slot = new QuickGeometry(system,touch,factor);
                    system.bottom = 0;
                    int bottom = slot.bottom();
                    assert bottom >= prior && slot.height == touch;
                    if(step == 0) assert bottom == 0;
                    if(step == 10) assert bottom == Math.round(8*d);
                    if(step == 17) assert Math.abs(bottom - 41.6f*d) <= 1;
                    prior = bottom;
                    int height = DockMetrics.height(cell,rows,bottom,slot.height,touch);
                    // Reuse the same profile across initial dispatch, gesture, buttons and back.
                    for(int nav : new int[]{0, 16, 24, 48, 64, 24, 0}) {
                        system.bottom = Math.round(nav*d);
                        int updated = slot.bottom();
                        height = height - bottom + updated;
                        bottom = updated;
                        assert bottom == prior + system.bottom;
                        assert bottom == new QuickGeometry(system,touch,factor).bottom();
                        host.setMeasuredDimension(width,height);
                        host.paddingBottom = height - icons;
                        system.left = nav == 48 ? touch : 0;
                        system.right = nav == 16 ? touch : 0;
                        for(int side : new int[]{-touch, 0, Math.round(d*42)}) {
                            bar.measure(makeMeasureSpec(width-2*side,EXACTLY), makeMeasureSpec(touch,EXACTLY));
                            slot.layout(bar,side,width-side);
                            int edge = Math.round(touch * (20f / 48));
                            assert bar.stacked && bar.left >= system.left + edge;
                            assert bar.left + bar.width <= width - system.right - edge;
                            assert bar.top == icons + Math.round(touch/12f);
                            assert bar.height == touch && bar.top + bar.height == height - bottom;
                            assert bar.top + bar.height <= height - system.bottom;
                            checked++;
                        }
                    }
                }
            }
        }
        // A temporarily undersized parent must never leave an invisible tap target.
        system.left = 40; system.right = 12; system.bottom = 48;
        host.setMeasuredDimension(200,80); host.paddingBottom = 60;
        QuickGeometry tight = new QuickGeometry(system,48,0);
        tight.layout(bar,-30,230);
        assert bar.left == 40 && bar.width == 148;
        assert bar.top == 20 && bar.height == 12;
        host.setMeasuredDimension(24,24);
        tight.layout(bar,-30,230);
        assert bar.width == 0 && bar.height == 0;
        assert new QuickGeometry(system,48,Float.NaN).bottom() == 56;
        return checked;
    }
    public static void main(String[] args){
        int checked=0;
        for(int d=1;d<=4;d++) for(int icon:new int[]{32,48,64}) for(int rows=1;rows<=3;rows++)
            for(int search:new int[]{0,48,64}) for(int inset:new int[]{24,48}) for(boolean labels:new boolean[]{false,true}) {
                int cell=DockMetrics.row(icon*d,15*d,labels,48*d);
                assert cell>=48*d && cell-icon*d>=16*d+(labels?30*d:0);
                int bar=DockMetrics.height(cell,rows,inset*d,search*d,48*d);
                int gap=bar-cell*rows-inset*d-search*d;
                assert gap==(search==0?0:4*d) : "Unexpected search gap";
                if(!labels) assert bar < (icon*1.75*rows+inset+search+icon*.875)*d;
                checked++;
            }
        for(int h:new int[]{192,254,382,648}) {
            preview(h,1080,2400);
            preview(h,1600,2160);
        }
        folderReveal();
        System.out.println(checked+" dock profiles, "+quickProfiles()+" quick layouts and 8 preview crops plus folder reveal OK");
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', out,
         *Path(out).rglob('*.java'), source / 'DockSample.java', source / 'DockMetrics.java',
         Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal/QuickGeometry.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckDock'], check=True)
