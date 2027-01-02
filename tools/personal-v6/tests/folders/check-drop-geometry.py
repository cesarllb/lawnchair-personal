"""Run the real workspace drop predicate against simulated cells, offsets and transforms."""
from pathlib import Path
import subprocess
import tempfile

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal/LargeFolderDrop.java'
stubs = {
    'android.graphics.Canvas': 'public void drawPath(Path path,Paint paint){}',
    'android.graphics.Path': '',
    'android.graphics.Paint': '''
        public static final int ANTI_ALIAS_FLAG=1;
        public enum Style { STROKE }
        public Paint(int flags){}
        public void setStyle(Style style){}
        public void setStrokeWidth(float w){}
        public void setColor(int c){}
    ''',
    'android.graphics.Matrix': '''
        public float sx=1,sy=1,tx,ty;
        public boolean isIdentity(){return sx==1 && sy==1 && tx==0 && ty==0;}
        public boolean invert(Matrix other){
            if(sx==0 || sy==0)return false;
            other.sx=1/sx;other.sy=1/sy;other.tx=-tx/sx;other.ty=-ty/sy;return true;
        }
        public void mapPoints(float[] p){p[0]=p[0]*sx+tx;p[1]=p[1]*sy+ty;}
    ''',
    'android.graphics.Rect': '''
        public int left,top,right,bottom;
        public void set(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
        public boolean isEmpty(){return left>=right || top>=bottom;}
        public int centerX(){return (left+right)/2;}
        public int centerY(){return (top+bottom)/2;}
    ''',
    'android.view.View': '''
        public static final int VISIBLE=0;
        public int left,top,w,h,scrollX,scrollY,visibility;
        public Object parent;
        public android.graphics.Matrix matrix=new android.graphics.Matrix();
        public Object getParent(){return parent;}
        public int getLeft(){return left;}
        public int getTop(){return top;}
        public int getScrollX(){return scrollX;}
        public int getScrollY(){return scrollY;}
        public int getVisibility(){return visibility;}
        public int getWidth(){return w;}
        public int getHeight(){return h;}
        public android.graphics.Matrix getMatrix(){return matrix;}
    ''',
    'com.android.launcher3.CellLayout': '''
        public android.view.View child;
        public int columns,rows;
        public int radiusCalls;
        public android.view.View getChildAt(int x,int y){
            return x>=1 && x<=columns && y>=2 && y<2+rows ? child : null;
        }
        public float getFolderCreationRadius(int[] cell){radiusCalls++;return 30;}
    ''',
    'com.android.launcher3.folder.FolderIcon extends android.view.View': '''
        public boolean expanded=true, measured=true;
        public android.view.View label=new android.view.View();
        public android.view.View getFolderName(){return label;}
        public boolean isExpandedFolder(){return expanded;}
        public void getStudioBounds(android.graphics.Rect out){
            if(measured)out.set(4,4,w-4,h-4-label.h);
            else out.set(0,0,0,0);
        }
    ''',
}

probe = """package app.lawnchair.personal;
import android.view.View;
import com.android.launcher3.CellLayout;
import com.android.launcher3.folder.FolderIcon;
import static app.lawnchair.personal.LargeFolderDrop.*;

public class GeometryProbe {
    static final CellLayout layout=new CellLayout();
    static final View grid=new View();
    static final FolderIcon icon=new FolderIcon();
    static final int[] cell=new int[2];
    static final float[] point=new float[2];
    static int samples;

    static void parent(View view){
        point[0]-=view.scrollX;point[1]-=view.scrollY;
        view.matrix.mapPoints(point);
        point[0]+=view.left;point[1]+=view.top;
    }
    static void expect(float x,float y,boolean hit){
        point[0]=x;point[1]=y;
        parent(icon);parent(grid);
        float beforeX=point[0],beforeY=point[1];
        assert outside(layout,cell,point,hit?9999:0)!=hit : x + ", " + y;
        assert point[0]==beforeX && point[1]==beforeY;
        samples++;
    }
    public static void main(String[] args) {
        layout.child=icon;grid.parent=layout;icon.parent=grid;
        grid.left=19;grid.top=31;icon.left=88;icon.top=212;icon.label.h=17;
        int[] landing=new int[2];
        for(int transformed=0;transformed<2;transformed++){
            if(transformed==1){
                grid.matrix.tx=5;grid.matrix.sx=.5f;grid.scrollX=13;
                icon.matrix.ty=-9;icon.matrix.sy=.5f;icon.scrollY=7;
            }
            for(int cols=1;cols<=3;cols++)for(int rows=1;rows<=3;rows++){
                if(cols*rows==1)continue;
                layout.columns=cols; layout.rows=rows;
                icon.w=cols*88-8;icon.h=rows*106-10;
                for(int x=0;x<icon.w;x+=2)for(int y=0;y<icon.h;y+=2){
                    cell[0]=1+x/88;cell[1]=2+y/106;
                    expect(x,y,x>=4 && x<icon.w-4 && y>=4 && y<icon.h-21);
                }
                // The internal gaps belong to the plate, including the exact seam.
                if(cols>1)expect(84,36,true);
                if(rows>1)expect(44,101,true);
                expect(4,4,true);expect(icon.w-4,20,false);expect(16,icon.h-21,false);
                expect(-1,20,false);expect(40,icon.h+1,false);
                center(icon,landing);
                assert landing[0]==icon.w/2 && landing[1]==(icon.h-icon.label.h)/2;
                icon.measured=false;
                center(icon,landing);
                assert landing[0]==icon.w/2 && landing[1]==(icon.h-icon.label.h)/2;
                icon.measured=true;
            }
        }
        assert layout.radiusCalls==0;
        icon.visibility=4;expect(50,40,false);icon.visibility=0;
        grid.parent=new CellLayout();expect(50,40,false);grid.parent=layout;
        grid.matrix.sx=0;expect(50,40,false);
        icon.expanded=false;
        assert !outside(layout,cell,point,30);
        assert outside(layout,cell,point,31);
        layout.child=new View();
        assert !outside(layout,cell,point,15);
        layout.child=null;
        assert outside(layout,cell,point,70);
        assert layout.radiusCalls==4;
        System.out.println("PASS "+samples+" samples, all expanded spans, internal seams, transformed layouts, labels, native 1x1");
    }
}
"""

with tempfile.TemporaryDirectory() as tmp:
    root = Path(tmp)
    for name, body in stubs.items():
        package, _, short = name.partition(' ')[0].rpartition('.')
        (root / (short + '.java')).write_text(f'package {package}; public class {name[len(package)+1:]} {{ {body} }}')
    (root / 'GeometryProbe.java').write_text(probe)
    subprocess.run(['javac', '--release', '8', '-Xlint:-options', '-d', root, source, *root.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.GeometryProbe'], check=True)
