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
    public int left,top;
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
    public int width,height,left,top,id,visibility;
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
        System.out.println(checked+" dock profiles and 8 preview crops OK");
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', out,
         *Path(out).rglob('*.java'), source / 'DockSample.java', source / 'DockMetrics.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckDock'], check=True)
