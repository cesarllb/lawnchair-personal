"""Exercise DoubleTapGesture with a virtual Android clock. Optional argument: rebuilt APK."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile

source = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal'


def framework(tmp):
    def stub(name, body):
        package, cls = name.rsplit('.', 1)
        (tmp / (cls + '.java')).write_text('package ' + package + ';\n' + body)

    stub('android.os.SystemClock', '''
public class SystemClock {
    public static long now;
    public static long uptimeMillis() { return now; }
}''')
    stub('android.view.accessibility.AccessibilityManager', '''
public class AccessibilityManager {
    public boolean exploration;
    public boolean isTouchExplorationEnabled() { return exploration; }
}''')
    stub('android.content.Context', '''
import android.view.accessibility.AccessibilityManager;
public class Context {
    public final AccessibilityManager manager=new AccessibilityManager();
    public <T> T getSystemService(Class<T> c){return c.cast(manager);}
}''')
    stub('android.view.MotionEvent', '''
public class MotionEvent {
    public static final int ACTION_DOWN=0, ACTION_UP=1, ACTION_MOVE=2, ACTION_CANCEL=3,
            ACTION_POINTER_DOWN=5, TOOL_TYPE_FINGER=1;
    public static final int FLAG_CANCELED=32;
    public int action,x=15,y=18,count=1,tool=1,flags;
    public long down;
    public int getActionMasked(){return action;}
    public int getFlags(){return flags;}
    public long getEventTime(){return android.os.SystemClock.now;}
    public long getDownTime(){return down;}
    public int getPointerCount(){return count;}
    public int getToolType(int i){return tool;}
    public float getX(){return x;}
    public float getY(){return y;}
    public static MotionEvent obtain(long down,long now,int action,float x,float y,int flags){
        MotionEvent e=new MotionEvent();
        e.down=down;e.action=action;e.x=(int)x;e.y=(int)y;e.flags=flags;return e;
    }
}''')
    stub('android.view.HapticFeedbackConstants', '''
public class HapticFeedbackConstants { public static final int LONG_PRESS=0; }''')
    stub('android.view.ViewParent', '''
public class ViewParent {
    public boolean reserved;
    public void requestDisallowInterceptTouchEvent(boolean hold){
        assert reserved!=hold;reserved=hold;
    }
}''')
    stub('android.view.ViewConfiguration', '''
public class ViewConfiguration {
    public static ViewConfiguration get(android.content.Context c){return new ViewConfiguration();}
    public static int getDoubleTapTimeout(){return 300;}
    public static int getLongPressTimeout(){return 500;}
    public int getScaledTouchSlop(){return 8;}
    public int getScaledDoubleTapSlop(){return 48;}
}''')
    stub('android.view.View', '''
import static android.os.SystemClock.now;
public class View {
    public boolean visible=true, focused=true, attached=true, enabled=true, clickable=true;
    public String app="music";
    public boolean configured=true, available=true, allowPost=true;
    public int clicks,runs;
    public boolean hold, canShow=true, longClickable=true;
    public int shows,hides,haptics,menus,choices;
    public boolean post(Runnable r){return postDelayed(r,0);}
    public final ViewParent parent=new ViewParent();
    public ViewParent getParent(){return parent;}
    public boolean isLongClickable(){return longClickable;}
    public boolean performHapticFeedback(int type){haptics++;return true;}
    public boolean performLongClick(){
        assert !parent.reserved && shows==hides;
        menus++;return true;
    }
    public Object tag=new Object();
    public android.content.Context context=new android.content.Context();
    public boolean isAttachedToWindow(){return attached;}
    public boolean isShown(){return visible;}
    public boolean isClickable(){return clickable;}
    public boolean isEnabled(){return enabled;}
    public boolean hasOnClickListeners(){return clickable;}
    public boolean hasWindowFocus(){return focused;}
    public Object getTag(){return tag;}
    public android.content.Context getContext(){return context;}
    public Runnable queued;
    long due;
    public boolean postDelayed(Runnable task,long delay){
        assert queued==null && delay>=0;
        if(!allowPost)return false;
        queued=task; due=now+delay; return true;
    }
    public boolean removeCallbacks(Runnable task){assert queued==task;queued=null;return true;}
    public void advance(int ms){
        now+=ms;
        if(queued!=null && due<=now){
            Runnable r=queued; queued=null; r.run();
            assert queued==null;
        }
    }
    public boolean performClick(){clicks++;return true;}
}''')
    stub('app.lawnchair.personal.HoldPreview', '''
import android.view.View;
final class HoldPreview {
    final View cell;
    final HoldAim aim=new HoldAim(true);
    HoldPreview(View v){cell=v;v.shows++;}
    boolean move(android.view.MotionEvent e,float x,float y,int slop){
        return aim.move(e.x-x,e.y-y,slop,e.y<0?e.x/50:-1);
    }
    Runnable release(android.view.MotionEvent e){
        if(!aim.release(e.y<0?e.x/50:-1))return null;
        return () -> {
            assert cell.shows==cell.hides && !cell.parent.reserved;
            cell.choices++;
        };
    }
    static boolean enabled(View v,String key){return v.hold;}
    static HoldPreview show(View v,String key){
        assert key.equals(v.app) && v.shows==v.hides;
        return enabled(v,key)&&v.canShow ? new HoldPreview(v) : null;
    }
    void hide(){
        assert cell.hides<cell.shows;
        cell.hides++;
    }
}''')
    stub('app.lawnchair.personal.AppDoubleTap', '''
import android.view.View;
public class AppDoubleTap {
    public static String key(View cell){return cell.app;}
    public static boolean enabled(View cell,String key){return cell.configured;}
    public static boolean run(View cell,String key){
        assert key.equals(cell.app);
        cell.runs++;
        return cell.available;
    }
}''')


probe = '''
package app.lawnchair.personal;
import android.view.*;
import static android.view.MotionEvent.*;
import static android.os.SystemClock.now;
public class Probe extends View {
    DoubleTapGesture state;
    final MotionEvent e=new MotionEvent();
    boolean event(int action) {
        if(action==ACTION_DOWN)e.down=now;
        e.action=action;
        boolean showing=shows>hides;
        state=DoubleTapGesture.touch(this,e,state);
        boolean consumed=state!=null && state.consumed();
        assert !consumed || action==ACTION_UP || showing;
        return consumed;
    }
    void cancel(){if(state!=null)state.cancel();state=null;}
    @Override public boolean performClick(){cancel();return super.performClick();}
    @Override public boolean performLongClick(){
        if(state!=null&&state.previewLongPress()){
            assert state.swipeCancel().action==ACTION_CANCEL;
            return true;
        }
        cancel();
        return super.performLongClick();
    }
    static Probe icon(boolean withDouble){
        Probe p=new Probe();p.configured=withDouble;p.hold=true;return p;
    }
    void press(boolean preview){
        assert !event(ACTION_DOWN);
        advance(375); // Launcher helper can fire before the framework timer.
        int opened=shows, oldMenus=menus;
        assert performLongClick();
        assert shows==opened+(preview?1:0) && menus==oldMenus+(preview?0:1);
        assert parent.reserved==preview && shows==haptics;
        assert queued==null;
    }
    void release(){
        assert event(ACTION_UP);
        assert !parent.reserved && shows==hides && queued==null;
    }
    void tap(boolean handled){
        event(ACTION_DOWN); advance(40);
        assert event(ACTION_UP)==handled;
        if(!handled)performClick(); // TextView's normal click path
    }
    void check(int single,int action){
        advance(1000);
        assert clicks==single && runs==action && queued==null : clicks+"/"+runs;
        assert !parent.reserved && shows==hides;
    }
    static void holds(){
        for(boolean both:new boolean[]{false,true}){
            Probe tap=icon(both);
            tap.tap(both); // No delay when preview is the only enabled action.
            tap.check(1,0);
            Probe pair=icon(both);
            pair.tap(both);pair.advance(60);pair.tap(both);
            pair.check(both?0:2,both?1:0);
            for(int gap:new int[]{10,1200,1500,1501}){
                Probe p=icon(both);
                p.press(true);
                assert p.performLongClick() && p.shows==1; // both timers
                p.advance(3000);p.e.x+=7;
                assert !p.event(ACTION_MOVE) && p.hides==0;
                p.release();p.advance(gap);
                p.press(true);p.release();
                p.check(0,0);
            }
            Probe slide=icon(both);
            slide.press(true);
            slide.e.y=-40;
            assert !slide.event(ACTION_MOVE);
            slide.e.x=150; // pass across the row to More, never hand off to drag
            assert !slide.event(ACTION_MOVE) && slide.menus==0;
            assert slide.event(ACTION_UP) && slide.choices==0;
            slide.check(0,0);
            assert slide.choices==1;
            for(int i=0;i<5;i++){
                Probe p=icon(both);
                p.press(true);
                p.e.y=-35;
                if(i!=0)assert !p.event(ACTION_MOVE);
                if(i==1)p.e.y=18; // back onto the icon
                if(i==2)p.e.x+=60; // a different, never highlighted target
                if(i==3)p.tag=new Object();
                if(i==4)p.e.flags=FLAG_CANCELED;
                p.release();p.check(0,0);
                assert p.choices==0;
            }
            Probe side=icon(both);
            side.press(true);side.e.x+=26;
            assert side.event(ACTION_MOVE) && side.menus==1;
            side.check(0,0);
            Probe drag=icon(both);
            drag.press(true);drag.e.y+=9;
            assert drag.event(ACTION_MOVE) && drag.menus==1;
            assert !drag.event(ACTION_MOVE) && !drag.event(ACTION_CANCEL);
            assert drag.menus==1;drag.check(0,0);
            Probe swipe=icon(both);
            assert !swipe.event(ACTION_DOWN);swipe.e.x+=9;
            assert !swipe.event(ACTION_MOVE);
            swipe.performLongClick();
            assert swipe.shows==0 && swipe.menus==1;
            swipe.check(0,0);
            Probe failed=icon(both);
            failed.canShow=false;failed.press(false);failed.check(0,0);
            Probe recycled=icon(both);
            recycled.press(true);recycled.release();recycled.tag=new Object();
            recycled.press(true);recycled.release();recycled.check(0,0);
        }
        Probe second=icon(true);second.tap(true);second.advance(80);
        second.press(true);second.release();second.check(0,0);
        for(int i=0;i<8;i++){
            Probe p=icon(false);
            switch(i){
                case 0:p.app=null;break;
                case 1:p.e.tool=2;break;
                case 2:p.e.tool=3;break;
                case 3:p.context.manager.exploration=true;break;
                case 4:p.focused=false;break;
                case 5:p.longClickable=false;break;
                case 6:p.enabled=false;break;
                case 7:p.hold=false;break;
            }
            p.press(false);p.check(0,0);
        }
        for(int i=0;i<8;i++){
            Probe p=icon(true);p.press(true);
            switch(i){
                case 0:assert p.event(ACTION_CANCEL);break;
                case 1:p.e.count=2;assert p.event(ACTION_POINTER_DOWN);break;
                case 2:p.cancel();break; // detach, reset, focus or pending-input cancellation
                case 3:p.tag=new Object();p.e.x+=20;assert p.event(ACTION_MOVE);break;
                case 4:p.context.manager.exploration=true;assert p.event(ACTION_MOVE);break;
                case 5:p.e.flags=FLAG_CANCELED;p.release();break;
                case 6:p.app="new";p.e.x+=20;assert p.event(ACTION_MOVE);break;
                case 7:p.attached=false;p.release();break;
            }
            assert !p.parent.reserved && p.shows==p.hides && p.menus==0;
            p.context.manager.exploration=false;p.attached=true;p.e.count=1;p.e.flags=0;
            p.press(true);p.release();p.check(0,0);
        }
    }
    public static void main(String[] args){
        for (boolean above:new boolean[]{true,false}) {
            int sign=above?-1:1;
            for (int side:new int[]{1,-1}) {
                HoldAim a=new HoldAim(above);
                assert !a.release(0);
                assert a.move(side*6,sign*3,8,-1) && a.selected()==-1;
                assert a.move(side*22,sign*9,8,-1);
                assert a.move(side*250,sign*65,8,1) && a.selected()==1;
                assert a.release(1) && !a.release(2);
                assert a.move(-side*250,sign*63,8,0) && a.release(0);
                assert a.move(0,0,8,-1) && !a.release(0);
                assert !new HoldAim(above).move(side*26,0,8,-1);
                assert !new HoldAim(above).move(0,-sign*16,8,-1);
            }
        }
        holds();
        for(int i=0;i<9;i++){
            Probe p=new Probe();
            switch(i){
                case 0:p.configured=false;break;
                case 1:p.app=null;break;
                case 2:p.context.manager.exploration=true;break;
                case 3:p.e.tool=2;break;
                case 4:p.e.tool=3;break;
                case 5:p.allowPost=false;break;
                case 6:p.visible=false;break;
                case 7:p.focused=false;break;
                case 8:p.attached=false;break;
            }
            p.tap(false);
            assert p.queued==null && p.clicks==1;
        }
        Probe single=new Probe();
        single.tap(true);single.advance(299);
        assert single.clicks==0 && single.runs==0;
        single.advance(1);single.check(1,0);
        single.tap(true);single.check(2,0);
        for(int gap:new int[]{30,110,270,299}){
            Probe pair=new Probe();
            pair.tap(true); pair.advance(gap);
            pair.e.x+=6;pair.tap(true);
            pair.advance(0);
            assert pair.runs==1;
            pair.check(0,1);
        }
        Probe missing=new Probe();
        missing.available=false;
        missing.tap(true); missing.advance(70); missing.tap(true); missing.check(1,1);
        Probe keyboard=new Probe();
        keyboard.tap(true);keyboard.performClick();keyboard.check(1,0);
        for(int i=0;i<9;i++){
            Probe p=new Probe();
            p.tap(true);
            switch(i){
                case 0:p.cancel();break;
                case 1:p.visible=false;break;
                case 2:p.tag=new Object();break;
                case 3:p.app="another";break;
                case 4:p.attached=false;break;
                case 5:p.context.manager.exploration=true;break;
                case 6:p.focused=false;break;
                case 7:p.enabled=false;break;
                case 8:p.clickable=false;break;
            }
            p.check(0,0);
        }
        for(int i=0;i<5;i++){
            Probe p=new Probe();
            p.tap(true);p.advance(70);p.event(ACTION_DOWN);
            assert p.queued==null;
            switch(i){
                case 0:p.event(ACTION_CANCEL);break;
                case 1:p.e.count=2;p.event(ACTION_POINTER_DOWN);break;
                case 2:p.e.x+=20;p.event(ACTION_MOVE);break;
                case 3:p.advance(500);p.event(ACTION_UP);break;
                case 4:p.cancel();break; // native swipe/long press
            }
            p.check(0,0);
        }
        Probe recycled=new Probe();
        recycled.tap(true);recycled.advance(50);recycled.tag=new Object();
        recycled.tap(true);recycled.check(1,0);
        for(int i=0;i<3;i++){
            Probe p=new Probe();
            p.event(ACTION_DOWN);p.advance(60);
            if(i==0)p.tag=new Object();
            if(i==1)p.app="replacement";
            if(i==2)p.e.flags=FLAG_CANCELED;
            assert p.event(ACTION_UP);
            p.check(0,0);
        }
        Probe far=new Probe();
        far.tap(true);far.advance(60);far.e.y+=60;far.tap(true);far.check(1,0);
        System.out.println("DoubleTapGesture OK: timing, preview, native menu and drag, fallback, recycle, cancellation and accessibility");
    }
}
'''


def check_dex(tmp, apk):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(number):
        path = apk.extract(f'classes{number}.dex', tmp)
        return subprocess.check_output([tool, '-d', path], encoding='utf8', errors='replace')

    native, helper = dump(7), dump(25)

    def method(name, *steps):
        start = native.index('com.android.launcher3.BubbleTextView.' + name + ':(')
        body = native[start:native.index('      catches ', start)]
        for step in steps:
            assert step in body, (name, step)
            body = body.split(step, 1)[1]

    method('onTouchEvent', '.shouldIgnoreTouchDown:', '.handleIconSwipeTouchEvent:',
           '.cancelPersonalTap:', 'DoubleTapGesture;.touch:', 'DoubleTapGesture;.consumed:',
           'MotionEvent;.obtain:', '#int 3 ', '.setAction:', 'TextView;.onTouchEvent:',
           'CheckLongPressHelper;.onTouchEvent:', '.recycle:', 'return ', '.isLongClickable:')
    for name in ('reset', 'performClick', 'performLongClick', 'onCancelPendingInputEvents',
                 'onDetachedFromWindow', 'onWindowFocusChanged', 'onVisibilityAggregated'):
        method(name, '.cancelPersonalTap:')
    method('performLongClick', 'DoubleTapGesture;.previewLongPress:', 'mShouldHandleIconSwipeTouch',
           'DoubleTapGesture;.swipeCancel:', '.handleIconSwipeTouchEvent:', '.recycle:', 'return ',
           '.cancelPersonalTap:', 'TextView;.performLongClick:')
    for name in ('touch', 'consumed', 'cancel', 'run', 'previewLongPress', 'swipeCancel'):
        assert 'app.lawnchair.personal.DoubleTapGesture.' + name + ':(' in helper
    print('BubbleTextView touch and cancellation hooks verified in DEX 7 and 25')


with tempfile.TemporaryDirectory() as folder:
    tmp = Path(folder)
    framework(tmp)
    (tmp / 'Probe.java').write_text(probe)
    subprocess.run(['javac', '-d', tmp, source / 'DoubleTapGesture.java', source / 'HoldAim.java', *tmp.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Probe'], check=True)
    if len(sys.argv) > 1:
        with zipfile.ZipFile(sys.argv[1]) as apk:
            check_dex(tmp, apk)
