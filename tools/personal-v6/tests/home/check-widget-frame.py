"""Test the geometry, actual binding and lifecycle, plus optional DEX wiring."""
from pathlib import Path
from subprocess import check_output, run
from tempfile import TemporaryDirectory
import sys
import zipfile

home = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal'
pkg = 'app.lawnchair.personal'


def fixtures(root):
    def stub(name, body):
        namespace, cls = name.rsplit('.', 1)
        (root / (cls + '.java')).write_text(f'''package {namespace};
            import android.appwidget.*;
            import android.content.*;
            import android.content.pm.*;
            import android.view.View;
            import app.lawnchair.hotseat.DockWidgets;
            import com.android.launcher3.Launcher;
            import com.android.launcher3.model.data.WorkspaceItemInfo;
            {body}''')
    stub('android.content.pm.LauncherApps', 'public class LauncherApps {}')
    stub('android.content.SharedPreferences', '''
    public class SharedPreferences {
        public final java.util.Map<String,Object> values=new java.util.HashMap<>();
        public int getInt(String key,int other){return (Integer)values.getOrDefault(key,other);}
        public String getString(String key,String other){return (String)values.getOrDefault(key,other);}
        public Editor edit(){return new Editor();}
        public class Editor {
            public Editor putString(String key,String s){values.put(key,s);return this;}
            public Editor remove(String key){values.remove(key);return this;}
            public void apply(){}
        }
    }''')
    stub('android.view.View', '''
    public class View {
        public Object tag=new WorkspaceItemInfo();
        public Object getTag(){return tag;}
        public boolean isAttachedToWindow(){return true;}
    }''')
    stub('com.android.launcher3.Launcher', '''
    public class Launcher {
        public boolean locked;
        public boolean isFinishing(){return false;}
        public boolean isDestroyed(){return false;}
        public boolean isWorkspaceLocked(){return locked;}
        public <T>T getSystemService(Class<T> cls){return cls.cast(new LauncherApps());}
    }''')
    stub('com.android.launcher3.model.data.WorkspaceItemInfo', '''
    public class WorkspaceItemInfo {public Integer user=3;}''')
    stub('android.appwidget.AppWidgetProviderInfo', '''
    public class AppWidgetProviderInfo {
        public static final int RESIZE_HORIZONTAL=1, RESIZE_VERTICAL=2;
        public int resizeMode=3, minWidth=280, minHeight=190, minResizeWidth=140, minResizeHeight=72;
        public String provider="org.weather";
        public Integer getProfile(){return 3;}
    }''')
    stub('android.appwidget.AppWidgetHost', '''
    public class AppWidgetHost {
        public static int starts,stops;
        public static boolean fail;
        final int host;
        public AppWidgetHost(Launcher home,int host){this.host=host;}
        public int[] getAppWidgetIds(){return host==3405 ? new int[]{33} : new int[]{11,22};}
        public AppWidgetHostView createView(Launcher home,int id,AppWidgetProviderInfo p) {
            return new AppWidgetHostView();
        }
        public void startListening(){starts++; if(fail) throw new SecurityException();}
        public void stopListening(){stops++;}
    }''')
    stub('android.appwidget.AppWidgetHostView', '''
    public class AppWidgetHostView extends View {
        public int w,h;
        private Runnable pending;
        private Listener listener;
        public interface Listener {
            void layout(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob);
        }
        public int getWidth(){return w;}
        public int getHeight(){return h;}
        public void addOnLayoutChangeListener(Listener l){listener=l;}
        public void removeCallbacks(Runnable r){if(pending==r)pending=null;}
        public void postDelayed(Runnable r,long ms){assert pending==null && ms>0;pending=r;}
        public void size(int width,int height){
            int ow=w,oh=h;w=width;h=height;listener.layout(this,0,0,w,h,0,0,ow,oh);
        }
        public void flush(){Runnable r=pending;pending=null;if(r!=null)r.run();}
    }''')
    stub('app.lawnchair.hotseat.DockWidgets', '''
    public class DockWidgets {
        public static final DockWidgets INSTANCE=new DockWidgets();
        final SharedPreferences p=new SharedPreferences();
        public SharedPreferences prefs(Launcher home){return p;}
        public AppWidgetProviderInfo info(Launcher l,String k){return new AppWidgetProviderInfo();}
    }''')
    stub(pkg+'.Support', '''
    class FolderTheme {float density=1;int dp(int d){return d;}}
    class QuickWidgetGroup {
        static int TAP_HOST=300;
        static int heightDp(AppWidgetProviderInfo p,float density,int choice){return 220;}
    }
    class QuickWidgets {
        static int reports,w,h;
        static void updateSize(AppWidgetHostView v,FolderTheme t){reports++;w=v.w;h=v.h;}
    }
    class QuickShortcuts {static boolean editable=true; static boolean editable(View v,boolean home){return editable;}}
    class QuickSystem {static boolean active(Launcher h,LauncherApps a,Integer user){return user==3;}}
    class AppDoubleTap {
        static String key(View v){return "tap";}
        static int action(View v,String k){return DockWidgets.INSTANCE.prefs(null).getInt(k,0);}
    }
    class HoldPreview {static String slot(String k){return k+":hold";}}
    class SwipeWidget {
        static final int PEEK_HOST=3405;
        static String slot(WorkspaceItemInfo i){return "peek_v4:icon:7:3:weather";}
        static boolean supported(WorkspaceItemInfo item){return true;}
    }''')


