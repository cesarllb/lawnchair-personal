"""Exercise the real card controller with a deterministic clock and a recording host."""
from pathlib import Path
import subprocess
import tempfile

SOURCE = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal'
STUBS = {
    'android.os.Build': 'public static class VERSION { public static final int SDK_INT = 26; }',
    'android.view.animation.LinearInterpolator': '',
    'android.view.View': '''
        public static final int VISIBLE=0, INVISIBLE=4, GONE=8, LAYOUT_DIRECTION_RTL=1;
        public View parent;
        public int w=400, h=200, visibility=4;
        public int getWidth(){return w;}
        public int getHeight(){return h;}
        public View getParent(){return parent;}
        public int getVisibility(){return visibility;}
    ''',
    'android.view.MotionEvent': '''
        public static final int ACTION_DOWN=0, ACTION_MOVE=2;
        public static int live;
        public int action, pointers=1;
        public float x,y;
        public MotionEvent(int a, float x, float y){action=a;this.x=x;this.y=y;}
        public int getActionMasked(){return action;}
        public int getPointerCount(){return pointers;}
        public float getX(){return x;}
        public static MotionEvent obtain(MotionEvent e){live++;return new MotionEvent(e.action,e.x,e.y);}
        public void recycle(){live--;}
        public void transform(android.graphics.Matrix m){x=m.x+(x-m.x)*m.s;y=m.y+(y-m.y)*m.s;}
    ''',
    'android.appwidget.AppWidgetHostView extends android.view.View': '''
        public int invalidations, dir, window;
        public boolean outline=true;
        public android.view.View base;
        public float density=1;
        public AppWidgetHostView getResources(){return this;}
        public AppWidgetHostView getDisplayMetrics(){return this;}
        public Object getContext(){return this;}
        public void setClipToOutline(boolean v){outline=v;}
        public boolean getClipToOutline(){return outline;}
        public void invalidate(){invalidations++;}
        public boolean isShown(){return true;}
        public int getWindowVisibility(){return window;}
        public int getLayoutDirection(){return dir;}
        public int getChildCount(){return 1;}
        public android.view.View getChildAt(int i){return base;}
        public long getDrawingTime(){return 1;}
    ''',
    'android.animation.ValueAnimator': '''
        public static boolean enabled=true;
        public static ValueAnimator current;
        public interface Tick { void tick(ValueAnimator clock); }
        private Tick listener;
        private float f;
        public long duration;
        public boolean running;
        public static ValueAnimator ofFloat(float... args){return current=new ValueAnimator();}
        public static boolean areAnimatorsEnabled(){return enabled;}
        public void setInterpolator(Object value){}
        public void addUpdateListener(Tick v){listener=v;}
        public float getAnimatedFraction(){return f;}
        public void setDuration(long ms){duration=ms;}
        public boolean isStarted(){return running;}
        public void start(){running=true;tick(0);}
        public void tick(float value){assert running;f=value;listener.tick(this);if(f==1)running=false;}
        public void cancel(){running=false;}
    ''',
    'android.graphics.Matrix': '''
        public float s,x,y;
        public void setScale(float a,float b,float cx,float cy){assert a==b;s=a;x=cx;y=cy;}
    ''',
    'android.graphics.Paint': '''
        public static final int ANTI_ALIAS_FLAG=1;
        public enum Style { STROKE, FILL }
        public Paint(int flags){}
        public void setStyle(Style style){}
        public void setStrokeWidth(float w){}
        public void setColor(int color){}
    ''',
    'android.graphics.Path': '''
        public enum Direction { CW }
        public void rewind(){}
        public void addRoundRect(float l,float t,float r,float b,float x,float y,Direction d){}
    ''',
    'android.graphics.Canvas': '''
        public int depth;
        public float x,angle;
        public int save(){return depth++;}
        public void restoreToCount(int n){depth=n;x=angle=0;}
        public void translate(float x,float y){this.x=x;}
        public void rotate(float a,float x,float y){angle=a;}
        public void scale(float x,float y,float a,float b){}
        public void drawRoundRect(float l,float t,float r,float b,float a,float c,Paint p){}
        public void drawCircle(float x,float y,float r,Paint p){}
        public void drawColor(int color){}
        public void clipPath(Path path){}
        public void clipRect(int a,int b,int c,int d){}
        public void clipOutRect(float a,float b,float c,float d){}
    ''',
    'app.lawnchair.personal.FolderTheme': 'public static boolean isDark(Object c){return false;}',
}

