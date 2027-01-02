"""Exercise the desktop dial with the packaged geometry, movement and touch controller."""
from pathlib import Path
from tempfile import TemporaryDirectory
from subprocess import run

src = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'

with TemporaryDirectory() as folder:
    def stub(name, source):
        path = Path(folder, *name.split('.')).with_suffix('.java')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + source)

    launcher = 'com.android.launcher3.'
    tiny = 'app.lawnchair.personal.'
    stub('android.graphics.RectF', '''
public class RectF {
    public float left = 13, top = 37;
    public boolean isEmpty(){return false;}
    public float width(){return 300;} public float height(){return 300;}
    public float centerX(){return 163;} public float centerY(){return 187;}
}''')
    stub('android.graphics.Canvas','public class Canvas { public int painted; }')
    stub('android.graphics.drawable.Drawable', '''
public class Drawable {
    public Object callback;
    public void setCallback(Object c){callback=c;}
    public void setBounds(int l,int t,int r,int b){assert l>=13 && t>=37 && r<=313 && b<=337;}
    public void draw(android.graphics.Canvas c){assert callback!=null; c.painted++;}
    public int getAlpha(){return 255;}
    public void setAlpha(int a){assert a>=0 && a<=255;}
}''')
    stub('android.view.View', '''
public class View {
    public static final int LAYOUT_DIRECTION_RTL=1;
    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View v); void onViewDetachedFromWindow(View v);
    }
}''')
    stub('android.view.ViewParent', '''
public class ViewParent {
    public boolean claimed;
    public void requestDisallowInterceptTouchEvent(boolean value){claimed=value;}
}''')
    stub('android.view.ViewConfiguration', '''
public class ViewConfiguration {
    public static ViewConfiguration get(Object context){return new ViewConfiguration();}
    public int getScaledTouchSlop(){return 8;}
}''')
    stub('android.view.accessibility.AccessibilityManager', '''
public class AccessibilityManager {
    public boolean explore;
    public boolean isTouchExplorationEnabled(){return explore;}
}''')
    stub('android.view.MotionEvent', '''
public class MotionEvent {
    public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3;
    public int action, count=1;
    public float x, y;
    public long time;
    public MotionEvent(int action, double angle, long t){
        this.action=action;time=t;
        x=(float)(163+107*Math.sin(angle));y=(float)(187-107*Math.cos(angle));
    }
    public int getActionMasked(){return action;} public int getPointerCount(){return count;}
    public float getX(){return x;} public float getY(){return y;} public long getEventTime(){return time;}
    public int getHistorySize(){return 0;} public float getHistoricalX(int i){throw new Error();}
    public float getHistoricalY(int i){throw new Error();} public long getHistoricalEventTime(int i){throw new Error();}
}''')
    stub('android.view.animation.DecelerateInterpolator', '''
public class DecelerateInterpolator { public DecelerateInterpolator(float v){} }''')
    stub('android.animation.Animator', 'public class Animator {}')
    stub('android.animation.AnimatorListenerAdapter', '''
public class AnimatorListenerAdapter { public void onAnimationEnd(Animator animator){} }''')
    stub('android.animation.ValueAnimator', '''
public class ValueAnimator extends Animator {
    public static boolean enabled;
    public static ValueAnimator active;
    public static boolean areAnimatorsEnabled(){return enabled;}
    public static ValueAnimator ofFloat(float a,float b){return new ValueAnimator();}
    public void setDuration(long t){assert t>0 && t<=780;}
    public void setInterpolator(Object i){}
    public void addUpdateListener(java.util.function.Consumer<ValueAnimator> c){}
    public Object getAnimatedValue(){return 0f;}
    private AnimatorListenerAdapter listener;
    public void addListener(AnimatorListenerAdapter l){listener=l;}
    public void start(){active=this;}
    public void cancel(){active=null;listener.onAnimationEnd(this);}
}''')
    stub(launcher+'model.data.ItemInfo','public class ItemInfo {}')
    stub(launcher+'model.data.WorkspaceItemInfo','public class WorkspaceItemInfo extends ItemInfo {}')
    stub(launcher+'model.data.FolderInfo', '''
public class FolderInfo extends ItemInfo {
    public java.util.ArrayList<ItemInfo> items=new java.util.ArrayList<>();
    public java.util.ArrayList<ItemInfo> getContents(){return items;}
}''')
    stub(launcher+'folder.FolderIcon', '''
import android.view.*;
import android.view.accessibility.AccessibilityManager;
public class FolderIcon extends View {
    public com.android.launcher3.model.data.FolderInfo mInfo=new com.android.launcher3.model.data.FolderInfo();
    public ViewParent parent=new ViewParent();
    public AccessibilityManager access=new AccessibilityManager();
    public OnAttachStateChangeListener listener;
    public FolderIcon getContext(){return this;}
    public <T> T getSystemService(Class<T> c){return c.cast(access);}
    public ViewParent getParent(){return parent;}
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l){listener=l;}
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l){assert listener==l;listener=null;}
    public boolean isAttachedToWindow(){return true;}
    public boolean isShown(){return true;} public boolean isPressed(){return false;}
    public void invalidate(){} public int getLayoutDirection(){return 0;}
}''')
    stub(tiny+'FolderIcons', '''
class FolderIcons {
    static int loads;
    void bind(Object c, Object info, java.util.function.Consumer<android.graphics.drawable.Drawable> cb){
        loads++;
        cb.accept(new android.graphics.drawable.Drawable());
    }
    void clear(){}
}''')
    stub(tiny+'NestedFolders', '''
class NestedFolders {
    static android.graphics.drawable.Drawable badge(Object c,Object f,int size){
        return new android.graphics.drawable.Drawable();
    }
}''')
    stub(tiny+'LargeFolderPanel', '''
class LargeFolderPanel {
    void badges(android.graphics.Canvas c,LargeFolderGrid g,int a,int b,boolean rtl){assert c.painted==g.slotCount();}
}''')
    stub(tiny+'Test', '''
import android.graphics.*;
import android.animation.ValueAnimator;
import android.view.MotionEvent;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.*;

class Test {
    static void sequence(int count, int direction){
        FolderIcon icon=new FolderIcon();
        for(int i=0;i<count;i++) icon.mInfo.items.add(new WorkspaceItemInfo());
        LargeFolderGrid grid=new LargeFolderGrid(FolderPattern.RADIAL,2,2,count,0);
        RadialFolder ring=new RadialFolder(icon,grid);
        ring.layout(new RectF());
        assert grid.pageCount()==1 && grid.visibleCount()==Math.min(count,7);
        double step=direction*Math.PI*2/grid.visibleCount();
        assert ring.itemAt(163,187)==null;
        MotionEvent center=new MotionEvent(0,0,0);
        center.y=187;
        assert !ring.intercept(center,false) && !icon.parent.claimed;
        assert !ring.intercept(new MotionEvent(0,0,0),false) && icon.parent.claimed;
        assert !ring.intercept(new MotionEvent(1,0,30),false) && !icon.parent.claimed;
        for(int turn=0;turn<count;turn++){
            assert ring.itemAt(163,80)==icon.mInfo.items.get(Math.floorMod(-turn*direction,count));
            assert !ring.intercept(new MotionEvent(0,0,0),false);
            int before=FolderIcons.loads;
            for(int i=1;i<=6;i++) {
                assert ring.intercept(new MotionEvent(2,step*i/6,40*i),false);
                ring.draw(new Canvas(),new LargeFolderPanel());
            }
            assert ring.intercept(new MotionEvent(1,step,450),false);
            assert !icon.parent.claimed;
            assert FolderIcons.loads-before==(count>7?1:0);
            for(int i=0;i<grid.visibleCount();i++) {
                float x=13+300*grid.centerX(i,false),y=37+300*grid.centerY(i);
                assert ring.itemAt(x,y)==icon.mInfo.items.get(ring.index(i));
            }
        }
        assert !ring.intercept(new MotionEvent(0,0,0),false);
        assert !ring.intercept(new MotionEvent(2,0,601),true) && !icon.parent.claimed;
        icon.access.explore=true;
        assert !ring.intercept(new MotionEvent(0,0,0),false) && !icon.parent.claimed;
        icon.access.explore=false;
        ring.intercept(new MotionEvent(0,0,0),false);
        MotionEvent multi=new MotionEvent(2,step,50);
        multi.count=2;
        assert ring.intercept(multi,false) && !icon.parent.claimed;
        assert ring.intercept(new MotionEvent(1,step,70),false);
        ring.intercept(new MotionEvent(0,0,0),false);
        ring.intercept(new MotionEvent(2,.25,40),false);
        assert !ring.intercept(new MotionEvent(3,.25,60),false) && !icon.parent.claimed;
        ValueAnimator.enabled=true;
        ring.intercept(new MotionEvent(0,0,0),false);
        ring.intercept(new MotionEvent(2,.6,30),false);
        assert ring.intercept(new MotionEvent(1,1,55),false) && ValueAnimator.active!=null;
        ring.intercept(new MotionEvent(0,0,70),false);
        assert ring.intercept(new MotionEvent(1,0,95),false) && ValueAnimator.active==null;
        ValueAnimator.enabled=false;
        ring.onViewDetachedFromWindow(icon);
        ring.onViewAttachedToWindow(icon);
        ring.draw(new Canvas(),new LargeFolderPanel());
        ring.dispose();
        assert icon.listener==null;
    }
    public static void main(String[] args){
        for(int n:new int[]{2,3,6,7,8,10,21,80,250}) for(int dir:new int[]{1,-1}) sequence(n,dir);
        System.out.println("Desktop wheel OK: tap mapping, 7 cached slots, braking, cancellation, accessibility, long press and detach");
    }
}''')
    run(['javac', '-d', folder, *Path(folder).rglob('*.java'),
         *(src / (name + '.java') for name in ('FolderPattern', 'LargeFolderGrid', 'OrbitLayout',
                                               'OrbitWheel', 'RadialFolder'))], check=True)
    run(['java', '-ea', '-cp', folder, tiny+'Test'], check=True)
