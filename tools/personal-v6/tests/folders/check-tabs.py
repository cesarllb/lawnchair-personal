"""Drive the actual editor rail and scroll gestures on a headless JVM."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'
with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body, encoding='utf-8')

    studio = 'app.lawnchair.personal.'
    stub('android.content.Context', 'public class Context {}')
    stub('android.graphics.Color', 'public class Color { public static final int TRANSPARENT = 0; }')
    stub('android.view.Gravity', 'public class Gravity { public static final int CENTER_VERTICAL = 16; }')
    stub('android.graphics.Paint', '''
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public Paint(int flags) {}
    public float measureText(String s) { return s.length() * 8; }
    public void setColor(int color) {}
}''')
    stub('android.graphics.Canvas', '''
public class Canvas {
    public void drawRect(float l,float t,float r,float b,Paint p) {}
    public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p) {}
}''')
    stub('android.view.MotionEvent', '''
public class MotionEvent {
    public static final int ACTION_DOWN=0, ACTION_UP=1, ACTION_MOVE=2, ACTION_CANCEL=3,
            ACTION_POINTER_DOWN=5, ACTION_POINTER_UP=6;
    private final int action, count;
    private final float x,y;
    public MotionEvent(int a, float x, float y, int n) { action=a; this.x=x; this.y=y; count=n; }
    public int getActionMasked(){return action;}
    public int getPointerCount(){return count;}
    public float getX(){return x;}
    public float getY(){return y;}
}''')
    stub('android.view.ViewConfiguration', '''
public class ViewConfiguration {
    public int getScaledTouchSlop() { return 8; }
    public static ViewConfiguration get(android.content.Context c) { return new ViewConfiguration(); }
}''')
    stub('android.animation.ValueAnimator', '''
public class ValueAnimator {
    public interface Listener { void changed(ValueAnimator animator); }
    private Listener listener;
    public static boolean enabled=true;
    public static boolean areAnimatorsEnabled() { return enabled; }
    public static ValueAnimator ofFloat(float a, float b){ return new ValueAnimator(); }
    public ValueAnimator setDuration(long duration){ return this; }
    public void addUpdateListener(Listener l){listener=l;}
    public void cancel(){}
    public void start(){listener.changed(this);}
    public float getAnimatedFraction(){return 1;}
}''')
    stub('android.view.accessibility.AccessibilityNodeInfo', '''
public class AccessibilityNodeInfo {
    public int count,column;
    public boolean selected;
    public void setCollectionInfo(int c){count=c;}
    public void setCollectionItemInfo(int value){column=Math.abs(value)-1;selected=value>0;}
    public static class CollectionInfo {
        public static final int SELECTION_MODE_SINGLE=1;
        public static int obtain(int rows,int cols,boolean hierarchy,int mode){assert rows==1&&mode==1;return cols;}
    }
    public static class CollectionItemInfo {
        public static int obtain(int row,int rows,int col,int cols,boolean heading,boolean sel) {
            return (col+1)*(sel?1:-1);
        }
    }
}''')
    stub('android.view.View', '''
import android.content.Context;
import android.view.accessibility.AccessibilityNodeInfo;
public class View {
    public static final int VISIBLE=0,GONE=8,LAYOUT_DIRECTION_RTL=1,OVER_SCROLL_NEVER=2;
    private final Context c;
    public int direction,visible,scrollX,scrollY,l,t,r=400,b=480;
    private boolean selected;
    public AccessibilityDelegate delegate;
    public static class AccessibilityDelegate {
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info){}
    }
    public void setAccessibilityDelegate(AccessibilityDelegate d){delegate=d;}
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){}
    public View(Context context){c=context;}
    public Context getContext(){return c;}
    public int getLayoutDirection(){return direction;}
    public void setSelected(boolean s){selected=s;}
    public boolean isSelected(){return selected;}
    public int getVisibility(){return visible;}
    public int getLeft(){return l;} public int getRight(){return r;}
    public int getTop(){return t;} public int getBottom(){return b;}
    public int getWidth(){return r-l;} public int getHeight(){return b-t;}
    public int getScrollX(){return scrollX;} public int getScrollY(){return scrollY;}
    public void scrollTo(int x,int y){scrollX=x;scrollY=y;}
    public void smoothScrollTo(int x,int y){scrollTo(x,y);}
    public void setPadding(int l,int t,int r,int b){}
    public void setBackground(Object background){}
    public void setOverScrollMode(int mode){}
    public void setVerticalScrollBarEnabled(boolean v){}
    public void setHorizontalScrollBarEnabled(boolean v){}
    public void post(Runnable r){r.run();}
    public void invalidate(){}
    protected void onDetachedFromWindow(){}
}''')
    stub('android.view.ViewGroup', '''
public class ViewGroup extends View {
    public static class LayoutParams { public static final int WRAP_CONTENT=-2; }
    public ViewGroup(android.content.Context c){super(c);}
    private final java.util.List<View> children=new java.util.ArrayList<>();
    public void addView(View v){children.add(v);}
    public void addView(View v,LayoutParams p){addView(v);}
    public View getChildAt(int i){return children.get(i);}
    public int getChildCount(){return children.size();}
    protected void onLayout(boolean c,int l,int t,int r,int b){}
    protected void dispatchDraw(android.graphics.Canvas canvas){}
}''')
    stub('android.widget.LinearLayout', '''
public class LinearLayout extends android.view.ViewGroup {
    public LinearLayout(android.content.Context c){super(c);}
    public static class LayoutParams extends android.view.ViewGroup.LayoutParams {
        public LayoutParams(int w,int h,float weight){}
    }
    public void setGravity(int gravity){}
}''')
    stub('android.widget.Button', '''
public class Button extends android.view.View {
    private final String text;
    private final Runnable click;
    public int ink;
    public Button(android.content.Context c,String s,Runnable r){super(c);text=s;click=r;}
    public void performClick(){click.run();}
    public void setTextColor(int color){ink=color;}
    public String getText(){return text;}
    public android.graphics.Paint getPaint(){return new android.graphics.Paint(1);}
    public void setSingleLine(boolean single){}
    public void setEllipsize(Object mode){}
    public void setMinWidth(int px){} public void setMinimumWidth(int px){}
    public void setTextSize(float n){}
}''')
    for name in ['SeekBar','Switch']:
        stub('android.widget.'+name,'public class '+name+' extends android.view.View { public '+name+'(android.content.Context c){super(c);} }')
    stub('android.widget.HorizontalScrollView', '''
public class HorizontalScrollView extends android.view.ViewGroup {
    public HorizontalScrollView(android.content.Context c){super(c);}
    public void setFillViewport(boolean v){}
}''')
    stub('android.widget.ScrollView', '''
public class ScrollView extends android.view.ViewGroup {
    public ScrollView(android.content.Context c){super(c);}
    public boolean onInterceptTouchEvent(android.view.MotionEvent event){return false;}
    public boolean onTouchEvent(android.view.MotionEvent event){return true;}
}''')
    stub(studio+'FolderTheme','''
import android.widget.Button;
class FolderTheme {
    final android.content.Context context=new android.content.Context();
    final int accent=0xaabbcc,quiet=0x887766,line=0,selected=0x554477;
    int dp(int px){return px;}
    Button button(String text,Runnable click){return new Button(context,text,click);}
    Object touch(int color,int radius){return null;}
}''')
    session = (source / 'FolderSession.java').read_text()
    stub(studio+'FolderSession','''
class FolderSession {
    final boolean desktop;
    final int id;
    FolderSession(boolean desktop, int id){this.desktop=desktop;this.id=id;}
''' + next(l for l in session.splitlines() if 'static final int SIZE =' in l)
    + session[session.index('    boolean available('):session.index('    boolean fits(')] + '}')
    stub(studio+'CheckTabs', '''
import android.view.*;
import android.widget.*;
import android.animation.ValueAnimator;
import android.view.accessibility.AccessibilityNodeInfo;
import static android.view.MotionEvent.*;
import static app.lawnchair.personal.FolderSession.*;

public class CheckTabs {
    final String[] labels={"Size","Styles","Background","Decor","Widgets","Popup"};
    final FolderTheme theme = new FolderTheme();
    final FolderTabs rail;
    final FolderTabs.Pages pages;
    final ViewGroup strip;
    final int[] order;
    final int first,last;
    int chosen,changes;
    CheckTabs(boolean desktop, int id, boolean rtl) {
        order=desktop ? (id<0 ? new int[]{STYLE,SIZE,POPUP,BACKGROUND} : new int[]{STYLE,SIZE,POPUP,BACKGROUND,DECOR,WIDGETS})
                : (id<0 ? new int[]{STYLE,POPUP,BACKGROUND} : new int[]{STYLE,POPUP,BACKGROUND,DECOR});
        first=order[0];last=order[order.length-1];
        rail=new FolderTabs(theme,new FolderSession(desktop,id),labels,this::change);
        rail.direction=rtl ? View.LAYOUT_DIRECTION_RTL : 0;
        pages=new FolderTabs.Pages(rail);
        strip=(ViewGroup)rail.getChildAt(0);
        assert strip.getChildCount()==order.length;
        AccessibilityNodeInfo node=new AccessibilityNodeInfo();
        strip.onInitializeAccessibilityNodeInfo(node);
        assert node.count==order.length;
        for(int i=0;i<order.length;i++){
            Button tab=button(order[i]); assert tab.getText().equals(labels[order[i]]);
            tab.l=115*(rtl?order.length-1-i:i);tab.r=tab.l+115;
        }
        change(first);changes=0;
    }
    void change(int index) {
        assert button(index)!=null;
        chosen=index; changes++;
        rail.select(chosen);
        for(int i=0;i<order.length;i++){
            Button tab=button(order[i]);
            assert tab.isSelected()==(order[i]==index);
            assert tab.ink==(order[i]==index?theme.accent:theme.quiet);
            AccessibilityNodeInfo node=new AccessibilityNodeInfo();
            tab.delegate.onInitializeAccessibilityNodeInfo(tab,node);
            assert node.column==i && node.selected==(order[i]==index);
        }
    }
    Button button(int key) {
        for(int i=0;i<order.length;i++) if(order[i]==key) return (Button)strip.getChildAt(i);
        throw new AssertionError("Unknown tab: "+key);
    }
    void intercept(int action,int x,int y,int count,boolean expected) {
        boolean got=pages.onInterceptTouchEvent(new MotionEvent(action,x,y,count));
        assert got==expected : "intercept action="+action+" x="+x+" expected "+expected;
    }
    void send(int action,int x,int y,int count){
        assert pages.onTouchEvent(new MotionEvent(action,x,y,count));
    }
    void down(int x,int y,boolean direct) {
        intercept(ACTION_DOWN,x,y,1,false);
        if(direct)send(ACTION_DOWN,x,y,1);
    }
    void swipe(int dx,boolean direct) {
        down(200,120,direct);
        if(direct)send(ACTION_MOVE,200+dx,125,1);
        else intercept(ACTION_MOVE,200+dx,125,1,true);
        send(ACTION_UP,200+dx,125,1);
    }
    void navigate(boolean rtl,boolean direct){
        int dx=rtl?144:-144;
        swipe(-dx,direct);assert chosen==first&&changes==0;
        for(int i=1;i<order.length;i++){swipe(dx,direct);assert chosen==order[i];}
        int count=changes;swipe(dx,direct);assert chosen==last && count==changes;
        for(int i=order.length-2;i>=0;i--){swipe(-dx,direct);assert chosen==order[i];}
        count=changes;button(first).performClick();assert changes==count;
        button(last).performClick();assert changes==count+1&&chosen==last;
    }
    void exclusions(View control) {
        ViewGroup body=new LinearLayout(theme.context),row=new LinearLayout(theme.context);
        pages.scrollTo(0,90);body.t=40;body.scrollY=10;
        row.t=120;row.b=310;row.l=22;control.t=50;control.b=95;control.l=42;control.r=235;
        row.addView(control);body.addView(row);pages.addView(body);
        down(100,125,false);
        intercept(ACTION_MOVE,-36,128,1,false);
        intercept(ACTION_UP,-36,128,1,false);
        down(100,125,true);send(ACTION_MOVE,-36,125,1);send(ACTION_UP,-36,125,1);
        assert changes==0;
        // Just below a reserved row swiping must still be possible.
        down(100,175,true);send(ACTION_MOVE,-36,175,1);send(ACTION_UP,-36,175,1);
        assert chosen==SIZE && changes==1;
        control.visible=View.GONE;swipe(-120,true);assert chosen==POPUP;
    }
    void reject(){
        down(200,120,true);send(ACTION_MOVE,198,121,1);send(ACTION_UP,198,121,1);
        down(200,120,true);send(ACTION_MOVE,150,120,1);send(ACTION_UP,150,120,1);
        down(200,120,true);send(ACTION_MOVE,190,146,1);send(ACTION_MOVE,60,146,1);send(ACTION_UP,60,146,1);
        down(200,120,true);send(ACTION_MOVE,80,120,1);send(ACTION_UP,80,238,1);
        down(200,120,true);send(ACTION_MOVE,60,120,1);send(ACTION_CANCEL,60,120,1);
        assert changes==0;
        swipe(-150,true);assert chosen==SIZE;
    }
    void multi(int when) {
        boolean direct=when!=1;
        down(200,120,direct);
        if(when==1)intercept(ACTION_MOVE,80,120,1,true);
        if(when==2)send(ACTION_MOVE,80,120,1);
        send(ACTION_POINTER_DOWN,80,120,2);
        send(ACTION_POINTER_UP,80,120,2);
        send(ACTION_MOVE,50,120,1);
        send(ACTION_UP,50,120,1);
        assert changes==0 : "pointer interruption, path="+when;
        swipe(-120,true);assert chosen==SIZE : "new down did not reset";
    }
    void hero(boolean rtl) {
        int dx = rtl ? 144 : -144;
        pages.preview(new MotionEvent(ACTION_DOWN,200,55,1));
        pages.preview(new MotionEvent(ACTION_MOVE,200+dx,58,1));
        pages.preview(new MotionEvent(ACTION_UP,200+dx,58,1));
        assert chosen==SIZE;
        pages.preview(new MotionEvent(ACTION_DOWN,200,55,1));
        pages.preview(new MotionEvent(ACTION_POINTER_DOWN,180,56,2));
        pages.preview(new MotionEvent(ACTION_MOVE,200+dx,55,1));
        pages.preview(new MotionEvent(ACTION_UP,200+dx,55,1));
        assert chosen==SIZE;
    }
    static void footprints() {
        for(int kind:FolderPattern.CHOICES)
            for(int w=1;w<=3;w++)for(int h=1;h<=3;h++)
                for(int apps=-1;apps<=3;apps++)for(int mask=0;mask<512;mask++) {
                    FolderFit fit=new FolderFit(kind,w,h,apps,mask);
                    int distance=Integer.MAX_VALUE;
                    boolean compatible=false;
                    for(int x=1;x<=3;x++)for(int y=1;y<=3;y++) {
                        if(!FolderPattern.compatible(kind,x,y,apps)) continue;
                        compatible=true;
                        if((FolderSizes.bit(x,y)&mask)!=0)
                            distance=Math.min(distance,Math.abs(x-w)+Math.abs(y-h));
                    }
                    assert fit.compatible==compatible;
                    assert fit.fits==(distance<Integer.MAX_VALUE);
                    if(fit.compatible) assert FolderPattern.compatible(kind,fit.width,fit.height,apps);
                    if(fit.fits) {
                        assert (FolderSizes.bit(fit.width,fit.height)&mask)!=0;
                        assert Math.abs(fit.width-w)+Math.abs(fit.height-h)==distance;
                    }
                }
        assert new FolderFit(FolderPattern.RADIAL,1,1,2,511).label().equals("2 × 2");
        assert new FolderFit(FolderPattern.STACK,1,1,2,511).label().equals("2 × 1");
        assert !new FolderFit(FolderPattern.TRIANGLE,1,1,2,511).compatible;
        assert !new FolderFit(FolderPattern.RADIAL,1,1,3,1).fits;
        System.out.println("PASS closest supported footprints across all occupancy masks and dimensions");
    }
    public static void main(String[] args){
        footprints();
        new CheckTabs(true,42,false).hero(false);
        new CheckTabs(true,42,true).hero(true);
        System.out.println("PASS swipe on the preview and multi-touch recovery");
        int count=0;
        for(boolean desktop:new boolean[]{true,false})
            for(boolean rtl:new boolean[]{true,false})
                for(int id:new int[]{42,-1})
                    for(boolean direct:new boolean[]{true,false})
                        for(boolean animation:new boolean[]{true,false}){
                            ValueAnimator.enabled=animation;
                            new CheckTabs(desktop,id,rtl).navigate(rtl,direct);count++;
                        }
        System.out.println("PASS "+count+" tab combinations, buttons, accessibility, RTL, dock");
        new CheckTabs(true,42,false).reject();
        System.out.println("PASS jitter, short swipe, vertical, diagonal, cancel");
        CheckTabs t=new CheckTabs(true,42,false);
        for(View control:new View[]{new SeekBar(t.theme.context),new Switch(t.theme.context),new HorizontalScrollView(t.theme.context)})
            new CheckTabs(true,42,false).exclusions(control);
        System.out.println("PASS nested scrolling, reserved controls, hidden controls");
        for(int i=0;i<3;i++)new CheckTabs(true,42,false).multi(i);
        System.out.println("PASS multitouch before/after interception and recovery");
    }
}''')
    run(['javac','--release','8','-Xlint:-options','-encoding','UTF-8','-d',out,
        *Path(out).rglob('*.java'),source/'FolderTabs.java',source/'FolderFit.java',
        source/'FolderPattern.java',source/'FolderSizes.java'],check=True)
    run(['java','-ea','-cp',out,studio+'CheckTabs'],check=True)
