"""Exercise the real folder contour and drawing code on a recording JVM canvas."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'

with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body, encoding='utf-8')

    stub('android.view.View', 'public class View {}')
    stub('com.android.launcher3.folder.FolderIcon', '''
public class FolderIcon extends android.view.View {
    public com.android.launcher3.model.data.FolderInfo mInfo;
}''')
    stub('com.android.launcher3.model.data.WorkspaceItemInfo', 'public class WorkspaceItemInfo {}')
    stub('com.android.launcher3.model.data.FolderInfo', '''
import java.util.ArrayList;
public class FolderInfo {
    public int container = -100, spanX = 1, spanY = 1, options;
    public boolean hasOption(int flag) { return (options & flag) != 0; }
    private final ArrayList<Object> contents = new ArrayList<>();
    public ArrayList<Object> getContents() { return contents; }
}''')
    stub('app.lawnchair.studio.Ornament', '''
public enum Ornament { NONE, HALO, FRAME, WAVES, STARS, FLOWERS, GEOMETRY }''')
    stub('app.lawnchair.studio.Decor', '''
public class Decor {
    final Ornament type;
    final int intensity;
    final boolean animate;
    public Decor(Ornament t, int i, boolean a) { type = t; intensity = i; animate = a; }
    public Ornament getType() { return type; }
    public int getColor() { return 0; }
    public int getIntensity() { return intensity; }
    public int getSpacing() { return 35; }
    public boolean getAnimate() { return animate; }
}''')
    stub('android.graphics.RectF', '''
public class RectF {
    public float left, top, right, bottom;
    public void set(float l,float t,float r,float b) { left=l; top=t; right=r; bottom=b; }
    public float width() { return right - left; }
    public float height() { return bottom - top; }
    public float centerX() { return (right + left) / 2; }
    public float centerY() { return (bottom + top) / 2; }
}''')
    stub('android.graphics.Path', '''
public class Path {
    String verbs = "";
    public void rewind() { verbs = ""; }
    public void arcTo(RectF r,float start,float sweep,boolean move) {
        assert r.width() > 0 && sweep > 0 && sweep < 180;
        verbs += "A" + r.width();
    }
    public void moveTo(float x,float y) { verbs += "M"; }
    public void lineTo(float x,float y) { verbs += "L"; }
    public void cubicTo(float a,float b,float c,float d,float x,float y) { verbs += "C"; }
    public void close() { verbs += "Z"; }
}''')
    stub('android.graphics.Paint', '''
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public enum Style { FILL, STROKE }
    public enum Cap { ROUND }
    public enum Join { ROUND }
    public Paint(int flags) {}
    public void setStrokeCap(Cap cap) {}
    public void setStrokeJoin(Join join) {}
    int color, alpha;
    float width;
    Style style;
    public void setColor(int c) { color = c; }
    public void setAlpha(int a) { assert a >= 0 && a <= 255; alpha = a; }
    public void setStyle(Style s) { style = s; }
    public void setStrokeWidth(float w) { assert w > 0 && Float.isFinite(w); width = w; }
    public String toString() {
        return color + "/" + alpha + "/" + style + "/" + (style == Style.FILL ? 0 : width);
    }
}''')
    stub('android.graphics.Canvas', '''
import java.util.*;
public class Canvas {
    public final List<String> log = new ArrayList<>();
    // Simulate drawing on a canvas already saved by the caller.
    public int depth = 3, saves, restores, draws, density = 320;
    public boolean failPath;
    public float rotation, halfWidth, halfHeight, radius;
    public int getDensity() { return density; }
    public int save() { saves++; return depth++; }
    public void restoreToCount(int count) {
        assert count >= 3 && count < depth;
        depth = count;
        restores++;
    }
    private void record(String op, float... args) {
        assert depth > 3;
        for (float v : args) assert Float.isFinite(v);
        log.add(op + Arrays.toString(args));
    }
    public void translate(float x,float y) { record("translate",x,y); }
    public void rotate(float angle) {
        if (depth == 4) rotation += angle;
        record("rotate",angle);
    }
    public void scale(float x,float y) { record("scale",x,y); }
    public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p) {
        if (draws == 0) { halfWidth = r; halfHeight = b; radius = rx; }
        assert l < r && t < b && rx >= 0 && ry >= 0;
        record("rect" + p,l,t,r,b,rx,ry);
        draws++;
    }
    public void drawCircle(float x,float y,float r,Paint p) {
        assert r > 0;
        record("circle" + p,x,y,r);
        draws++;
    }
    public void drawArc(RectF box,float start,float sweep,boolean center,Paint p) {
        record("arc" + p,box.left,box.top,box.right,box.bottom,start,sweep);
        draws++;
    }
    public void drawOval(float l,float t,float r,float b,Paint p) {
        record("oval" + p,l,t,r,b);
        draws++;
    }
    public void drawPath(Path path,Paint p) {
        if (failPath) throw new IllegalStateException("interrupted draw");
        record("path" + path.verbs + p);
        draws++;
    }
}''')
    stub('app.lawnchair.personal.CheckArt', '''
import android.graphics.*;
import app.lawnchair.studio.*;
import com.android.launcher3.model.data.*;
import java.util.*;
import static app.lawnchair.personal.FolderArt.*;
import static app.lawnchair.studio.Ornament.*;

public class CheckArt {
    static void close(double a, double b) {
        assert Math.abs(a - b) < .001 : a + " vs " + b;
    }

    static void shapes() {
        FolderInfo f = new FolderInfo();
        assert shape(null) == CLASSIC && shape(f) == CLASSIC;
        f.options = 0x10 | FolderPattern.RADIAL;
        assert shape(f) == CLASSIC;
        f.getContents().add(new Object());
        f.getContents().add(new WorkspaceItemInfo());
        assert shape(f) == CLASSIC;
        f.getContents().remove(0);
        assert shape(f) == COVER;
        f.container = -101;
        assert shape(f) == DOCK_COVER;
        f.options &= ~0x10;
        assert shape(f) == DOCK;
        f.container = -100;
        for (int w=1; w<=3; w++) for (int h=1; h<=3; h++) {
            f.spanX = w;
            f.spanY = h;
            f.options = 0x10;
            int expected = (w == 1 && h == 1) ? COVER : EXPANDED;
            assert shape(f) == expected;
            f.options |= FolderLook.ONE_UI;
            assert shape(f) == ((w == h && (w == 2 || w == 3)) ? ONE_UI : expected);
        }
        close(rounding(WHEEL), .5);
        f.spanX=f.spanY=2;
        f.getContents().add(new FolderInfo());
        int[] layouts = {FolderPattern.RADIAL,FolderPattern.HONEYCOMB,FolderPattern.HEART,
                FolderPattern.ARC,FolderPattern.DIAMOND,FolderPattern.FEATURE,FolderPattern.STACK};
        int[] styles = {RADIAL,HONEYCOMB,HEART,ARC,DIAMOND,FEATURE,STACK};
        for (int i=0;i<layouts.length;i++) {
            f.options=layouts[i];
            assert shape(f)==styles[i] && (styles[i] & 16)==0;
            close(rounding(styles[i]),i==0?.5f:.215f);
        }
        assert rounding(EXPANDED) < rounding(ONE_UI) && rounding(COVER) < rounding(CLASSIC);
        for (int s : new int[]{CLASSIC,COVER,DOCK,DOCK_COVER}) {
            assert rounding(s) < .5f;
            close(rounding(s | 16), .5);
        }
    }

    static void contour(int w,int h,float r) {
        FolderContour edge = new FolderContour();
        edge.set(w,h,r);
        double perimeter = 2*(w+h-4*r) + 2*Math.PI*r;
        close(edge.quarter*4,perimeter);
        edge.at(0); close(edge.x,0); close(edge.y,-h/2f);
        edge.at(.25f); close(edge.x,w/2f); close(edge.y,0);
        edge.at(.5f); close(edge.x,0); close(edge.y,h/2f);
        edge.at(-.25f); close(edge.x,-w/2f); close(edge.y,0);
        edge.at(edge.corner);
        close(edge.x, w/2f-r+r/Math.sqrt(2));
        close(edge.y,-h/2f+r-r/Math.sqrt(2));
        // Uniform arc-length sampling, including turns and crossing the seam.
        final int n = 2048;
        edge.at(0);
        for (int i=1; i<=n; i++) {
            float lastX = edge.x, lastY = edge.y;
            edge.at((float)i/n);
            close(Math.hypot(edge.x-lastX,edge.y-lastY),perimeter/n);
            double dx = Math.max(Math.abs(edge.x)-w/2f+r,0);
            double dy = Math.max(Math.abs(edge.y)-h/2f+r,0);
            close(Math.hypot(dx,dy),r);
        }
        edge.at(1.25f); close(edge.x,w/2f); close(edge.y,0);
    }

    static Canvas render(int shape, Ornament style, boolean animate, float time, float rotation) {
        Canvas c = new Canvas();
        RectF bounds = new RectF();
        int w = shape == EXPANDED ? 240 : 120;
        bounds.set(8,12,8+w,132);
        draw(c,bounds,shape,0xff998877,new Decor(style,80,animate),time,rotation);
        if (shape>=HONEYCOMB && (shape&16)==0)
            assert c.log.get(1).startsWith("pathMC") : shape;
        assert c.draws > 0 && c.depth == 3 && c.saves == c.restores;
        assert c.log.get(0).equals("translate[" + (8+w/2f) + ", 72.0]");
        assert bounds.left == 8 && bounds.top == 12 && bounds.right == 8+w && bounds.bottom == 132;
        if ((shape & 16) != 0 || shape == WHEEL) close(c.radius,c.halfWidth);
        if (shape == WHEEL) assert c.halfWidth < 60;
        if (shape == EXPANDED) close(c.halfWidth-c.halfHeight,60);
        return c;
    }

    static void guards() {
        Canvas c = new Canvas();
        RectF bounds = new RectF();
        bounds.set(8,12,128,132);
        Decor valid = new Decor(STARS,100,true);
        for (Decor d : new Decor[]{null,new Decor(NONE,100,true),new Decor(HALO,0,true),
                new Decor(FRAME,-1,false)}) draw(c,bounds,WHEEL,0,d,1,1);
        draw(c,null,WHEEL,0,valid,1,1);
        bounds.set(0,0,1,90);
        draw(c,bounds,CLASSIC,0,valid,1,1);
        bounds.set(0,0,90,1);
        draw(c,bounds,CLASSIC,0,valid,1,1);
        assert c.saves == 0 && c.log.isEmpty();
        bounds.set(8,12,128,132);
        c.failPath = true;
        try {
            draw(c,bounds,WHEEL,0,valid,1,1);
            throw new AssertionError("Expected test canvas failure");
        } catch (IllegalStateException expected) {
            assert c.depth == 3 && c.saves > 1;
        }
    }

    public static void main(String[] args) {
        shapes();
        FolderTriangle path = new FolderTriangle();
        path.at(0, 1);
        close(path.x, 0); close(path.y, -.5);
        for (int i=1; i<=2048; ++i) {
            float x = path.x, y = path.y;
            path.at(i / 2048f, 1);
            double delta = Math.hypot(path.x - x, path.y - y);
            assert delta > .0015 && delta < .0019 : delta;
            assert Math.abs(path.x) <= .50001 && Math.abs(path.y) <= .50001;
        }
        contour(96,288,16);
        contour(288,96,16);
        contour(192,192,96);
        guards();
        for (int s : new int[]{CLASSIC,COVER,EXPANDED,ONE_UI,DOCK,WHEEL,DOCK_COVER,HERO,TRIANGLE,CIRCLE,CAPSULE,
                RADIAL,HONEYCOMB,HEART,ARC,DIAMOND,FEATURE,STACK,
                CLASSIC|16,COVER|16,DOCK|16,DOCK_COVER|16}) {
            Set<List<String>> styles = new HashSet<>();
            for (Ornament style : Ornament.values()) {
                if (style == NONE) continue;
                Canvas a = render(s,style,false,0,0);
                Canvas b = render(s,style,false,4.25f,1.5f);
                assert a.log.equals(b.log) && b.rotation == 0 : style;
                assert styles.add(a.log) : "Duplicate artwork " + style;
                Canvas moving = render(s,style,true,1.3f,(float)-Math.PI/2);
                close(moving.rotation,s == WHEEL ? -90 : 0);
                assert !moving.log.equals(a.log) : "No motion " + style;
            }
        }
        System.out.println("Folder artwork: shapes, contours, guards, 6 styles, rotation and canvas state OK");
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-d', out,
         *Path(out).rglob('*.java'), source / 'FolderLook.java', source / 'FolderArt.java',
         source / 'FolderContour.java', source / 'FolderTriangle.java', source / 'FolderPattern.java',
         source / 'FolderSilhouette.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckArt'], check=True)
