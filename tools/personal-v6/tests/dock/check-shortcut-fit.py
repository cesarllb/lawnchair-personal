"""Verify the painted QuickBar, including its end caps, against the real preset plates."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

kit = Path(__file__).resolve().parents[2]
src = kit / "dock/java/app/lawnchair/personal"
metrics = kit.parents[1] / "lawnchair/src/app/lawnchair/personal/DockMetrics.java"

with TemporaryDirectory(prefix="dock-fit-") as folder:
    tmp = Path(folder)
    (tmp / "PreferenceAdapter.java").write_text("""
package app.lawnchair.preferences;
public interface PreferenceAdapter<T> {
    interface State<T> { T getValue(); }
    State<T> getState();
    void onChange(T value);
}
""")
    (tmp / "Rect.java").write_text("""
package android.graphics;
public class Rect { public int left, right, top, bottom; }
""")
    (tmp / "View.java").write_text("""
package android.view;
public class View {
    public View parent;
    public int l, t, r, b, padding;
    private int mw,mh;
    public View getParent(){return parent;}
    public int getWidth(){return r-l;}
    public int getHeight(){return b-t;}
    public int getPaddingBottom(){return padding;}
    public int getMeasuredWidth(){return mw;}
    public int getMeasuredHeight(){return mh;}
    public void measure(int w, int h){mw=w;mh=h;}
    public void layout(int x,int y,int right,int bottom){l=x;t=y;r=right;b=bottom;}
    public static class MeasureSpec {
        public static final int EXACTLY=1<<30;
        public static int makeMeasureSpec(int size,int mode){assert mode==EXACTLY;return size;}
    }
}
""")
    (tmp / "TestShortcutFit.java").write_text("""
package app.lawnchair.personal;

import android.graphics.Rect;
import android.view.View;
import app.lawnchair.personal.DockLayout.Preset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

class QuickBar extends View {
    boolean stacked;
    boolean stacked(int width,int touch){stacked=true;return false;}
}

public class TestShortcutFit {
    static final double EPS=.01; // physical pixels, only for float rounding
    static int profiles;

    // Test the actual circular quadrants, not just the bounding boxes.
    static boolean inside(DockShape p, double x, double y) {
        double side=Math.min(x-p.left,p.right-x);
        if(side < -EPS || y < p.top-EPS || y > p.bottom+EPS) return false;
        double offset=y-p.top, radius=p.topRadius;
        if(offset>=radius){offset=p.bottom-y;radius=p.bottomRadius;}
        if(offset>=radius || side>=radius) return true;
        return Math.hypot(radius-side,radius-offset)<=radius+EPS;
    }

    static void checkPill(DockShape p, View bar, float density, String profile) {
        double r=Math.min(20f*density,Math.min(bar.getWidth(),bar.getHeight())*.5);
        assert r==DockShape.shortcutRadius(density,bar.getWidth(),bar.getHeight());
        double cy=(bar.b+bar.t)*.5;
        for(int angle=-90;angle<=90;angle++){
            double a=Math.toRadians(angle), dx=r*(1-Math.cos(a)), y=cy+r*Math.sin(a);
            assert inside(p,bar.l+dx,y) && inside(p,bar.r-dx,y)
                    : profile+" at "+angle+" degrees, bar="+bar.l+","+bar.t+".."+bar.r+","+bar.b
                    +" plate="+p.left+","+p.top+".."+p.right+","+p.bottom
                    +" radii="+p.topRadius+","+p.bottomRadius;
        }
        // The horizontal edges join the endpoints inside a convex shape.
        assert inside(p,(bar.r+bar.l)*.5,cy-r) && inside(p,(bar.r+bar.l)*.5,cy+r) : profile;
    }

