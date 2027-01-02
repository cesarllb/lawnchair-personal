"""JVM integration of the actual app tap policy, widget keys and replacement rules."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

kit = Path(__file__).resolve().parents[2]
personal = 'app.lawnchair.personal.'
launcher = 'com.android.launcher3.'
imports = '''
import android.appwidget.AppWidgetHost;
import android.content.*;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.os.*;
import android.view.View;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import app.lawnchair.hotseat.DockWidgets;
import app.lawnchair.personal.QuickWidgetGroup;
import java.util.*;
'''


def stub(name, body):
    package, cls = name.rsplit('.', 1)
    (tmp / (cls + '.java')).write_text('package ' + package + ';\n' + imports + body)


def android():
    stub('android.os.Build', 'public class Build { public static class VERSION { public static int SDK_INT=34; } }')
    stub('android.os.UserHandle', '''
public class UserHandle {public final long serial; public UserHandle(long serial){this.serial=serial;}}''')
    stub('android.os.UserManager', '''
public class UserManager {
    public boolean blocked;
    public long getSerialNumberForUser(UserHandle u){
        if(blocked) throw new SecurityException();
        return u.serial;
    }
}''')
    stub('android.content.ComponentName', '''
public class ComponentName {
    private final String name;
    public ComponentName(String s){name=s;}
    public String flattenToString(){return name;}
}''')
    stub('android.content.SharedPreferences', '''
public class SharedPreferences {
    final Map<String,Object> data=new HashMap<>();
    public int getInt(String k,int fallback){return (Integer)data.getOrDefault(k,fallback);}
    public String getString(String k,String fallback){return (String)data.getOrDefault(k,fallback);}
    public Map<String,?> getAll(){return new HashMap<>(data);}
    public Editor edit(){return new Editor();}
    public class Editor {
        final Map<String,Object> next=new HashMap<>(data);
        public Editor putInt(String k,int v){next.put(k,v);return this;}
        public Editor putString(String k,String v){next.put(k,v);return this;}
        public Editor remove(String k){next.remove(k);return this;}
        public void apply(){data.clear();data.putAll(next);}
    }
}''')
    stub('android.util.DisplayMetrics', '''
public class DisplayMetrics {public int widthPixels=2000,heightPixels=3000;public float density=2;}''')
    stub('android.content.Context', '''
public class Context {
    public UserManager users=new UserManager();
    public LauncherApps apps=new LauncherApps();
    public <T> T getSystemService(Class<T> type){
        return type.cast(type==UserManager.class?users:apps);
    }
    public Context getResources(){return this;}
    public android.util.DisplayMetrics getDisplayMetrics(){return new android.util.DisplayMetrics();}
}''')
    stub('android.graphics.Rect', '''
public class Rect {
    public int l,t,r,b;
    public Rect(){}
    public Rect(int l,int t,int r,int b){set(l,t,r,b);}
    public void set(int l,int t,int r,int b){this.l=l;this.t=t;this.r=r;this.b=b;}
    public int height(){return b-t;}
    public int width(){return r-l;}
    public int centerX(){return (l+r)/2;}
    public int centerY(){return (t+b)/2;}
    public boolean isEmpty(){return height()<=0 || width()<=0;}
}''')
    stub('android.view.View', '''
public class View {
    public Object tag;
    public Context context;
    public boolean empty;
    public View(Context c,Object item){context=c;tag=item;}
    public Object getTag(){return tag;}
    public Context getContext(){return context;}
    public boolean isAttachedToWindow(){return true;}
    public void getWindowVisibleDisplayFrame(Rect r){if(!empty)r.set(10,80,1010,2080);}
}''')
    stub('android.app.ActivityOptions', '''
public class ActivityOptions {
    Rect area;
    public static ActivityOptions makeBasic(){return new ActivityOptions();}
    public ActivityOptions setLaunchBounds(Rect bounds){area=bounds;return this;}
    public Rect toBundle(){return area;}
}''')
    stub('android.content.pm.LauncherApps', '''
public class LauncherApps {
    public boolean enabled=true,denied;
    public ComponentName component;
    public UserHandle user;
    public Rect bounds;
    public int launches;
    public boolean isActivityEnabled(ComponentName c,UserHandle u){return enabled;}
    public void startMainActivity(ComponentName c,UserHandle u,Rect source,Rect area){
        if(denied) throw new SecurityException();
        component=c; user=u; bounds=area; launches++;
    }
}''')
    stub('android.appwidget.AppWidgetHost', '''
public class AppWidgetHost {
    public static final List<Integer> deleted=new ArrayList<>();
    public final int host;
    public AppWidgetHost(Context c,int id){host=id;}
    public int[] getAppWidgetIds(){return new int[]{101,102,103};}
    public void deleteAppWidgetId(int id){deleted.add(id);}
}''')
    stub('android.appwidget.AppWidgetProviderInfo', '''
public class AppWidgetProviderInfo {
    public int minHeight,resizeMode,minResizeHeight,maxResizeHeight,targetCellHeight;
    public static final int RESIZE_VERTICAL=2;
}''')
    stub('android.widget.Toast', '''
public class Toast {
    public static final int LENGTH_LONG=1;
    public static int shown;
    public static Toast makeText(Context c,String title,int length){return new Toast();}
    public void show(){shown++;}
}''')


def lawnchair():
    stub(launcher + 'Launcher', '''
public class Launcher extends Context {
    public boolean locked,finishing,destroyed;
    public int closed;
    public static Launcher getLauncher(Context context){
        if(!(context instanceof Launcher))throw new IllegalArgumentException();
        return (Launcher)context;
    }
    public boolean isWorkspaceLocked(){return locked;}
    public boolean isFinishing(){return finishing;}
    public boolean isDestroyed(){return destroyed;}
}''')
    stub(launcher + 'AbstractFloatingView', '''
public class AbstractFloatingView {
    public static void closeAllOpenViews(Launcher l,boolean animate){l.closed++;}
}''')
    stub(launcher + 'model.data.WorkspaceItemInfo', '''
public class WorkspaceItemInfo {
    public int container,itemType;
    public UserHandle user;
    public boolean disabled;
    public ComponentName component=new ComponentName("example.app/example.app.Main");
    public WorkspaceItemInfo(int where,long serial){container=where;user=new UserHandle(serial);}
    public ComponentName getTargetComponent(){return component;}
    public boolean isDisabled(){return disabled;}
}''')
    stub('app.lawnchair.hotseat.DockWidgets', '''
public class DockWidgets {
    public static final DockWidgets INSTANCE=new DockWidgets();
    final SharedPreferences storage=new SharedPreferences();
    public SharedPreferences prefs(Context c){return storage;}
    public void replace(Context c,AppWidgetHost host,String key,int id){
        assert host.host==QuickWidgetGroup.hostId(key);
        int old=storage.getInt(key,0);
        SharedPreferences.Editor edit=storage.edit();
        if(id>0)edit.putInt(key,id);else edit.remove(key);
        QuickWidgetGroup.prepare(storage,edit,key,id);
        edit.apply();
        if(old>0 && old!=id && QuickWidgetGroup.canRelease(storage,host,key,old))
            host.deleteAppWidgetId(old);
    }
}''')
    stub(personal + 'QuickAction', 'class QuickAction {static final int SLOTS=8;}')
    stub(personal + 'QuickShortcuts', '''
class QuickShortcuts {
    static boolean allow=true;
    static boolean editable(View cell,boolean notify){return allow;}
}''')
    stub(personal + 'NestedFolders', 'class NestedFolders {static boolean es(Context c){return true;}}')
    stub(personal + 'DoubleTapPanel', '''
class DoubleTapPanel {
    static int edits,requests,result,lastId;
    static String lastKey;
    DoubleTapPanel(Launcher home,View cell,String key){lastKey=key;}
    void edit(){edits++;}
    boolean widget(int id){
        requests++;lastId=id;
        if(result<0)throw new SecurityException();
        return result>0;
    }
}''')


probe = '''
import static app.lawnchair.personal.AppDoubleTap.*;
public class Check {
    static Launcher home=new Launcher();
    static WorkspaceItemInfo icon=new WorkspaceItemInfo(-100,0);
    static WorkspaceItemInfo profile=new WorkspaceItemInfo(-101,42);
    static View source=new View(home,icon), work=new View(home,profile);
    static View duplicate=new View(home,new WorkspaceItemInfo(-101,0));
    static String personal=key(source), managed=key(work);
    static SharedPreferences storage=DockWidgets.INSTANCE.prefs(home);

    static void keys(){
        assert personal.equals("double_widget:0:example.app/example.app.Main");
        assert key(duplicate).equals(personal) && !managed.equals(personal);
        assert QuickWidgetGroup.hostId(managed)==QuickWidgetGroup.TAP_HOST;
        assert key(null)==null && key(new View(home,new Object()))==null;
        View taskbar=new View(new Context(),profile);
        assert key(taskbar)==null && !run(taskbar,managed);
        edit(taskbar);
        assert DoubleTapPanel.edits==0;
        assert key(new View(home,new WorkspaceItemInfo(8,0)))==null;
        assert key(new View(home,new WorkspaceItemInfo(-100,-1)))==null;
        UserHandle user=icon.user;
        icon.user=null;assert key(source)==null;icon.user=user;
        icon.itemType=6;assert key(source)==null;icon.itemType=0;
        icon.disabled=true;assert key(source)==null;icon.disabled=false;
        home.users.blocked=true;assert key(source)==null;home.users.blocked=false;
        ComponentName original=icon.component;
        icon.component=null;assert key(source)==null;
        icon.component=new ComponentName("example.app/example.app.Alias");
        assert !personal.equals(key(source));icon.component=original;
        QuickShortcuts.allow=false;edit(source);
        assert DoubleTapPanel.edits==0 && home.closed==0;
        QuickShortcuts.allow=true;edit(source);
        assert DoubleTapPanel.edits==1 && home.closed==1 && personal.equals(DoubleTapPanel.lastKey);
    }

    static void floating(){
        assert !enabled(source,null) && !enabled(source,personal) && !run(source,personal);
        select(home,managed,FLOATING);
        assert storage.getInt(managed+":mode",0)==FLOATING && !enabled(duplicate,personal);
        assert enabled(work,managed) && !run(source,managed) && run(work,managed);
        LauncherApps apps=home.apps;
        assert apps.user==profile.user && apps.component==profile.component;
        assert apps.bounds.width()==840 && apps.bounds.height()==1400;
        assert apps.bounds.centerX()==510 && apps.bounds.centerY()==1080;
        work.empty=true;assert run(work,managed);
        assert apps.bounds.width()==1080 && apps.bounds.height()==1440;
        assert apps.bounds.centerX()==1000 && apps.bounds.centerY()==1500;
        apps.enabled=false;assert !run(work,managed);apps.enabled=true;
        apps.denied=true;assert !run(work,managed);apps.denied=false;
        home.apps=null;assert !run(work,managed);home.apps=apps;
        home.locked=true;assert !run(work,managed);home.locked=false;
        home.finishing=true;assert !run(work,managed);home.finishing=false;
        home.destroyed=true;assert !run(work,managed);home.destroyed=false;
        assert apps.launches==2 && DoubleTapPanel.requests==0;
    }

    static void widget(){
        AppWidgetHost host=new AppWidgetHost(home,QuickWidgetGroup.TAP_HOST);
        DockWidgets widgets=DockWidgets.INSTANCE;
        // Cancelling the picker keeps the previous mode. A positive ID replaces it.
        widgets.replace(home,host,managed,0);
        assert action(work,managed)==FLOATING;
        widgets.replace(home,host,managed,101);
        assert !storage.getAll().containsKey(managed+":mode") && action(work,managed)==101;
        DoubleTapPanel.result=1;
        assert run(work,managed) && DoubleTapPanel.lastId==101 && DoubleTapPanel.lastKey.equals(managed);
        assert !run(duplicate,managed);
        DoubleTapPanel.result=0;assert !run(work,managed);
        DoubleTapPanel.result=-1;assert !run(work,managed);
        assert android.widget.Toast.shown==2 && action(work,managed)==101;
        assert DoubleTapPanel.requests==3 && home.apps.launches==2;
        widgets.replace(home,host,managed,102);
        assert AppWidgetHost.deleted.equals(List.of(101));
        select(home,managed,FLOATING);
        assert AppWidgetHost.deleted.equals(List.of(101,102)) && action(work,managed)==FLOATING;
        select(home,managed,OFF);
        assert !enabled(work,managed) && !run(work,managed);
        widgets.replace(home,host,personal,103);
        assert enabled(duplicate,personal) && !enabled(work,managed);
        select(home,personal,OFF);select(home,personal,OFF);
        assert AppWidgetHost.deleted.equals(List.of(101,102,103));
        assert storage.getAll().isEmpty() && !run(duplicate,personal);
    }
    public static void main(String[] args){
        keys();floating();widget();
        System.out.println("AppDoubleTap OK: profile and component isolation, editing, bounds, fallback, widget replacement and off");
    }
}
'''


with TemporaryDirectory(prefix='app-double-tap-') as path:
    tmp = Path(path)
    android()
    lawnchair()
    stub(personal + 'Check', probe)
    run(['javac', '-encoding', 'UTF-8', '-d', tmp, *tmp.glob('*.java'),
         kit / 'home/java/app/lawnchair/personal/AppDoubleTap.java',
         kit / 'folders/java/app/lawnchair/personal/QuickWidgetGroup.java'], check=True)
    run(['java', '-ea', '-cp', tmp, personal + 'Check'], check=True)
