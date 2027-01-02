"""Exercise the actual motion listener with a controlled animation clock."""
from pathlib import Path
import subprocess
import tempfile


source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal/FolderMotion.java'
tmp = tempfile.TemporaryDirectory()
root = Path(tmp.name)


def stub(name, body):
    file = root / (name.replace('.', '/') + '.java')
    file.parent.mkdir(parents=True, exist_ok=True)
    package, cls = name.rsplit('.', 1)
    file.write_text(f'package {package}; public class {cls} ' + body)


stub('android.animation.Animator', '{}')
stub('android.animation.AnimatorListenerAdapter', '{public void onAnimationEnd(Animator a){}}')
stub('android.animation.AnimatorSet', '''extends Animator {
    public ValueAnimator clock;
    public AnimatorListenerAdapter listener;
    public void play(ValueAnimator a){clock=a;}
    public void addListener(AnimatorListenerAdapter a){listener=a;}
    public void tick(float t){clock.fraction=t; clock.update.accept(clock);}
    public void finish(){listener.onAnimationEnd(this);}
}''')
stub('android.animation.ValueAnimator', '''{
    public float fraction;
    public long duration;
    java.util.function.Consumer<ValueAnimator> update;
    public static ValueAnimator ofFloat(float a,float b){return new ValueAnimator();}
    public void setDuration(long ms){duration=ms;}
    public void setInterpolator(Object o){}
    public void addUpdateListener(java.util.function.Consumer<ValueAnimator> c){update=c;}
    public float getAnimatedFraction(){return fraction;}
}''')
stub('android.view.animation.PathInterpolator', '{public PathInterpolator(float... xy){}}')
stub('android.graphics.Rect', '''{
    public int left,top,w,h;
    public int width(){return w;} public int height(){return h;}
    public boolean isEmpty(){return w<=0 || h<=0;}
    public float exactCenterX(){return left+w*.5f;}
    public float exactCenterY(){return top+h*.5f;}
}''')
stub('android.view.View', '''{
    public Object parent,params,root;
    public boolean attached=true;
    public float x,y,sx=1,sy=1,px,py,alpha=1;
    public Object getLayoutParams(){return params;}
    public Object getParent(){return parent;}
    public Object getRootView(){return root;}
    public boolean isAttachedToWindow(){return attached;}
    public float getAlpha(){return alpha;} public void setAlpha(float v){alpha=v;}
    public void setScaleX(float v){sx=v;} public void setScaleY(float v){sy=v;}
    public void setPivotX(float v){px=v;} public void setPivotY(float v){py=v;}
    public float getPivotX(){return px;} public float getPivotY(){return py;}
    public void setTranslationX(float v){x=v;} public void setTranslationY(float v){y=v;}
    public float getTranslationX(){return x;} public float getTranslationY(){return y;}
    public int invalidations; public void invalidate(){invalidations++;}
}''')
stub('com.android.launcher3.views.BaseDragLayer', '''{
    public static class LayoutParams { public int x=160,y=430,width=760,height=1040; }
    public float getDescendantRectRelativeToSelf(android.view.View v,android.graphics.Rect r){
        r.left=23;r.top=1501;return .875f;
    }
}''')
stub('com.android.launcher3.folder.FolderIcon', '''extends android.view.View {
    public int entrance,previewFade,count=4,container=-100,w=360,h=340;
    public boolean visible=true,expanded=true,cover;
    public FolderIcon mInfo=this;
    public FolderIcon getContents(){return this;} public int size(){return count;}
    public void getStudioBounds(android.graphics.Rect r){r.left=14;r.top=12;r.w=w;r.h=h;}
    public void setIconVisible(boolean v){visible=v;} public boolean getIconVisible(){return visible;}
    public boolean isExpandedFolder(){return expanded;}
    public boolean hasConfiguredVerticalIconSwipeGesture(){return cover;}
}''')
stub('app.lawnchair.personal.FolderPresentation', '''{
    public static final int RISE=2;
    static int entrance(com.android.launcher3.folder.FolderIcon icon) { return icon.entrance; }
}''')
test = root / 'Check.java'
test.write_text('''import android.animation.AnimatorSet;
import android.view.View;
import app.lawnchair.personal.FolderMotion;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.views.BaseDragLayer;
class Check {
    static void eq(float x,float y){assert Math.abs(x-y)<.001f : x+" vs "+y;}
    public static void main(String[] args) {
        View panel=new View(); FolderIcon icon=new FolderIcon();
        panel.params=new BaseDragLayer.LayoutParams(); panel.parent=new BaseDragLayer();
        panel.px=17;panel.py=19;panel.y=-101;
        FolderMotion motion=new FolderMotion();
        for(int w:new int[]{180,360,540}) for(int h:new int[]{140,340,540})
        for(int frame=0;frame<=20;frame++) {
            icon.w=w;icon.h=h;
            AnimatorSet open=motion.create(panel,icon,122,true);
            open.tick(0);
            eq(540+panel.x,23+(14+w*.5f)*.875f);
            eq(950+panel.y,1501+(12+h*.5f)*.875f);
            eq(panel.sx,panel.sy);
            assert panel.sx*760<=w*.875f+.01f && panel.sy*1040<=h*.875f+.01f;
            open.tick(frame/20f);
            float x=panel.x,y=panel.y,s=panel.sx,a=panel.alpha;
            int fade=icon.previewFade;
            int before=panel.invalidations;
            open.finish(); // End callback is also delivered when cancelling entry.
            assert icon.previewFade==255 && !icon.visible && panel.invalidations==before+1;
            AnimatorSet close=motion.create(panel,icon,0,false);
            close.tick(0);
            eq(x,panel.x);eq(y,panel.y);eq(s,panel.sx);eq(a,panel.alpha);
            assert fade==icon.previewFade;
            for(int j=1;j<=20;j++) {
                close.tick(j/20f);
                assert panel.sx<=s && panel.sy==panel.sx && panel.alpha<=a && icon.previewFade<=fade;
                s=panel.sx;a=panel.alpha;fade=icon.previewFade;
            }
            eq(panel.alpha,0);assert icon.previewFade==0;
            close.finish();
            eq(panel.alpha,1);eq(panel.sx,1);eq(panel.sy,1);eq(panel.x,0);eq(panel.y,-101);
            eq(panel.px,17);eq(panel.py,19);assert icon.visible && icon.previewFade==0;
        }
        icon.expanded=false;
        assert motion.create(panel,icon,0,true)==null;
        assert motion.create(panel,icon,60,true)!=null;
        for (int mode=1; mode<=2; ++mode) {
            icon.entrance=mode;
            AnimatorSet entry=motion.create(panel,icon,0,true);
            entry.tick(0);
            eq(panel.x,0);eq(panel.sx,1);eq(panel.alpha,0);
            eq(panel.y,mode==2 ? .13f*1040 : 0);
            entry.tick(1);entry.finish();
            AnimatorSet exit=motion.create(panel,icon,0,false);
            exit.tick(1);exit.finish();
            eq(panel.y,-101);eq(panel.alpha,1);assert icon.visible && icon.previewFade==0;
        }
        icon.entrance=0;
        icon.cover=true;icon.container=-101;
        assert motion.create(panel,icon,0,true)!=null;
        icon.cover=false;icon.count=30;
        AnimatorSet open=motion.create(panel,icon,0,true);
        open.tick(1);open.finish();
        icon.count=3;icon.attached=false;
        AnimatorSet close=motion.create(panel,icon,0,false);
        close.tick(.60f);eq(panel.x,0);eq(panel.sx,1);
        close.finish();eq(panel.alpha,1);assert icon.visible;
        icon.container=-102;
        assert motion.create(panel,icon,100,true)==null;
        System.out.println("Folder transitions: 189 reversals, native fallback, cover, dock, shelf and detach OK");
    }
}''')
subprocess.run(['javac', '-d', root, *root.rglob('*.java'), source], check=True)
subprocess.run(['java', '-ea', '-cp', root, 'Check'], check=True)
