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
        state=DoubleTapGesture.touch(this,e,state);
        boolean consumed=state!=null && state.consumed();
        assert !consumed || action==ACTION_UP;
        return consumed;
    }
    void cancel(){if(state!=null)state.cancel();state=null;}
    @Override public boolean performClick(){cancel();return super.performClick();}
    void tap(boolean handled){
        event(ACTION_DOWN); advance(40);
        assert event(ACTION_UP)==handled;
        if(!handled)performClick(); // TextView's normal click path
    }
    void check(int single,int action){
        advance(1000);
        assert clicks==single && runs==action && queued==null : clicks+"/"+runs;
    }
    public static void main(String[] args){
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
        System.out.println("DoubleTapGesture OK: immediate bypass, timing, fallback, recycle, cancellation and accessibility");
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
    for name in ('touch', 'consumed', 'cancel', 'run'):
        assert 'app.lawnchair.personal.DoubleTapGesture.' + name + ':(' in helper
    print('BubbleTextView touch and cancellation hooks verified in DEX 7 and 25')


with tempfile.TemporaryDirectory() as folder:
    tmp = Path(folder)
    framework(tmp)
    (tmp / 'Probe.java').write_text(probe)
    subprocess.run(['javac', '-d', tmp, source / 'DoubleTapGesture.java', *tmp.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Probe'], check=True)
    if len(sys.argv) > 1:
        with zipfile.ZipFile(sys.argv[1]) as apk:
            check_dex(tmp, apk)