PROBE = """package app.lawnchair.personal;
import android.appwidget.AppWidgetHostView;
import android.view.*;
import android.graphics.Canvas;
import android.animation.ValueAnimator;
import java.util.*;

public final class GestureProbe extends AppWidgetHostView implements StackDeck.Host {
    final Canvas canvas = new Canvas();
    final Map<Integer,View> extra = new LinkedHashMap<>();
    final Set<View> hidden = new HashSet<>();
    StackDeck deck;
    ValueAnimator clock;
    int total, activeCount;
    float x, angle, tapX, tapY;
    View expectedBase;

    GestureProbe(int count) {
        replace();
        for(int i=1; i<count; i++){
            View page=new View();
            page.parent=this;
            extra.put(10+i,page);
        }
        deck=new StackDeck(this,10,10,extra,hidden);
        clock=ValueAnimator.current;
        assert !outline;
    }

    void replace(){
        hidden.clear();
        base=new View();base.parent=this;hidden.add(base);
    }
    public void stackVisible(Canvas c){
        activeCount++;total++;x=c.x;angle=c.angle;
    }
    public void stackHidden(Canvas c,View v,long time){
        assert time==1 && v.getParent()==this && v.getVisibility()==INVISIBLE;
        if(v==expectedBase)expectedBase=null;
        total++;
    }
    public boolean stackTouch(MotionEvent e){tapX=e.x;tapY=e.y;return true;}
    void draw(){
        total=activeCount=0;
        deck.draw(canvas);
        assert total==Math.min(3,1+extra.size());
        assert activeCount==1 && canvas.depth==0;
    }
    void centered(){
        draw();
        assert Math.abs(x)<.001 && Math.abs(angle)<.001 && !clock.running;
    }
    void down(){deck.track(new MotionEvent(0,200,100),200,false,true);}
    void drag(int x){deck.track(new MotionEvent(2,x,100),200,true,true);}
    void test(){
        centered();
        int before=invalidations;
        for(int i=0;i<300;i++)draw();
        assert invalidations==before;
        MotionEvent e=new MotionEvent(0,288,56);
        assert deck.touch(e) && MotionEvent.live==0 && e.x==288 && e.y==56;
        assert Math.abs(tapX-300)<.001 && Math.abs(tapY-50)<.001;
        down();drag(174);draw();assert x<0;
        deck.release();assert clock.running;
        clock.tick(1);centered();
        down();drag(130);
        MotionEvent multi=new MotionEvent(5,130,100);multi.pointers=2;
        deck.track(multi,200,true,false);clock.tick(1);centered();
        down();drag(95);draw();assert x<0;
        deck.turn(true);deck.selected(11);deck.release();
        assert clock.running && clock.duration<330;
        clock.tick(.5f);draw();clock.tick(1);centered();
        replace();
        down();drag(300);expectedBase=base;draw();assert expectedBase==null && x>0;
        deck.turn(false);deck.selected(10);assert clock.running;
        down();centered();
        deck.turn(true);deck.selected(11);assert clock.running && clock.duration==330;
        w=310;deck.layout();centered();
        ValueAnimator.enabled=false;
        down();drag(60);centered();
        deck.turn(true);deck.release();centered();
        ValueAnimator.enabled=true;
        deck.selected(10);w=400;dir=1;deck.layout();
        down();drag(300);draw();assert x>0;
        deck.turn(true);deck.selected(11);assert clock.running;
        deck.stop();centered();
        window=INVISIBLE;deck.turn(false);centered();
        window=VISIBLE;deck.turn(true);assert clock.running;
        deck.dispose();assert outline && !clock.running;
    }
    public static void main(String[] args){
        for(int n:new int[]{2,3,4,8})new GestureProbe(n).test();
        System.out.println("Stack controller OK: live pages, touch coordinates, cancel, reload, RTL, motion settings, resize and cleanup");
    }
}
"""

with tempfile.TemporaryDirectory() as directory:
    root = Path(directory)
    for name, body in STUBS.items():
        package, _, cls = name.partition(' ')[0].rpartition('.')
        file = root / (cls + '.java')
        file.write_text(f'package {package}; public class {name[len(package)+1:]} {{ {body} }}')
    (root / 'GestureProbe.java').write_text(PROBE)
    subprocess.run(['javac', '--release', '8', '-Xlint:-options', '-d', root, SOURCE / 'StackDeck.java',
                    SOURCE / 'StackMotion.java', *root.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.GestureProbe'], check=True)
