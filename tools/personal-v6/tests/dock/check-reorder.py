"""Replay touches on QuickReorder itself. Android doubles only record view state."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory


source = Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal'


def stub(name, body='', base=''):
    package, cls = name.rsplit('.', 1)
    (root / (cls + '.java')).write_text(f'package {package}; public class {cls} {base} {{\n{body}\n}}')


def framework():
    stub('android.content.Context')
    stub('android.os.Bundle')
    stub('android.graphics.drawable.Drawable', 'public int color;')
    stub('android.graphics.drawable.GradientDrawable', base='extends Drawable')
    stub('android.animation.ValueAnimator', '''
        public static boolean enabled;
        public static boolean areAnimatorsEnabled() { return enabled; }
    ''')
    stub('android.view.HapticFeedbackConstants', 'public static int VIRTUAL_KEY=1;')
    stub('android.view.ViewConfiguration', '''
        public static ViewConfiguration get(android.content.Context c) { return new ViewConfiguration(); }
        public int getScaledTouchSlop() { return 8; }
    ''')
    stub('android.view.KeyEvent', '''
        public static final int ACTION_DOWN=0, KEYCODE_DPAD_LEFT=21, KEYCODE_DPAD_RIGHT=22;
        public int getAction() { return ACTION_DOWN; }
        public boolean isCtrlPressed() { return true; }
    ''')
    stub('android.view.MotionEvent', '''
        public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,
                ACTION_POINTER_DOWN=5,ACTION_POINTER_UP=6;
        final int action, id, count;
        final float x, y;
        public MotionEvent(int action,float x,float y,int id,int count) {
            this.action=action; this.x=x; this.y=y; this.id=id; this.count=count;
        }
        public int getActionMasked(){return action;}
        public int getPointerCount(){return count;}
        public int getPointerId(int i){return id+i;}
        public float getX(){return x;}
        public float getY(){return y;}
    ''')
    stub('android.view.accessibility.AccessibilityNodeInfo', '''
        public static final int ACTION_SCROLL_BACKWARD=8192,ACTION_SCROLL_FORWARD=4096;
        public static class AccessibilityAction {
            public AccessibilityAction(int id,String label){}
        }
        public void addAction(AccessibilityAction a){}
    ''')
    stub('android.view.View', '''
        public static final int LAYOUT_DIRECTION_RTL=1,VISIBLE=0,GONE=8;
        public static class MeasureSpec {
            public static final int EXACTLY=1<<30, UNSPECIFIED=0;
            public static int getSize(int spec){return spec & 0x3fffffff;}
            public static int getMode(int spec){return spec & 0xc0000000;}
            public static int makeMeasureSpec(int size,int mode){return size|mode;}
        }
        public static class AccessibilityDelegate {
            public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo n){}
            public boolean performAccessibilityAction(View v,int id,android.os.Bundle b){return false;}
        }
        public interface OnKeyListener { boolean onKey(View v,int id,KeyEvent key); }
        public AccessibilityDelegate delegate;
        public OnKeyListener key;
        public int l,t,r,b,w,h,rtl,visibility,clicks;
        public float x,y,z,sx=1,sy=1,alpha=1;
        public boolean pressed,blocked,focused,selected;
        public boolean isSelected(){return selected;}
        private android.graphics.drawable.Drawable background=new android.graphics.drawable.Drawable();
        public void setAccessibilityDelegate(AccessibilityDelegate d){delegate=d;}
        public void setOnKeyListener(OnKeyListener k){key=k;}
        public void setBackground(android.graphics.drawable.Drawable d){background=d;}
        public android.graphics.drawable.Drawable getBackground(){return background;}
        public View getParent(){return this;}
        public void requestDisallowInterceptTouchEvent(boolean block){blocked=block;}
        public void requestLayout(){}
        public boolean requestFocus(){focused=true;return true;}
        public boolean isFocused(){return focused;}
        public int getLayoutDirection(){return rtl;}
        public void setVisibility(int v){visibility=v;}
        public void measure(int width,int height){onMeasure(width,height);}
        protected void onMeasure(int width,int height){setMeasuredDimension(MeasureSpec.getSize(width),MeasureSpec.getSize(height));}
        protected void setMeasuredDimension(int width,int height){w=width;h=height;}
        public static int resolveSize(int size,int spec){return size;}
        public void layout(int a,int b,int c,int d){l=a;t=b;r=c;this.b=d;onLayout(true,a,b,c,d);}
        protected void onLayout(boolean changed,int a,int b,int c,int d){}
        public int getLeft(){return l;} public int getTop(){return t;}
        public int getRight(){return r;} public int getBottom(){return b;}
        public int getWidth(){return r-l;} public int getHeight(){return b-t;}
        public void setPressed(boolean p){pressed=p;}
        public boolean performClick(){clicks++;return true;}
        public boolean performHapticFeedback(int what){return true;}
        public void setTranslationX(float n){x=n;} public void setTranslationY(float n){y=n;}
        public void setTranslationZ(float n){z=n;} public void setAlpha(float n){alpha=n;}
        public void setScaleX(float n){sx=n;} public void setScaleY(float n){sy=n;}
        public void onWindowFocusChanged(boolean f){}
        protected void onDetachedFromWindow(){}
        public boolean onTouchEvent(MotionEvent e){return false;}
        public View animate(){return this;}
        public void cancel(){}
        public View translationX(float n){x=n;return this;}
        public View translationY(float n){y=n;return this;}
        public View setDuration(long n){return this;}
        public void start(){}
    ''')
    stub('android.view.ViewGroup', '''
        public static class LayoutParams {
            public static final int WRAP_CONTENT=-2;
            public LayoutParams(int w,int h){}
        }
        public ViewGroup(android.content.Context c){}
        final java.util.List<View> children=new java.util.ArrayList<>();
        public void setClipChildren(boolean b){}
        public void setMotionEventSplittingEnabled(boolean b){}
        public int getChildCount(){return children.size();}
        public View getChildAt(int i){return children.get(i);}
        public void addView(View v,LayoutParams p){children.add(v);}
        public boolean onInterceptTouchEvent(MotionEvent e){return false;}
    ''', 'extends View')
    stub('android.widget.FrameLayout', base='extends android.view.View')
    stub('app.lawnchair.personal.QuickShortcuts', 'static boolean es(android.content.Context c){return true;}')
    stub('app.lawnchair.personal.FolderTheme', '''
        int dp(float d){return Math.round(d);}
        android.graphics.drawable.GradientDrawable box(int color,int radius){
            android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
            d.color=color;return d;
        }
    ''')


probe = '''
package app.lawnchair.personal;
import android.animation.ValueAnimator;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.FrameLayout;
import static android.view.MotionEvent.*;
import static android.view.accessibility.AccessibilityNodeInfo.*;

class Probe {
    final QuickDraft draft=new QuickDraft(key -> null,0);
    int drops;
    final QuickReorder bar=new QuickReorder(new android.content.Context(),new FolderTheme(),(from,to)->{
        drops++;
        draft.select(from);
        draft.moveTo(to);
    });
    final Drawable[] initial=new Drawable[QuickAction.SLOTS];
    Probe(int count,int width,int rtl) {
        draft.resize(count);
        bar.rtl=rtl;
        for(int i=0;i<initial.length;i++) {
            bar.addSlot(new FrameLayout());
            initial[i]=child(i).getBackground();
            child(i).selected=i==0;
        }
        bar.display(count);
        layout(width);
        for(int i=0;i<initial.length;i++) assert child(i).visibility==(i<count?View.VISIBLE:View.GONE);
    }
    void layout(int width) {
        bar.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),0);
        bar.layout(0,0,bar.w,bar.h);
    }
    View child(int i){return bar.getChildAt(i);}
    int x(int i){return (child(i).l+child(i).r)/2;}
    int y(int i){return (child(i).t+child(i).b)/2;}
    boolean event(int action,int x,int y,int id,int count) {
        MotionEvent e=new MotionEvent(action,x,y,id,count);
        assert bar.onInterceptTouchEvent(e);
        return bar.onTouchEvent(e);
    }
    boolean at(int action,int i){return event(action,x(i),y(i),23,1);}
    void restored(){
        assert !bar.blocked;
        for(int i=0;i<initial.length;i++){
            View v=child(i);
            assert !v.pressed && v.x==0 && v.y==0 && v.z==0 && v.sx==1 && v.sy==1 && v.alpha==1;
            assert v.getBackground()==initial[i];
        }
    }
    void tap(int i){
        int before=child(i).clicks;
        assert at(ACTION_DOWN,i) && child(i).pressed;
        assert event(ACTION_MOVE,x(i)+5,y(i)+2,23,1);
        assert at(ACTION_UP,i) && child(i).clicks==before+1;
        assert drops==0;
        restored();
    }
    void drag(int from,int to){
        int id=draft.group(from);
        assert at(ACTION_DOWN,from) && bar.blocked;
        assert at(ACTION_MOVE,to);
        assert drops==0 && draft.group(from)==id && !child(from).pressed;
        assert child(from).getBackground()!=initial[from];
        assert child(from).getBackground().color==(child(from).selected?0xffdacfff:0xff50456f);
        for(int i=0;i<draft.count();i++) if(i!=from){
            View v=child(i),dest=child(QuickGrid.shifted(i,from,to));
            assert v.l+v.x==dest.l && v.t+v.y==dest.t;
        }
        assert at(ACTION_UP,to) && drops==1;
        assert draft.selected()==to && draft.group(to)==id && child(from).clicks==0;
        restored();
    }
    void interrupt(int reason){
        String order=draft.order();
        assert at(ACTION_DOWN,1) && at(ACTION_MOVE,6);
        switch(reason){
            case 0: at(ACTION_CANCEL,6); break;
            case 1: event(ACTION_POINTER_DOWN,x(6),y(6),23,2); break;
            case 2: event(ACTION_MOVE,x(6),y(6),23,2); break;
            case 3: event(ACTION_MOVE,x(6),y(6),29,1); break;
            case 4: bar.onWindowFocusChanged(false); break;
            case 5: bar.onDetachedFromWindow(); break;
            case 6: bar.display(5);layout(288);break;
            case 7: layout(390);break;
            case 8: event(ACTION_UP,-12,y(6),23,1);break;
        }
        at(ACTION_UP,2);
        assert drops==0 && draft.order().equals(order) && child(1).clicks==0;
        restored();
        tap(2);
    }
    public static void main(String[] args){
        int drags=0;
        for(int rtl=0;rtl<=1;rtl++) for(boolean animate:new boolean[]{false,true}){
            ValueAnimator.enabled=animate;
            for(int width:new int[]{228,416}) for(int n=1;n<=8;n++){
                Probe tap=new Probe(n,width,rtl);
                for(int from=0;from<n;from++){
                    tap.tap(from);
                    for(int to=0;to<n;to++)if(to!=from){
                        new Probe(n,width,rtl).drag(from,to);
                        drags++;
                    }
                }
                if(n==1) {
                    tap.at(ACTION_DOWN,0);tap.event(ACTION_MOVE,tap.x(0)+20,tap.y(0),23,1);
                    tap.at(ACTION_UP,0);
                    assert tap.drops==0 && tap.child(0).clicks==1;
                    tap.restored();
                }
            }
            for(int reason=0;reason<9;reason++)new Probe(8,288,rtl).interrupt(reason);
            Probe keyboard=new Probe(5,290,rtl);
            View first=keyboard.child(0);
            assert !first.delegate.performAccessibilityAction(first,ACTION_SCROLL_BACKWARD,null);
            assert first.delegate.performAccessibilityAction(first,ACTION_SCROLL_FORWARD,null);
            assert keyboard.draft.group(1)==4;
            int key=rtl==0?KeyEvent.KEYCODE_DPAD_LEFT:KeyEvent.KEYCODE_DPAD_RIGHT;
            View next=keyboard.child(1);
            assert next.key.onKey(next,key,new KeyEvent()) && keyboard.draft.group(0)==4;
        }
        System.out.println("QuickReorder OK: "+drags+" drops, taps, cancel, multitouch, detach, resize, RTL and keyboard");
    }
}
'''

with TemporaryDirectory(prefix='reorder-') as tmp:
    root = Path(tmp)
    framework()
    (root / 'Probe.java').write_text(probe)
    files = [source / (name + '.java') for name in ('QuickAction', 'QuickDraft', 'QuickGrid', 'QuickReorder')]
    run(['javac', '-encoding', 'UTF-8', '-d', root, *root.glob('*.java'), *files], check=True)
    run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.Probe'], check=True)