def test(root):
    fixtures(root)
    (root/'FrameCheck.java').write_text('''package app.lawnchair.personal;
import android.appwidget.*;
import android.view.View;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
public class FrameCheck {
    static void check(WidgetFrame f, int w, int h) {
        assert f.left>=0 && f.top>=0 && f.width>0 && f.height>0;
        assert f.left+f.width<=w && f.top+f.height<=h;
        int strip=Math.min(w, Math.max(f.width,296));
        for(int a : new int[]{0,w/2,w}){
            int x=f.holdLeft(a,strip);
            assert x>=0 && x<=a && x+strip>=a && x+strip<=w;
        }
        for(boolean above : new boolean[]{true,false}){
            int gap=f.holdGap(above);
            assert gap>=0 && gap+f.height<=h;
        }
    }
    static void geometry() {
        assert WidgetFrame.valid("1:2147483647:10000:10000:10000:10000", Integer.MAX_VALUE);
        for(String s:new String[]{null,"","2:7:123:456:1:2","1:9:100:100:1:2","1:7:12x:10:0:9",
                "1:7:0:10:0:9","1:7:99:10:-2:4","1:7:2:2:1:10001","1:7:2:2:0:0:0","1:7:1:2:3:"})
            assert !WidgetFrame.valid(s,7);
        for(float d:new float[]{1,1.5f,2.625f,3,4}) {
            WidgetFrame f=new WidgetFrame(7,d,Math.round(168*d),Math.round(88*d),Math.round(232*d));
            for(int w:new int[]{87,235,420,709,1080,2200})for(int h:new int[]{72,110,400,960,2400}){
                f.restore(null);
                f.fit(w,h);
                assert f.encode()==null && Math.abs(f.left*2+f.width-w)<=1 && Math.abs(f.top*2+f.height-h)<=1;
                check(f,w,h);
                f.moveTo(-100,-100);f.resizeTo(1,1);check(f,w,h);
                f.moveTo(w,h);check(f,w,h);
                int x=f.left,y=f.top;
                f.resizeTo(5000,5000);assert f.left==x && f.top==y;check(f,w,h);
                f.moveTo(0,0);f.resizeTo(w,h);check(f,w,h);
                assert f.width==w && f.height==h;
            }
            f.restore("1:7:240:150:10000:0");
            f.fit(100,50);check(f,100,50);
            f.fit(2000,1800);assert f.left==2000-f.width && f.top==0;
            assert f.encode().equals("1:7:240:150:10000:0");
            f.restore("1:9:200:200:0:0"); assert f.automatic();
        }
    }
    static void rejected(Runnable r){
        try{r.run();throw new AssertionError();}catch(IllegalStateException|SecurityException expected){}
    }
    public static void main(String[] args){
        geometry();
        Launcher home=new Launcher(); View source=new View(); FolderTheme theme=new FolderTheme();
        java.util.Map<String,Object> data=DockWidgets.INSTANCE.prefs(home).values;
        String swipe=SwipeWidget.slot(null);
        data.put("tap",11);data.put("tap:hold",22);data.put(swipe,33);
        rejected(()->new WidgetBinding(home,source,"tap",22,theme));
        WidgetBinding a=new WidgetBinding(home,source,"tap",11,theme);
        WidgetBinding h=new WidgetBinding(home,source,"tap:hold",22,theme);
        WidgetBinding s=new WidgetBinding(home,source,swipe,33,theme);
        a.start();a.start();a.view.size(300,240);a.view.size(314,250);a.view.flush();
        assert AppWidgetHost.starts==1 && QuickWidgets.reports==1 && QuickWidgets.w==314 && QuickWidgets.h==250;
        a.editing(true);a.view.size(252,244);a.view.flush();
        assert QuickWidgets.reports==1;
        a.frame.fit(350,590);a.frame.moveTo(0,12);a.frame.resizeTo(223,150);
        a.restore();assert a.frame.automatic() && data.size()==3;
        a.editing(false);a.view.size(314,250);a.view.flush();assert QuickWidgets.reports==1;
        a.editing(true);a.frame.moveTo(0,0);a.frame.resizeTo(290,180);
        QuickShortcuts.editable=false;assert !a.save();
        QuickShortcuts.editable=true;home.locked=true;assert !a.save();
        home.locked=false;assert a.save();
        assert data.get("widget_frame:tap").equals("1:11:290:180:0:0");
        assert h.frame.automatic() && s.frame.automatic();
        a.view.size(290,180);a.editing(false);a.view.flush();assert QuickWidgets.reports==2;
        a.frame.restore(null);assert a.save() && !data.containsKey("widget_frame:tap");
        data.put(swipe,11);rejected(()->new WidgetBinding(home,source,swipe,11,theme));
        data.put("tap",22);assert !a.current() && !a.save();
        a.view.size(244,162);a.view.flush();assert QuickWidgets.reports==2;
        a.stop();a.stop();assert AppWidgetHost.stops==1;
        AppWidgetHost.fail=true;rejected(h::start);h.stop();
        assert AppWidgetHost.stops==2;
        ((WorkspaceItemInfo)source.tag).user=2;assert !h.current();
        System.out.println("Widget frame: geometry, restore, gesture keys, ownership, lock, stable sizes and cleanup OK");
    }
}
''')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', root, home/'WidgetFrame.java',
         home/'WidgetBinding.java', *root.glob('*.java')], check=True)
    run(['java', '-ea', '-cp', root, pkg + '.FrameCheck'], check=True)


