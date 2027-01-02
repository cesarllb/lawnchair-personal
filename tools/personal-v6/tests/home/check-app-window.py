"""Exercise the production AppWindow with a private-display policy and a tracked texture."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

kit = Path(__file__).resolve().parents[2]
source = kit / 'home/java/app/lawnchair/personal/AppWindow.java'
imports = '''
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.SurfaceTexture;
import android.hardware.display.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
'''


def stub(name, body):
    package, cls = name.rsplit('.', 1)
    (tmp / (cls + '.java')).write_text(f'package {package};\n{imports}{body}\n')


def android():
    stub('android.os.Build', 'public class Build {public static class VERSION {public static int SDK_INT=35;}}')
    stub('android.os.UserHandle', 'public class UserHandle {}')
    stub('android.os.Process', '''
public class Process {
    static final UserHandle self = new UserHandle();
    public static UserHandle myUserHandle(){return self;}
}''')
    stub('android.content.ComponentName', '''
public class ComponentName {
    final String pkg;
    public ComponentName(String name){pkg=name;}
    public String getPackageName(){return pkg;}
}''')
    stub('android.content.Intent', '''
public class Intent {
    public static final int FLAG_ACTIVITY_NEW_TASK=0x10000000, FLAG_ACTIVITY_MULTIPLE_TASK=0x08000000,
        FLAG_ACTIVITY_NEW_DOCUMENT=0x80000, FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS=0x800000,
        FLAG_ACTIVITY_NO_ANIMATION=0x10000;
    public static final String ACTION_MAIN="android.intent.action.MAIN", CATEGORY_LAUNCHER="android.intent.category.LAUNCHER";
    public ComponentName component;
    public int flags;
    public Intent(String action){assert ACTION_MAIN.equals(action);}
    public Intent addCategory(String category){assert CATEGORY_LAUNCHER.equals(category); launcher=true; return this;}
    public boolean launcher;
    public Intent setComponent(ComponentName c){component=c; return this;}
    public Intent addFlags(int bits){flags|=bits; return this;}
    public void verify(ComponentName expected){
        assert expected!=null && component==expected && launcher;
        assert flags==0x18890000 : Integer.toHexString(flags);
    }
}''')
    stub('android.content.pm.ActivityInfo', '''
public class ActivityInfo {
    public static final int LAUNCH_MULTIPLE=0, LAUNCH_SINGLE_TOP=1, LAUNCH_SINGLE_TASK=2,
        LAUNCH_SINGLE_INSTANCE=3, LAUNCH_SINGLE_INSTANCE_PER_TASK=4, FLAG_RELINQUISH_TASK_IDENTITY=4096,
        DOCUMENT_LAUNCH_NONE=0, DOCUMENT_LAUNCH_INTO_EXISTING=1, DOCUMENT_LAUNCH_ALWAYS=2, DOCUMENT_LAUNCH_NEVER=3;
    public boolean enabled=true, exported=true;
    public int flags, launchMode, documentLaunchMode;
}''')
    stub('android.content.pm.PackageManager', '''
public class PackageManager {
    public static final String FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS="second";
    public static class NameNotFoundException extends Exception {}
    public boolean supported=true, missing;
    public final ActivityInfo info=new ActivityInfo();
    public ComponentName queried;
    public boolean hasSystemFeature(String name){assert FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS.equals(name);return supported;}
    public ActivityInfo getActivityInfo(ComponentName c,int flags) throws NameNotFoundException {
        if(missing)throw new NameNotFoundException();
        queried=c;
        return info;
    }
}''')
    stub('android.app.ActivityOptions', '''
public class ActivityOptions {
    public int id;
    public static ActivityOptions makeBasic(){return new ActivityOptions();}
    public ActivityOptions setLaunchDisplayId(int i){id=i;return this;}
    public ActivityOptions toBundle(){return this;}
}''')
    stub('android.app.ActivityManager', '''
public class ActivityManager {
    public int checks, id;
    public Intent checked;
    public boolean allowed=true;
    public Runnable duringCheck=()->{};
    public boolean isActivityStartAllowedOnDisplay(Launcher home,int target,Intent intent){
        assert this==home.am && target>0 && target==home.dm.last.display.id;
        assert home.dm.last.releases==0 && home.dm.last.display.valid;
        intent.verify(home.pm.queried);
        checks++; checked=intent; id=target;
        duringCheck.run();
        return allowed;
    }
}''')


def display():
    stub('android.view.Display', '''
public class Display {
    public static final int DEFAULT_DISPLAY=0, FLAG_PRIVATE=4;
    public int id=11, flags=FLAG_PRIVATE;
    public boolean valid=true;
    public boolean isValid(){return valid;}
    public int getDisplayId(){return id;}
    public int getFlags(){return flags;}
}''')
    stub('android.graphics.SurfaceTexture', '''
public class SurfaceTexture {
    public int width,height,releases,created;
    public void setDefaultBufferSize(int w,int h){width=w;height=h;}
}''')
    stub('android.view.Surface', '''
public class Surface {
    public final SurfaceTexture source;
    public Surface(SurfaceTexture s){source=s; s.created++;}
    public void release(){source.releases++;assert source.releases==1;}
}''')
    stub('android.hardware.display.VirtualDisplay', '''
public class VirtualDisplay {
    public int releases;
    public Display display;
    public Surface surface;
    public boolean failClose;
    public Display getDisplay(){return display;}
    public void release(){
        releases++;
        assert releases==1 && (surface==null || surface.source.releases==0);
        if(failClose) throw new IllegalStateException("removed");
    }
}''')
    stub('android.hardware.display.DisplayManager', '''
public class DisplayManager {
    public static final int VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY=8;
    public int creations;
    public Display next=new Display();
    public boolean fail, denied;
    public VirtualDisplay last;
    public VirtualDisplay createVirtualDisplay(String name,int w,int h,int dpi,Surface surface,int flags){
        assert flags==8 && dpi>0 && dpi<=420;
        if(surface!=null) assert surface.source.width==w && surface.source.height==h;
        if(denied)throw new SecurityException();
        if(fail)return null;
        assert last==null || last.releases==1;
        creations++;
        last=new VirtualDisplay();
        last.surface=surface;
        last.display=next;
        return last;
    }
}''')
    stub('android.view.Gravity', 'public class Gravity {public static final int CENTER=17;}')
    stub('android.view.View', '''
public class View {
    public static final int GONE=8;
    public boolean attached=true, focused=true, accelerated=true;
    public int visibility;
    public boolean isAttachedToWindow(){return attached;}
    public boolean hasWindowFocus(){return focused;}
    public boolean isHardwareAccelerated(){return accelerated;}
    public void setBackgroundColor(int color){}
    public void setVisibility(int v){visibility=v;}
}''')
    stub('android.view.TextureView', '''
public class TextureView extends View {
    public interface SurfaceTextureListener {
        void onSurfaceTextureAvailable(SurfaceTexture b,int w,int h);
        void onSurfaceTextureUpdated(SurfaceTexture b);
        void onSurfaceTextureSizeChanged(SurfaceTexture b,int w,int h);
        boolean onSurfaceTextureDestroyed(SurfaceTexture b);
    }
    public SurfaceTextureListener listener;
    public TextureView(Launcher l){}
    public void setSurfaceTextureListener(SurfaceTextureListener l){listener=l;}
}''')
    stub('android.widget.FrameLayout', '''
public class FrameLayout extends View {
    public TextureView texture;
    public TextView message;
    public Runnable timeout,posted;
    public int cards,closed;
    public boolean postDelayed(Runnable r,long ms){timeout=r;return true;}
    public boolean post(Runnable r){assert posted==null;posted=r;return true;}
    public boolean removeCallbacks(Runnable r){
        if(timeout==r)timeout=null;
        if(posted==r)posted=null;
        return true;
    }
    public void flush(){
        Runnable r=posted;
        posted=null;
        if(r!=null)r.run();
    }
    public FrameLayout(Launcher l){}
    public void addView(View v,int w,int h){
        if(v instanceof TextureView)texture=(TextureView)v;
        if(v instanceof TextView)message=(TextView)v;
    }
}''')
    stub('android.widget.TextView', '''
public class TextView extends View {
    public String text;
    public void setText(String t){text=t;}
    public void setGravity(int gravity){}
    public void setPadding(int l,int t,int r,int b){}
}''')


def lawnchair():
    stub('com.android.launcher3.Launcher', '''
public class Launcher {
    public DisplayManager dm=new DisplayManager();
    public ActivityManager am=new ActivityManager();
    public PackageManager pm=new PackageManager();
    public View decor=new View();
    public final int densityDpi=420;
    public boolean destroyed, finishing, denyStart;
    public int attempts, starts;
    public String getPackageName(){return "launcher";}
    public boolean isDestroyed(){return destroyed;}
    public boolean isFinishing(){return finishing;}
    public PackageManager getPackageManager(){return pm;}
    public Launcher getWindow(){return this;}
    public View getDecorView(){return decor;}
    public Launcher getResources(){return this;}
    public Launcher getDisplayMetrics(){return this;}
    public <T> T getSystemService(Class<T> type){return type.cast(type==DisplayManager.class?dm:am);}
    public void startActivity(Intent i){throw new AssertionError("fullscreen fallback");}
    public void startActivity(Intent i,ActivityOptions o){
        attempts++;
        assert !destroyed && !finishing && am.allowed && i==am.checked;
        assert o!=null && o.id>0 && o.id==am.id && o.id==dm.last.display.id;
        assert dm.last.surface!=null && dm.last.releases==0 && dm.last.display.valid;
        i.verify(pm.queried);
        if(denyStart)throw new SecurityException();
        starts++;
    }
}''')
    stub('com.android.launcher3.model.data.WorkspaceItemInfo', '''
public class WorkspaceItemInfo {
    public boolean disabled;
    public UserHandle user=android.os.Process.myUserHandle();
    public ComponentName component=new ComponentName("app.daybook.sample");
    public boolean isDisabled(){return disabled;}
    public ComponentName getTargetComponent(){return component;}
}''')
    stub('app.lawnchair.personal.NestedFolders',
         'class NestedFolders {static boolean es(Launcher l){return false;}}')
    stub('app.lawnchair.personal.FolderTheme', '''
class FolderTheme {
    int card,quiet;
    FolderTheme(Launcher l){}
    int dp(int n){return n;}
    TextView text(String title,int size,int color,boolean bold){
        TextView v=new TextView();v.setText(title);return v;
    }
}''')


def cases():
    stub('app.lawnchair.personal.AppCard', '''
class AppCard {
    final FrameLayout panel;
    AppCard(Launcher l,WorkspaceItemInfo w,FrameLayout p){panel=p;}
    void show(int widgetId){
        assert widgetId==83 && panel.texture.listener==null;
        assert panel.cards++==0;
    }
    void close(){assert panel.closed++==0;}
}''')
    stub('app.lawnchair.personal.Check', '''
public class Check {
    final Launcher home=new Launcher();
    final WorkspaceItemInfo item=new WorkspaceItemInfo();
    final ActivityInfo info=home.pm.info;
    final DisplayManager dm=home.dm;
    final ActivityManager am=home.am;
    final SurfaceTexture buffer=new SurfaceTexture();
    final AppWindow app=new AppWindow(home,item,720,980,83);
    final FrameLayout panel=(FrameLayout)app.view();
    void available(){app.onSurfaceTextureAvailable(buffer,712,976);panel.flush();}
    void close(){
        assert app.onSurfaceTextureDestroyed(buffer);
        app.release();
        assert panel.texture.listener==null && panel.timeout==null && panel.posted==null;
        assert panel.cards==panel.closed;
        if(dm.last!=null)assert dm.last.releases==1;
        assert buffer.created==buffer.releases;
        int created=buffer.created, attempts=home.attempts;
        available();
        assert buffer.created==created && home.attempts==attempts;
    }
    static void blocked(java.util.function.Consumer<Check> change,int checks){
        Check c=new Check();
        change.accept(c);
        c.available();
        c.available();
        assert c.am.checks==checks && c.home.attempts==0;
        assert c.panel.cards==1 && c.panel.timeout==null;
        assert c.buffer.releases==c.buffer.created;
        c.close();
    }
    void allowed(){
        assert am.checks==0 && dm.creations==0 && home.attempts==0;
        dm.next=new Display();
        dm.next.id=46;
        assert panel.texture.listener==app;
        available();
        assert buffer.width==720 && buffer.height==980 && buffer.created==1;
        assert dm.creations==1 && dm.last.releases==0 && dm.last.surface.source==buffer;
        assert am.checks==1 && am.id==46 && am.checked.component==item.component;
        assert home.starts==1 && home.attempts==1;
        assert panel.message.visibility!=View.GONE;
        app.onSurfaceTextureUpdated(buffer);
        assert panel.message.visibility==View.GONE && panel.timeout==null && panel.cards==0;
        available();
        assert am.checks==1 && home.starts==1;
        dm.last.failClose=true;
        app.release();
        assert dm.last.releases==1 && buffer.releases==1;
        close();
    }
    public static void main(String[] args){
        for(int sdk=26;sdk<=28;sdk++) {
            Build.VERSION.SDK_INT=sdk;
            blocked(c->{},0);
        }
        for(int sdk:new int[]{29,35,37}){
            Build.VERSION.SDK_INT=sdk;
            new Check().allowed();
        }
        Check always=new Check();
        always.info.documentLaunchMode=ActivityInfo.DOCUMENT_LAUNCH_ALWAYS;
        always.allowed();
        blocked(c->c.item.user=new UserHandle(),0);
        blocked(c->c.item.disabled=true,0);
        blocked(c->c.item.component=null,0);
        blocked(c->c.item.component=new ComponentName(c.home.getPackageName()),0);
        blocked(c->c.home.pm.supported=false,0);
        blocked(c->c.home.pm.missing=true,0);
        blocked(c->c.info.enabled=false,0);
        blocked(c->c.info.exported=false,0);
        Check singleTop=new Check();
        singleTop.info.launchMode=ActivityInfo.LAUNCH_SINGLE_TOP;
        singleTop.allowed();
        for(int mode:new int[]{2,3,4})blocked(c->c.info.launchMode=mode,0);
        blocked(c->c.info.documentLaunchMode=ActivityInfo.DOCUMENT_LAUNCH_INTO_EXISTING,0);
        blocked(c->c.info.documentLaunchMode=ActivityInfo.DOCUMENT_LAUNCH_NEVER,0);
        blocked(c->c.info.flags=ActivityInfo.FLAG_RELINQUISH_TASK_IDENTITY,0);
        blocked(c->c.home.dm=null,0);
        blocked(c->c.home.am=null,0);
        blocked(c->c.dm.fail=true,0);
        blocked(c->c.dm.denied=true,0);
        blocked(c->c.dm.next=null,0);
        blocked(c->c.dm.next.valid=false,0);
        blocked(c->c.dm.next.id=0,0);
        blocked(c->c.dm.next.id=-1,0);
        blocked(c->c.dm.next.flags=0,0);
        blocked(c->c.am.allowed=false,1);
        blocked(c->c.am.duringCheck=()->{throw new SecurityException();},1);

        blocked(c->c.panel.accelerated=false,0);
        Check noFrame=new Check();
        noFrame.available();
        noFrame.panel.timeout.run();
        assert noFrame.panel.cards==0;
        noFrame.panel.flush();
        assert noFrame.dm.last.releases==1 && noFrame.buffer.releases==1;
        assert noFrame.panel.cards==1;
        noFrame.close();
        Check noSurface=new Check();
        noSurface.panel.timeout.run();
        noSurface.available();
        assert noSurface.dm.creations==0 && noSurface.panel.cards==1;
        noSurface.close();

        Check late=new Check();
        late.am.allowed=false;
        late.app.onSurfaceTextureAvailable(late.buffer,712,976);
        Runnable fallback=late.panel.posted;
        assert fallback!=null && late.panel.cards==0 && late.buffer.releases==1;
        late.app.release();
        fallback.run();
        assert late.panel.cards==0;
        late.close();

        Check refused=new Check();
        refused.home.denyStart=true;
        refused.available();
        assert refused.home.attempts==1 && refused.home.starts==0 && refused.buffer.releases==1;
        refused.app.onSurfaceTextureUpdated(refused.buffer);
        assert refused.panel.cards==1;
        refused.close();

        Check cancel=new Check();
        cancel.app.release();
        cancel.available();
        assert cancel.dm.creations==0 && cancel.buffer.created==0 && cancel.home.attempts==0;
        cancel.close();
        for(int mode=0;mode<2;mode++){
            Check stale=new Check();
            if(mode==0)stale.panel.attached=false;else stale.panel.focused=false;
            stale.available();
            assert stale.dm.creations==0 && stale.home.attempts==0;
            stale.close();
        }
        // Simulate cancellation or a stale display/window while the system checks placement.
        for(int mode=0;mode<7;mode++){
            Check race=new Check();
            int change=mode;
            race.am.duringCheck=()->{
                if(change==0)race.app.release();
                if(change==1)race.home.finishing=true;
                if(change==2)race.home.destroyed=true;
                if(change==3)race.dm.next.valid=false;
                if(change==4)race.dm.next.id=57;
                if(change==5)race.panel.attached=false;
                if(change==6)race.panel.focused=false;
            };
            race.available();
            assert race.am.checks==1 && race.home.attempts==0 && race.buffer.releases==1 : mode;
            assert race.panel.cards==((mode==3 || mode==4)?1:0);
            race.close();
        }
        System.out.println("AppWindow: exact private display, isolated task, policies, cancellation and teardown OK");
    }
}''')


if __name__ == '__main__':
    with TemporaryDirectory() as work:
        tmp = Path(work)
        android()
        display()
        lawnchair()
        cases()
        run(['javac', '-d', tmp, *tmp.glob('*.java'), source], check=True)
        run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Check'], check=True)
