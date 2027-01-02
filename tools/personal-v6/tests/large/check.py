"""Run the large folder grid, panel and badge pass on the JVM."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
source = here.parents[1] / 'folders/java/app/lawnchair/personal'

with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body)

    stub('android.view.View', '''
public class View {
    public static final int LAYOUT_DIRECTION_RTL=1;
    public interface OnAttachStateChangeListener {
        void onViewDetachedFromWindow(View view);
        void onViewAttachedToWindow(View view);
    }
    public OnAttachStateChangeListener listener;
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l){listener=l;}
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l){assert listener==l; listener=null;}
    public int direction;
    public int getLayoutDirection(){return direction;}
    public ViewParent parent=new ViewParent();
    public ViewParent getParent(){return parent;}
    public android.content.Context context=new android.content.Context();
    public android.content.Context getContext(){return context;}
    public void invalidate(){}
}''')
    stub('android.content.Context', '''
public class Context {
    public android.view.accessibility.AccessibilityManager manager=new android.view.accessibility.AccessibilityManager();
    public <T>T getSystemService(Class<T> type){return type.cast(manager);}
}''')
    stub('android.view.accessibility.AccessibilityManager', '''
public class AccessibilityManager {
    public boolean explore;
    public boolean isTouchExplorationEnabled(){return explore;}
}''')
    stub('android.view.ViewParent', '''
public class ViewParent {
    public boolean disallow;
    public void requestDisallowInterceptTouchEvent(boolean value){disallow=value;}
}''')
    stub('android.view.ViewConfiguration', '''
public class ViewConfiguration {
    public static ViewConfiguration get(android.content.Context c){return new ViewConfiguration();}
    public int getScaledTouchSlop(){return 8;}
    public int getScaledMinimumFlingVelocity(){return 50;}
}''')
    stub('android.view.MotionEvent', '''
public class MotionEvent {
    public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3;
    public final int action;
    public final float x,y;
    public int pointers=1;
    public MotionEvent(int action,float x,float y){this.action=action; this.x=x; this.y=y;}
    public int getActionMasked(){return action;}
    public float getX(){return x;}
    public float getY(){return y;}
    public int getPointerCount(){return pointers;}
}''')
    stub('android.view.VelocityTracker', '''
public class VelocityTracker {
    public static float speed;
    public static int count;
    public static VelocityTracker obtain(){count++; return new VelocityTracker();}
    public void addMovement(MotionEvent e){}
    public void computeCurrentVelocity(int units){assert units==1000;}
    public float getYVelocity(){return speed;}
    public void recycle(){assert --count>=0;}
}''')
    stub('android.view.animation.DecelerateInterpolator','public class DecelerateInterpolator {}')
    stub('android.animation.ValueAnimator', '''
public class ValueAnimator {
    public interface AnimatorUpdateListener {void update(ValueAnimator v);}
    public static boolean enabled=true;
    public static ValueAnimator last;
    boolean running;
    float value;
    AnimatorUpdateListener listener;
    public static ValueAnimator ofFloat(float from,float to){
        last=new ValueAnimator(); last.value=to; return last;
    }
    public static boolean areAnimatorsEnabled(){return enabled;}
    public void setDuration(int d){}
    public void setInterpolator(Object o){}
    public void addUpdateListener(AnimatorUpdateListener l){listener=l;}
    public Float getAnimatedValue(){return value;}
    public void start(){running=true;}
    public void finish(){assert running; running=false; listener.update(this);}
    public void cancel(){running=false;}
    public boolean isRunning(){return running;}
}''')
    stub('app.lawnchair.personal.RadialFolder', '''
import android.graphics.*;
import com.android.launcher3.folder.FolderIcon;
public class RadialFolder {
    RadialFolder(FolderIcon icon,LargeFolderGrid grid){}
    void draw(Canvas c,LargeFolderPanel panel){}
    void layout(RectF r){}
    int index(int i){return i;}
    float opacity(int i){return 1;}
}''')
    stub('com.android.launcher3.folder.FolderIcon', '''
public class FolderIcon extends android.view.View {
    public com.android.launcher3.model.data.FolderInfo mInfo;
}''')
    stub('com.android.launcher3.model.data.WorkspaceItemInfo', 'public class WorkspaceItemInfo {}')
    stub('com.android.launcher3.model.data.FolderInfo', '''
public class FolderInfo {
    public int container = -100, spanX, spanY, options;
    private final java.util.ArrayList<Object> contents = new java.util.ArrayList<>();
    public boolean hasOption(int flag) { return (options & flag) != 0; }
    public java.util.ArrayList<Object> getContents() { return contents; }
}''')
    stub('android.graphics.RectF', '''
public class RectF {
    public float left, top, right, bottom;
    public RectF() {}
    public RectF(float w,float h) { right=w; bottom=h; }
    public void set(float l,float t,float r,float b) { left=l; top=t; right=r; bottom=b; }
    public void set(RectF r) { left=r.left; top=r.top; right=r.right; bottom=r.bottom; }
    public void inset(float x,float y) { left+=x; top+=y; right-=x; bottom-=y; }
    public float width() { return right-left; }
    public float height() { return bottom-top; }
    public boolean isEmpty(){return height()<=0 || width()<=0;}
    public boolean contains(float x,float y){return x>=left && y>=top && x<right && y<bottom;}
    public float centerX() { return (right+left)/2; }
    public float centerY() { return (bottom+top)/2; }
}''')
    stub('android.graphics.Rect', '''
public class Rect {
    public int x,y,side;
    public void set(int l,int t,int r,int b) {
        assert r-l == b-t;
        x=(l+r)/2; y=(t+b)/2; side=r-l;
    }
}''')
    stub('android.graphics.Path', '''
public class Path {
    public enum Direction {CW}
    public final java.awt.geom.Path2D.Float geometry=new java.awt.geom.Path2D.Float();
    public int arcs, rects;
    public boolean closed;
    public float radius, sweep;
    public void rewind() { arcs=rects=0; closed=false; sweep=0; geometry.reset(); }
    public void moveTo(float x,float y){geometry.moveTo(x,y);}
    public void cubicTo(float x1,float y1,float x2,float y2,float x,float y){
        geometry.curveTo(x1,y1,x2,y2,x,y);
    }
    public void arcTo(RectF r,float angle,float amount,boolean move) {
        assert move == (arcs == 0) && r.width() > 0 && Math.abs(r.width()-r.height()) < .001;
        arcs++;
        sweep+=amount;
    }
    public void close() { closed=true; if(arcs==0)geometry.closePath(); }
    public void addRoundRect(RectF r,float x,float y,Direction d) {
        assert x==y && x>0 && r.width()>0 && r.height()>0;
        radius=x;
        rects++;
    }
}''')
    stub('android.graphics.Paint', '''
public class Paint {
    public static final int ANTI_ALIAS_FLAG=1;
    public enum Style {FILL, STROKE}
    private int color;
    public Paint(int flags) {}
    public void setColor(int color) { this.color=color; }
    public void setAlpha(int a){color=color&0xffffff|a<<24;}
    public int getColor() { return color; }
    public void setStyle(Style style) {}
    public void setStrokeWidth(float width) {}
}''')
    stub('android.graphics.Canvas', '''
public class Canvas {
    public int rects, paths, circles;
    public float x,y,radius;
    public Path outline;
    public float shift;
    public int save(){assert shift==0; return 1;}
    public void translate(float dx,float dy){assert dx==0; shift=dy;}
    public void restoreToCount(int count){assert count==1; shift=0;}
    public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p){
        assert r>l && b>t && shift==0;
        rects++;
    }
    public void drawRoundRect(RectF r,float x,float y,Paint paint) {
        assert x==y;
        rects++;
        radius=x;
    }
    public void drawPath(Path path,Paint paint) {
        assert path!=null && path.closed;
        paths++;
        outline=path;
    }
    public void drawCircle(float cx,float cy,float r,Paint paint) {
        assert r>0;
        if (circles++ == 0) { x=cx; y=cy; }
        else assert x==cx && y==cy;
    }
}''')
    stub('com.android.launcher3.icons.DotRenderer', '''
import android.graphics.*;
import java.util.*;
public class DotRenderer {
    public static class DrawParams {
        public int dotColor;
        public boolean leftAlign;
        public float scale;
        public Rect iconBounds = new Rect();
    }
    public final List<Integer> values = new ArrayList<>();
    public final List<Integer> x = new ArrayList<>();
    public final List<Integer> y = new ArrayList<>();
    public final List<Integer> sides = new ArrayList<>();
    public final List<Boolean> rtl = new ArrayList<>();
    public void draw(Canvas canvas,DrawParams dot,int count) {
        assert dot.scale > 0 && dot.scale <= 1.25 && dot.dotColor == 0xffed572d;
        values.add(count);
        x.add(dot.iconBounds.x);
        y.add(dot.iconBounds.y);
        sides.add(dot.iconBounds.side);
        rtl.add(dot.leftAlign);
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-sourcepath', out, '-d', out,
         *[str(source / (name + '.java')) for name in (
             'LargeFolderGrid', 'LargeFolderPanel', 'FolderPattern', 'FolderTriangle', 'FolderLook',
             'FolderSilhouette', 'OrbitLayout', 'WheelBand', 'FolderPresentation', 'FolderScroll')],
         str(here / 'CheckLarge.java'), str(here / 'CheckScroll.java')], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckLarge'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckScroll'], check=True)
