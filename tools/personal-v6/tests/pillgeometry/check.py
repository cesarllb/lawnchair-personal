"""Exercise the shared PillSlot with a small JVM view hierarchy."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
slot = here.parents[3] / 'lawnchair/src/app/lawnchair/personal/PillSlot.java'

with TemporaryDirectory() as tmp:
    def stub(name, source):
        path = Path(tmp, *name.split('.')).with_suffix('.java')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + source)

    stub('android.graphics.Rect', '''
public class Rect {
    public int left, top, right, bottom;
    public Rect(int l, int t, int r, int b) { left=l; top=t; right=r; bottom=b; }
}''')
    stub('android.view.View', '''
import android.graphics.Rect;
public class View {
    public static class MeasureSpec {
        public static final int EXACTLY=1<<30, AT_MOST=2<<30;
        public static int makeMeasureSpec(int size,int mode) { return size | mode; }
        public static int getSize(int spec) { return spec & 0x3fffffff; }
    }
    public Rect padding;
    public View parent;
    public int left,top,width,height,measuredWidth,measuredHeight;
    public float density=3;
    public View getParent() { return parent; }
    public View getResources() { return this; }
    public View getDisplayMetrics() { return this; }
    public int getLeft() { return left; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getMeasuredWidth() { return measuredWidth; }
    public int getMeasuredHeight() { return measuredHeight; }
    public int getPaddingTop() { return padding.top; }
    public int getPaddingBottom() { return padding.bottom; }
    public void measure(int w, int h) {
        measuredWidth=MeasureSpec.getSize(w);
        measuredHeight=MeasureSpec.getSize(h);
    }
    public void layout(int l,int t,int r,int b) {
        left=l; top=t; width=r-l; height=b-t;
    }
}''')
    stub('app.lawnchair.personal.SearchPill', '''
public class SearchPill extends android.view.View {
    final PillSlot slot = new PillSlot();
    @Override public void measure(int w,int h) {
        super.measure(w,h);
        if ((w & MeasureSpec.AT_MOST)!=0) measuredWidth=Math.min(measuredWidth,Math.round(105*density));
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', tmp, '-sourcepath', tmp,
         str(slot), str(here / 'CheckSlot.java')], check=True)
    run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.CheckSlot'], check=True)