    // Profiles are screen width, native lateral spacing, left/right system insets and bottom nav.
    static void check(float d,int rows,boolean labels,int[] profile) {
        int width=Math.round(profile[0]*d), side=Math.round(profile[1]*d);
        Rect nav=new Rect();
        nav.left=Math.round(profile[2]*d);nav.right=Math.round(profile[3]*d);
        nav.bottom=Math.round(profile[4]*d);
        int touch=Math.round(48*d), end=width-nav.right;
        int cell=DockMetrics.row(Math.round(48*d),Math.round(15*d),labels,touch);
        int icons=rows*cell;
        Set<String> silhouettes=new HashSet<>();
        for(Preset preset:Preset.values()){
            DockLayout layout=preset.layout(d);
            QuickGeometry slot=new QuickGeometry(nav,touch,layout.space);
            View host=new View();
            QuickBar bar=new QuickBar();
            bar.parent=host;
            int height=DockMetrics.height(cell,rows,slot.bottom(),slot.height,touch);
            host.layout(0,0,width,height);
            host.padding=height-icons;
            int minSide=Math.round(touch*(20f/48));
            int iconLeft=nav.left+side,iconRight=end-side;
            int nativeLeft=(width-(iconRight-iconLeft))/2;
            slot.layout(bar,nativeLeft,nativeLeft+iconRight-iconLeft);
            String description=preset+" "+Arrays.toString(profile)+" d="+d+" rows="+rows+" labels="+labels;
            assert bar.stacked && bar.getHeight()==touch && bar.t==icons+Math.round(touch/12f) : description;
            assert bar.getWidth()==Math.min(iconRight-iconLeft,end-nav.left-2*minSide) : description;
            assert bar.b==height-slot.bottom() && bar.l>=nav.left+minSide && bar.r<=end-minSide : description;
            DockShape box=new DockShape();
            box.update(width,height,d,layout.floating,layout.radius,
                    Math.min(iconLeft,bar.l),0,Math.max(iconRight,bar.r),bar.b,
                    nav.left,0,nav.right,nav.bottom,layout.left,layout.top,layout.right,layout.bottom);
            box.fitShortcuts(d,nav.left,end,height-nav.bottom,bar.l,bar.t,bar.r,bar.b);
            assert box.top>=0 && box.bottom<=height && box.left>=0 && box.right<=width : description;
            assert box.topRadius>=0 && box.bottomRadius>=0
                    && 2*Math.max(box.topRadius,box.bottomRadius)<=box.right-box.left+EPS
                    && box.topRadius+box.bottomRadius<=box.bottom-box.top+EPS : description;
            if(preset==Preset.PANEL){
                assert !layout.floating && box.bottomRadius==0 && box.bottom==height : description;
            }else{
                assert layout.floating && box.left>=nav.left && box.right<=end
                        && box.bottom<=height-nav.bottom && box.bottomRadius>0 : description;
            }
            checkPill(box,bar,d,description);
            String shape=Arrays.toString(new float[]{box.left,box.top,box.right,box.bottom,
                    box.topRadius,box.bottomRadius});
            assert silhouettes.add(shape) : description+" indistinguishable plate "+shape;
            profiles++;
        }
    }

    public static void main(String[] args) {
        for (int touch : new int[]{36,48,72,96,126,144,168,192}) {
            for (int width = touch; width <= 9*touch; width++) {
                int visible = width/touch;
                for (int first = 0; first <= 8; first++) {
                    int sum = 0;
                    for (int pos = first; pos < first+visible; pos++) {
                        int cell = QuickGeometry.slotWidth(width,touch,pos);
                        assert cell>=touch;
                        sum+=cell;
                    }
                    assert sum==width : "partial target at edge";
                }
            }
        }
        assert Preset.CAPSULE.space==1f && Preset.ISLAND.space==1.2f
                && Preset.COMPACT.space==.6f && Preset.PANEL.space==.8f;
        int[][] screens={{360,24,0,0,24},{320,0,0,0,48},{360,12,0,0,0},
                {393,20,0,0,16},{412,32,20,0,24},{412,28,0,32,48},{600,48,0,0,0}};
        for(float d:new float[]{.75f,1f,1.5f,1.625f,2f,2.625f,3f,3.5f,4f})
            for(int rows=1;rows<=3;rows++) for(int[] screen:screens){
                check(d,rows,false,screen);
                check(d,rows,true,screen);
            }
        System.out.println("Shortcut fit OK: "+profiles+" real presets, 1-3 rows, both arcs and navigation edges");
    }
}
""")
    run(["javac", "--release", "8", "-Xlint:-options", "-d", tmp,
         *tmp.glob("*.java"), metrics, src / "QuickGeometry.java", src / "DockShape.java",
         src / "DockLayout.java"], check=True)
    run(["java", "-ea", "-cp", tmp, "app.lawnchair.personal.TestShortcutFit"], check=True)
