"""Drive QuickWidgets' production touch routing with a small JVM view tree."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'
dialog = (source / 'QuickWidgets.java').read_text(encoding='utf-8')


def method(signature, depth=1):
    """Extract a complete method including its nested callbacks."""
    indent = '    ' * depth
    begin = dialog.index('\n' + indent + signature) + 1
    end = dialog.index('\n' + indent + '}\n', begin)
    return dialog[begin:end + len(indent) + 2]


methods = '\n'.join(method(sig) for sig in [
    'private boolean canPull(', '@Override public boolean dispatchTouchEvent(',
    'private void settle(', 'private void resetPull(', '@Override protected void onStop('])
hit_test = method('static boolean atTop(', 2)
harness = '''
package app.lawnchair.personal;
import java.util.*;
import static app.lawnchair.personal.MotionEvent.*;

class MotionEvent {
    static final int ACTION_DOWN=0, ACTION_UP=1, ACTION_MOVE=2, ACTION_CANCEL=3,
            ACTION_POINTER_DOWN=5, ACTION_POINTER_UP=6;
    static int copies;
    int action;
    final int pointers;
    final float x,y,speed;
    boolean copy;
    MotionEvent(int a,float x,float y,int pointers,float speed){
        action=a; this.x=x; this.y=y; this.pointers=pointers; this.speed=speed;
    }
    static MotionEvent obtain(MotionEvent e){
        MotionEvent c=new MotionEvent(e.action,e.x,e.y,e.pointers,e.speed);
        c.copy=true; copies++; return c;
    }
    void setAction(int value){assert copy; action=value;}
    void recycle(){assert copy; copy=false; copies--;}
    int getActionMasked(){return action;}
    int getPointerCount(){return pointers;}
    float getX(){return x;}
    float getY(){return y;}
}
class VelocityTracker {
    static int live;
    boolean recycled,computed;
    float speed;
    static VelocityTracker obtain(){live++; return new VelocityTracker();}
    void addMovement(MotionEvent event){assert !recycled; speed=event.speed;}
    void computeCurrentVelocity(int units){assert !recycled && units==1000; computed=true;}
    float getYVelocity(){assert !recycled && computed; return speed;}
    void recycle(){assert !recycled; recycled=true; live--;}
}
class ValueAnimator {
    static boolean enabled;
    static boolean areAnimatorsEnabled(){return enabled;}
}
class DecelerateInterpolator { DecelerateInterpolator(float factor){} }
class View {
    static final int VISIBLE=0;
    int left,top,w,h,scrollX,scrollY,visibility;
    boolean back,forward;
    float shift;
    Runnable end;
    float target;
    boolean animating;
    int getWidth(){return w;}
    int getHeight(){return h;}
    int getTop(){return top;}
    float getScaleX(){return 1;}
    float getScaleY(){return 1;}
    float getX(){return left;}
    float getY(){return top+shift;}
    int getScrollX(){return scrollX;}
    int getScrollY(){return scrollY;}
    int getVisibility(){return visibility;}
    boolean canScrollVertically(int direction){return direction<0 ? back || scrollY>0 : forward;}
    void getLocationInWindow(int[] a){a[0]=left; a[1]=top+Math.round(shift);}
    void setTranslationY(float value){shift=value;}
    float getTranslationY(){return shift;}
    View animate(){return this;}
    View translationY(float value){target=value; return this;}
    View setDuration(long ms){assert ms>0; return this;}
    View setInterpolator(DecelerateInterpolator interpolator){return this;}
    View withEndAction(Runnable r){end=r; return this;}
    void start(){assert !animating && end!=null; animating=true;}
    void cancel(){animating=false; end=null;}
    void finish(){
        if(!animating)return;
        Runnable action=end; cancel(); shift=target; action.run();
    }
}
class ViewGroup extends View {
    final List<View> children=new ArrayList<>();
    <T extends View> T add(T v,int x,int y,int width,int height){
        v.left=x; v.top=y; v.w=width; v.h=height; children.add(v); return v;
    }
    int getChildCount(){return children.size();}
    View getChildAt(int i){return children.get(i);}
}
class Button extends View {}
class ImageButton extends View {}
class AbsSeekBar extends View {}
class AccessibilityManager {
    boolean exploration;
    boolean isTouchExplorationEnabled(){return exploration;}
}
class Dialog {
    final List<Integer> events=new ArrayList<>();
    AccessibilityManager access=new AccessibilityManager();
    boolean handles=true,showing=true,pressed;
    int dismissals,taps;
    Dialog getContext(){return this;}
    AccessibilityManager getSystemService(Class<AccessibilityManager> type){return access;}
    boolean dispatchTouchEvent(MotionEvent event){
        events.add(event.action);
        if(event.action==ACTION_DOWN) pressed=handles;
        if(event.action==ACTION_CANCEL) pressed=false;
        if(event.action==ACTION_MOVE && Math.abs(event.y-QuickWidgets.Y-190)>8) pressed=false;
        if(event.action==ACTION_UP){if(pressed)taps++; pressed=false;}
        return handles;
    }
    void dismiss(){dismissals++; showing=false;}
    boolean isShowing(){return showing;}
    protected void onStop(){}
    Dialog getApplication(){return this;}
    void unregisterActivityLifecycleCallbacks(Object o){}
}
public class QuickWidgets extends Dialog {
    static final int X=23,Y=117;
    static class Popup {
        boolean active;
        int h=Y+640;
        boolean editing(){return active;}
        int getHeight(){return h;}
    }
    final Popup popup=new Popup();
    final WidgetPull pull=new WidgetPull(8,1);
    final int[] origin=new int[2];
    final ViewGroup sheet=new ViewGroup().add(new ViewGroup(),X,Y,360,640);
    final ViewGroup header=sheet.add(new ViewGroup(),0,20,360,64);
    final WidgetScroll outer=sheet.add(new WidgetScroll(),0,90,360,500);
    final ViewGroup page=outer.add(new ViewGroup(),8,0,344,1250);
    final ViewGroup nested=page.add(new ViewGroup(),65,42,115,168);
    final ViewGroup sibling=page.add(new ViewGroup(),210,42,115,168);
    final Dialog owner=this;
    Dialog prompt;
    boolean captured,settling,editing;
    int picking=-1;
    VelocityTracker velocity;
    void stopHost(){}
    QuickWidgets(){
        sheet.add(new View(),145,8,70,4);
        header.add(new View(),10,4,195,55);
        header.add(new Button(),225,8,68,48);
        header.add(new ImageButton(),303,8,48,48);
        page.add(new AbsSeekBar(),25,240,260,40);
        nested.add(new View(),0,0,115,150);
        sibling.back=true;
        outer.forward=nested.forward=true;
    }
    static final class WidgetScroll extends ViewGroup {
''' + hit_test + '''
    }
''' + methods + '''
    boolean send(int action,int x,int y){return send(action,x,y,1,0);}
    boolean send(int action,int x,int y,int fingers,float speed){
        MotionEvent e=new MotionEvent(action,X+x,Y+y,fingers,speed);
        boolean result=dispatchTouchEvent(e);
        assert e.action==action && MotionEvent.copies==0;
        return result;
    }
    void idle(){
        assert velocity==null && !captured && !settling && !sheet.animating;
        assert VelocityTracker.live==0 && pull.distance()==0;
        assert !showing || sheet.shift==0 : "stale translation "+sheet.shift;
    }
    void checkEnd(boolean close,int cancels){
        if(settling){
            assert ValueAnimator.enabled && showing && sheet.animating;
            assert sheet.target==(close?popup.h-Y:0);
            int size=events.size();
            assert send(ACTION_DOWN,123,55);
            assert size==events.size() && velocity==null;
            sheet.finish();
        }
        assert showing!=close && dismissals==(close?1:0);
        assert Collections.frequency(events,ACTION_CANCEL)==cancels : events;
        idle();
    }
    void blocked(int x,int y){
        send(ACTION_DOWN,x,y);
        assert velocity==null : x+","+y;
        // A drag reaching the top must not switch owners on a later MOVE.
        outer.scrollY=0; nested.back=false; sibling.back=false;
        send(ACTION_MOVE,x,y+200);
        send(ACTION_UP,x,y+210,1,3000);
        assert events.equals(Arrays.asList(ACTION_DOWN,ACTION_MOVE,ACTION_UP)) : events;
        checkEnd(false,0);
    }
    void drag(int x,int y,int dy,float speed,boolean close){
        assert send(ACTION_DOWN,x,y);
        assert velocity!=null && !captured;
        assert send(ACTION_MOVE,x,y+dy);
        assert captured && sheet.shift==Math.min(dy-8,640);
        assert send(ACTION_MOVE,x+1,y+dy+1);
        assert send(ACTION_UP,x+1,y+dy,1,speed);
        assert events.equals(Arrays.asList(ACTION_DOWN,ACTION_CANCEL)) && taps==0 : events;
        checkEnd(close,1);
    }
    static void hitTesting(){
        QuickWidgets q=new QuickWidgets(); q.outer.scrollY=60; q.blocked(130,190);
        q=new QuickWidgets(); q.nested.back=true; q.blocked(130,190);
        q=new QuickWidgets(); q.blocked(242,190); // scrolled sibling
        q=new QuickWidgets(); q.outer.scrollY=250; q.nested.back=true; q.handles=false;
        q.drag(80,40,150,0,true); // blank header still tracks
        q=new QuickWidgets(); q.outer.scrollY=250; q.drag(170,10,145,0,true);
        q=new QuickWidgets(); q.page.scrollX=70; q.nested.back=true;
        q.blocked(26,190); // ancestor horizontal offset
        q=new QuickWidgets(); q.nested.shift=95; q.nested.back=true;
        q.drag(130,190,135,0,true); // transformed child now below DOWN
        q=new QuickWidgets(); q.page.add(new Button(),70,45,90,120).visibility=8;
        q.drag(130,190,142,0,true); // hidden control does not obstruct
        q=new QuickWidgets(); q.page.add(new Button(),70,45,90,120); q.blocked(130,190);
        for(int[] xy:new int[][]{{250,43},{328,43},{85,350},{-1,35},{360,10},{25,-1},{21,640}})
            new QuickWidgets().blocked(xy[0],xy[1]);
        q=new QuickWidgets(); q.access.exploration=true; q.blocked(130,190);
        q=new QuickWidgets(); q.access=null; q.drag(130,190,170,0,true);
        q=new QuickWidgets(); q.editing=true; q.blocked(130,190);
        q=new QuickWidgets(); q.popup.active=true; q.blocked(80,40);
        q=new QuickWidgets(); q.popup.h+=320; q.drag(130,190,145,0,true);
        q=new QuickWidgets(); q.picking=0; q.blocked(80,40);
    }
    static void passthrough(){
        for(int[] start:new int[][]{{130,190},{250,43},{328,43},{85,350}}){
            QuickWidgets q=new QuickWidgets();
            q.send(ACTION_DOWN,start[0],start[1]);
            q.send(ACTION_UP,start[0]+1,start[1]+3,1,2000);
            assert q.taps==1;
            q.checkEnd(false,0);
        }
        for(int[] first:new int[][]{{88,191},{130,151},{184,225}}){
            QuickWidgets q=new QuickWidgets();
            q.send(ACTION_DOWN,130,190);
            q.send(ACTION_MOVE,first[0],first[1]);
            q.send(ACTION_MOVE,130,480); q.send(ACTION_UP,130,490);
            assert q.events.equals(Arrays.asList(0,2,2,1));
            q.checkEnd(false,0);
        }
        QuickWidgets q=new QuickWidgets();
        q.send(ACTION_DOWN,130,190); q.send(ACTION_MOVE,131,195); q.send(ACTION_UP,130,192);
        assert q.taps==1; q.checkEnd(false,0);
    }
    static void interruptions(){
        for(boolean captured:new boolean[]{false,true})for(int kind=0;kind<4;kind++){
            QuickWidgets q=new QuickWidgets();
            q.send(ACTION_DOWN,130,190);
            if(captured)q.send(ACTION_MOVE,130,370);
            if(kind==0)q.send(ACTION_CANCEL,130,380);
            if(kind==1){
                q.send(ACTION_POINTER_DOWN,130,380,2,0);
                q.send(ACTION_POINTER_UP,130,380,2,0);
                q.send(ACTION_MOVE,130,430); q.send(ACTION_UP,130,470);
            }
            if(kind>=2){
                q.editing=kind==2; q.picking=kind==3?0:-1;
                q.send(ACTION_MOVE,130,450);
                q.send(ACTION_UP,130,490);
            }
            q.checkEnd(false,captured||kind==0?1:0);
            q.editing=false; q.picking=-1; q.events.clear(); q.taps=0;
            q.drag(130,190,136,0,true);
        }
        QuickWidgets q=new QuickWidgets();
        q.send(ACTION_DOWN,130,190); q.send(ACTION_MOVE,130,420);
        q.send(ACTION_DOWN,80,40); // interrupted stream, no terminal event
        assert q.sheet.shift==0 && !q.captured && q.velocity!=null;
        q.send(ACTION_UP,80,40); q.checkEnd(false,1);
        q=new QuickWidgets(); q.send(ACTION_DOWN,130,190); q.send(ACTION_MOVE,130,270);
        q.onStop(); q.idle();
        if(ValueAnimator.enabled){
            q=new QuickWidgets();
            q.send(ACTION_DOWN,130,190); q.send(ACTION_UP,130,350);
            assert q.settling; q.onStop(); q.sheet.finish(); q.checkEnd(false,1);
        }
    }
    public static void main(String[] args){
        for(boolean animations:new boolean[]{true,false}){
            ValueAnimator.enabled=animations;
            hitTesting(); passthrough(); interruptions();
            new QuickWidgets().drag(130,190,127,0,false);
            new QuickWidgets().drag(130,190,128,0,true);
            new QuickWidgets().drag(130,190,32,950,true);
            new QuickWidgets().drag(130,190,31,2900,false);
            new QuickWidgets().drag(130,190,180,-1400,false);
            new QuickWidgets().drag(130,190,800,0,true);
            QuickWidgets q=new QuickWidgets();
            q.send(ACTION_DOWN,130,190); q.send(ACTION_MOVE,130,430);
            q.send(ACTION_UP,130,175); q.checkEnd(false,1);
        }
        System.out.println("PASS widget pull: nested scroll, header, taps, controls, accessibility, " +
                "interruptions, one child CANCEL, cleanup, dismissal and bounce with/without animation");
    }
}
'''

with TemporaryDirectory() as out:
    file = Path(out, 'QuickWidgets.java')
    file.write_text(harness, encoding='utf-8')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', out, file, source / 'WidgetPull.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.QuickWidgets'], check=True)
