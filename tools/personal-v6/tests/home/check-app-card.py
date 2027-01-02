"""Run the production fallback against a private host, package and shortcut fixtures."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal/AppCard.java'
imports = '''
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.widget.*;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.*;
'''


def stub(name, body):
    package, cls = name.rsplit('.', 1)
    (tmp / (cls + '.java')).write_text(f'package {package};\n{imports}{body}\n')


def fixtures():
    stub('android.os.UserHandle', 'public class UserHandle {}')
    stub('android.os.Process', '''public class Process {
        static final UserHandle SELF=new UserHandle();
        public static UserHandle myUserHandle(){return SELF;}
    }''')
    stub('android.os.AsyncTask', '''public class AsyncTask {
        public static Runnable next;
        public static java.util.concurrent.Executor THREAD_POOL_EXECUTOR=r->next=r;
    }''')
    stub('android.os.Looper', '''public class Looper {
        public static Looper getMainLooper(){return new Looper();}
    }''')
    stub('android.os.Handler', '''public class Handler {
        public static Runnable next;
        public Handler(Looper l){}
        public void post(Runnable r){next=r;}
        public void removeCallbacksAndMessages(Object token){next=null;}
    }''')
    stub('android.content.ComponentName', '''public record ComponentName(String pkg) {
        public String getPackageName(){return pkg;}
    }''')
    stub('android.content.pm.PackageInfo', '''public class PackageInfo {
        public String versionName="1.2.3"; public long lastUpdateTime=10000;
    }''')
    stub('android.content.pm.PackageManager', '''public class PackageManager {
        public static class NameNotFoundException extends Exception {}
        public PackageInfo getPackageInfo(String pkg,int flags) throws NameNotFoundException {
            assert pkg.equals("daybook");return new PackageInfo();
        }
    }''')
    stub('android.content.pm.LauncherApps', '''public class LauncherApps {
        public static class ShortcutQuery {
            public static int FLAG_MATCH_DYNAMIC=1,FLAG_MATCH_MANIFEST=2;
            public ShortcutQuery setPackage(String pkg){assert pkg.equals("daybook");return this;}
            public ShortcutQuery setQueryFlags(int flags){assert flags==3;return this;}
        }
        public List<ShortcutInfo> rows=new ArrayList<>();
        public boolean hasShortcutHostPermission(){return true;}
        public List<ShortcutInfo> getShortcuts(ShortcutQuery q,UserHandle user){
            assert user==android.os.Process.myUserHandle();return rows;
        }
    }''')
    stub('android.content.pm.ShortcutInfo', '''public record ShortcutInfo(
            boolean isEnabled, ComponentName getActivity, String getShortLabel) {}''')
    stub('com.android.launcher3.model.data.WorkspaceItemInfo', '''public class WorkspaceItemInfo {
        public UserHandle user=android.os.Process.myUserHandle();
        public ComponentName getTargetComponent(){return new ComponentName("daybook");}
    }''')
    stub('com.android.launcher3.Launcher', '''public class Launcher {
        public LauncherApps apps=new LauncherApps();
        public AppWidgetManager manager=new AppWidgetManager();
        public PackageManager getPackageManager(){return new PackageManager();}
        public <T> T getSystemService(Class<T> type){return type.cast(apps);}
        public boolean isFinishing(){return false;}
        public boolean isDestroyed(){return false;}
        public Launcher getResources(){return this;}
        public Launcher getDisplayMetrics(){return this;}
        public int densityDpi=320;
    }''')
    stub('android.appwidget.AppWidgetProviderInfo', '''public class AppWidgetProviderInfo {
        public ComponentName provider=new ComponentName("daybook");
        public static int WIDGET_CATEGORY_HOME_SCREEN=1;
        public int widgetCategory=1, previewImage=1;
        public UserHandle user=android.os.Process.myUserHandle();
        public UserHandle getProfile(){return user;}
        public Drawable loadPreviewImage(Launcher l,int dpi){return new Drawable();}
    }''')
    stub('android.appwidget.AppWidgetManager', '''public class AppWidgetManager {
        public static AppWidgetManager getInstance(Launcher l){return l.manager;}
        public AppWidgetProviderInfo provider=new AppWidgetProviderInfo();
        public AppWidgetProviderInfo getAppWidgetInfo(int id){return provider;}
        public List<AppWidgetProviderInfo> getInstalledProvidersForPackage(String pkg,UserHandle profile){
            assert pkg.equals("daybook") && profile==android.os.Process.myUserHandle();
            return List.of(provider);
        }
    }''')
    stub('android.appwidget.AppWidgetHost', '''public class AppWidgetHost {
        public static int starts,stops;
        public static boolean fail;
        public AppWidgetHost(Launcher l,int id){assert id==777;}
        public int[] getAppWidgetIds(){return new int[]{23,42};}
        public AppWidgetHostView createView(Launcher l,int id,AppWidgetProviderInfo i){
            assert id==42 && i==l.manager.provider;return new AppWidgetHostView();
        }
        public void startListening(){starts++;if(fail)throw new SecurityException();}
        public void stopListening(){stops++;}
    }''')
    stub('android.appwidget.AppWidgetHostView', 'public class AppWidgetHostView {}')
    stub('android.view.Gravity', 'public class Gravity {public static int CENTER=17;}')
    stub('android.graphics.drawable.Drawable', 'public class Drawable {}')
    stub('android.text.TextUtils', '''public class TextUtils {
        public enum TruncateAt { END }
        public static boolean isEmpty(CharSequence s){return s==null || s.length()==0;}
    }''')
    stub('android.widget.FrameLayout', '''public class FrameLayout {
        public Object child;
        public boolean attached=true;
        public boolean isAttachedToWindow(){return attached;}
        public boolean hasWindowFocus(){return true;}
        public void addView(Object v,int w,int h){child=v;}
        public boolean contains(String text){return child.toString().contains(text);}
    }''')
    stub('android.widget.LinearLayout', '''public class LinearLayout extends ArrayList<Object> {
        public static int VERTICAL=1;
        public LinearLayout(Launcher l){}
        public void setOrientation(int i){}
        public void setGravity(int i){}
        public void setBackgroundColor(int i){}
        public void setPadding(int a,int b,int c,int d){}
        public void addView(Object v,int w,int h){add(v);}
        public void addView(Object v,LayoutParams p){add(v);}
        public void addView(Object v){add(v);}
        public static class LayoutParams {public LayoutParams(int w,int h,float weight){}}
    }''')
    stub('android.widget.TextView', '''public record TextView(String label) {
        public void setPadding(int a,int b,int c,int d){}
        public void setGravity(int i){}
        public void setMaxLines(int i){}
        public void setEllipsize(Object mode){}
    }''')
    stub('android.widget.ImageView', '''public class ImageView {
        public enum ScaleType { FIT_CENTER }
        public ImageView(Launcher l){}
        public void setScaleType(ScaleType type){}
        public void setImageDrawable(Drawable d){assert d!=null;}
    }''')
    stub('app.lawnchair.personal.FolderTheme', '''class FolderTheme {
        int quiet,card,ink,accent;
        FolderTheme(Launcher l){}
        int dp(int n){return n;}
        TextView text(String t,int size,int color,boolean bold){return new TextView(t);}
    }
    class NestedFolders {static boolean es(Launcher l){return false;}}
    class QuickWidgetGroup {static final int TAP_HOST=777;}''')


def cases():
    stub('app.lawnchair.personal.Check', '''public class Check {
        static Launcher home=new Launcher();
        static FrameLayout panel=new FrameLayout();
        static WorkspaceItemInfo item=new WorkspaceItemInfo();
        static AppCard card(int id) {
            AsyncTask.next=Handler.next=null;
            AppCard card=new AppCard(home,item,panel); card.show(id);return card;
        }
        static void expect(int id,String label) {
            AppCard peek=card(id);
            AsyncTask.next.run();
            Handler.next.run();
            assert panel.contains(label) : panel.child;
            peek.close();
        }
        public static void main(String[] args) {
            AppCard live=card(42);
            assert AsyncTask.next==null && panel.contains("Live widget") && AppWidgetHost.starts==1;
            live.close();live.close();
            assert AppWidgetHost.stops==1;
            AppWidgetHost.fail=true;
            expect(42,"Widget sample");
            assert AppWidgetHost.starts==2 && AppWidgetHost.stops==2;
            AppWidgetHost.fail=false;
            expect(17,"Widget sample");
            home.manager.provider.user=new UserHandle();
            expect(42,"1.2.3");
            home.manager.provider.user=item.user;
            home.manager.provider.provider=new ComponentName("other");
            expect(42,"1.2.3");
            assert AppWidgetHost.starts==2;
            home.apps.rows.add(new ShortcutInfo(false,item.getTargetComponent(),"Disabled"));
            home.apps.rows.add(new ShortcutInfo(true,new ComponentName("other"),"Wrong app"));
            for (int i=0;i<5;i++) home.apps.rows.add(new ShortcutInfo(true,item.getTargetComponent(),"Action "+i));
            expect(-1,"Action 2");
            assert !panel.contains("Disabled") && !panel.contains("Wrong app") && !panel.contains("Action 3");
            AppCard early=card(0);early.close();
            AsyncTask.next.run();
            assert Handler.next==null;
            AppCard late=card(0);
            AsyncTask.next.run();
            Runnable posted=Handler.next;
            late.close();
            posted.run();
            assert Handler.next==null && !panel.contains("Action");
            item.user=new UserHandle();
            card(42).close();
            assert AsyncTask.next==null && AppWidgetHost.starts==2;
            System.out.println("AppCard OK: live widget, sample, package, shortcuts, profile, stale ID, cancellation");
        }
    }''')


if __name__ == '__main__':
    with TemporaryDirectory() as folder:
        tmp = Path(folder)
        fixtures()
        cases()
        run(['javac', '-d', tmp, *tmp.glob('*.java'), source], check=True)
        run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Check'], check=True)
