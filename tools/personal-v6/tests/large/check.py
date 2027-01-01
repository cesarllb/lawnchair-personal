"""Run the large folder grid, panel and badge pass on the JVM."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
source = here.parents[1] / 'folders/java/app/lawnchair/personal'

with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body)

    stub('android.graphics.RectF', '''
public class RectF {
    public float left, top, right, bottom;
    public RectF(float w,float h) { right=w; bottom=h; }
    public void set(RectF r) { left=r.left; top=r.top; right=r.right; bottom=r.bottom; }
    public void inset(float x,float y) { left+=x; top+=y; right-=x; bottom-=y; }
    public float width() { return right-left; }
    public float height() { return bottom-top; }
}''')
    stub('android.graphics.Rect', '''
public class Rect {
    public int x,y;
    public void set(int l,int t,int r,int b) { x=(l+r)/2; y=(t+b)/2; }
}''')
    stub('android.graphics.Paint', '''
public class Paint {
    public static final int ANTI_ALIAS_FLAG=1;
    public enum Style {STROKE}
    public Paint(int flags) {}
    public void setColor(int color) {}
    public void setStyle(Style style) {}
    public void setStrokeWidth(float width) {}
}''')
    stub('android.graphics.Canvas', '''
public class Canvas {
    public int strokes;
    public void drawRoundRect(RectF r,float x,float y,Paint paint) { strokes++; }
}''')
    stub('com.android.launcher3.icons.DotRenderer', '''
import android.graphics.*;
import java.util.*;
public class DotRenderer {
    public static class DrawParams {
        public int dotColor;
        public boolean leftAlign;
        public float scale;
        public Rect iconBounds = new Rect();
    }
    public final List<Integer> values = new ArrayList<>();
    public final List<Integer> x = new ArrayList<>();
    public void draw(Canvas canvas,DrawParams dot,int count) {
        assert dot.scale > 0 && dot.dotColor == 0xffed572d;
        values.add(count);
        x.add(dot.iconBounds.x);
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-sourcepath', out, '-d', out,
         str(source / 'LargeFolderGrid.java'), str(source / 'LargeFolderPanel.java'),
         str(here / 'CheckLarge.java')], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckLarge'], check=True)