def dex(root, apk):
    with zipfile.ZipFile(apk) as source:
        file = source.extract('classes25.dex', root)
    code = check_output(['dexdump', '-d', file], encoding='utf-8', errors='replace')

    def verify(name, *calls):
        start = code.index('] ' + pkg + '.' + name + ':(')
        part = code[start:code.index('      catches ', start)]
        for call in calls:
            assert call in part, (name, call)
            part = part.split(call, 1)[1]

    verify('DoubleTapPanel.widget', 'WidgetWindow;.open:')
    verify('DoubleTapPanel.renderTap', 'DoubleTapPanel;.sizeButton:')
    verify('DoubleTapPanel.renderSwipe', 'DoubleTapPanel;.sizeButton:')
    verify('WidgetWindow.<init>', 'FolderShelf$Fit;.<init>:')
    verify('WidgetWindow.showForIcon', 'SwipeWidget;.enabled:', 'SwipeWidget;.slot:', 'WidgetWindow;.open:')
    verify('WidgetWindow.toggle', 'WidgetBinding;.save:', 'WidgetWindow;.setEditing:')
    verify('WidgetWindow.cancel', 'WidgetBinding;.restore:', 'WidgetWindow;.setEditing:')
    verify('WidgetWindow.onStop', 'WidgetBinding;.stop:')
    verify('WidgetBinding.save', 'WidgetBinding;.current:', 'QuickShortcuts;.editable:', 'WidgetFrame;.encode:')
    verify('WidgetBinding.report', 'WidgetBinding;.current:', 'QuickWidgets;.updateSize:')
    verify('HoldPreview.attach', 'WidgetBinding;.<init>:', 'HoldStrip;.<init>:', 'FolderShelf$Fit;.<init>:', 'WidgetFrame;.holdLeft:')
    print('Single-widget edit and gesture hooks present in DEX')


if __name__ == '__main__':
    with TemporaryDirectory() as directory:
        root = Path(directory)
        test(root)
        if len(sys.argv) > 1:
            dex(root, sys.argv[1])
