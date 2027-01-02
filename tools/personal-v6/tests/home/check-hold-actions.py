"""Exercise the real hold menu shortcut provider and profile gate with a fake LauncherApps."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

kit = Path(__file__).resolve().parents[2]
home = kit / 'home/java/app/lawnchair/personal'
dock = kit / 'dock/java/app/lawnchair/personal'


def stub(name, body, parent=''):
    package, cls = name.rsplit('.', 1)
    (tmp / (cls + '.java')).write_text(f'''package {package};
        import java.util.*;
        import android.os.*;
        import android.content.*;
        import android.content.pm.*;
        import android.graphics.Rect;
        import android.graphics.drawable.Drawable;
        import com.android.launcher3.Launcher;
        import com.android.launcher3.model.data.WorkspaceItemInfo;
        public class {cls} {parent} {{ {body} }}''')


def fixtures():
    stub('android.os.UserHandle', '')
    stub('android.os.Build', 'public static class VERSION {public static int SDK_INT=35;}')
    stub('android.os.Process', 'public static UserHandle myUserHandle(){return LauncherApps.self;}')
    stub('android.os.UserManager', '''
        public static final String USER_TYPE_PROFILE_PRIVATE="private";
        public boolean quiet, locked;
        public boolean isQuietModeEnabled(UserHandle u){return quiet;}
        public boolean isUserUnlocked(UserHandle u){return !locked;}
        public long getSerialNumberForUser(UserHandle u){throw new AssertionError();}
        public UserHandle getUserForSerialNumber(long s){throw new AssertionError();}
    ''')
    stub('android.graphics.Rect', '')
    stub('android.graphics.drawable.Drawable', '')
    stub('android.content.ComponentName', '''
        public String getPackageName(){return "org.mail";}
    ''')
    stub('android.content.Context', '''
        public LauncherApps apps=new LauncherApps();
        public UserManager users=new UserManager();
        public <T> T getSystemService(Class<T> t){return t.cast(t==LauncherApps.class?(Object)apps:users);}
        public Context getResources(){return this;}
        public Context getDisplayMetrics(){return this;}
        public int densityDpi=440;
        public Context getPackageManager(){throw new AssertionError();}
        public CharSequence getUserBadgedLabel(CharSequence text,UserHandle user){throw new AssertionError();}
    ''')
    stub('com.android.launcher3.Launcher', '''
        public boolean destroyed;
        public boolean isFinishing(){return false;}
        public boolean isDestroyed(){return destroyed;}
    ''', 'extends Context')
    stub('com.android.launcher3.model.data.WorkspaceItemInfo', '''
        public int itemType;
        public boolean disabled;
        public ComponentName target=LauncherApps.target;
        public UserHandle user=LauncherApps.work;
        public boolean isDisabled(){return disabled;}
        public ComponentName getTargetComponent(){return target;}
    ''')
    stub('android.content.pm.LauncherActivityInfo', '''
        public UserHandle getUser(){throw new AssertionError();}
        public ComponentName getComponentName(){throw new AssertionError();}
        public Drawable getBadgedIcon(int dpi){throw new AssertionError();}
        public CharSequence getLabel(){throw new AssertionError();}
    ''')
    stub('android.content.pm.LauncherUserInfo', '''
        public String getUserType(){return "managed";}
    ''')
    stub('android.content.pm.ShortcutInfo', '''
        public String pkg="org.mail", id, label, longLabel;
        public boolean enabled=true, manifest, dynamic;
        public int rank;
        public ComponentName activity=LauncherApps.target;
        public UserHandle user=LauncherApps.work;
        public Drawable icon=new Drawable();
        public ShortcutInfo(String id, int rank, boolean dynamic){
            this.id=label=id; this.rank=rank; this.dynamic=dynamic; manifest=!dynamic;
        }
        public boolean isEnabled(){return enabled;}
        public String getId(){return id;}
        public String getPackage(){return pkg;}
        public CharSequence getShortLabel(){return label;}
        public CharSequence getLongLabel(){return longLabel;}
        public int getRank(){return rank;}
        public boolean isDeclaredInManifest(){return manifest;}
        public boolean isDynamic(){return dynamic;}
        public ComponentName getActivity(){return activity;}
        public UserHandle getUserHandle(){return user;}
    ''')
    stub('android.content.pm.LauncherApps', '''
        public static final UserHandle self=new UserHandle(), work=new UserHandle();
        public static final ComponentName target=new ComponentName();
        public boolean permission=true, enabled=true, denyQuery, denyStart;
        public int queries, icons, starts;
        public Rect bounds;
        public List<ShortcutInfo> items;
        public List<String> ids;
        public boolean hasShortcutHostPermission(){return permission;}
        public boolean isActivityEnabled(ComponentName c,UserHandle u){return c==target && u==work && enabled;}
        public LauncherUserInfo getLauncherUserInfo(UserHandle u){return new LauncherUserInfo();}
        public List<UserHandle> getProfiles(){throw new AssertionError();}
        public List<LauncherActivityInfo> getActivityList(String p,UserHandle u){throw new AssertionError();}
        public static class ShortcutQuery {
            public static final int FLAG_MATCH_DYNAMIC=1, FLAG_MATCH_MANIFEST=8, FLAG_MATCH_PINNED=2;
            String pkg; ComponentName activity; int flags; List<String> ids;
            public ShortcutQuery setPackage(String p){pkg=p;return this;}
            public ShortcutQuery setActivity(ComponentName c){activity=c;return this;}
            public ShortcutQuery setQueryFlags(int f){flags=f;return this;}
            public ShortcutQuery setShortcutIds(List<String> i){ids=i;return this;}
        }
        public List<ShortcutInfo> getShortcuts(ShortcutQuery q,UserHandle u){
            assert permission && q.flags==9 && q.activity==target && q.pkg.equals("org.mail") && u==work;
            if(denyQuery)throw new SecurityException();
            queries++; ids=q.ids;
            return items; // Intentionally mix in foreign, stale and duplicate rows.
        }
        public Drawable getShortcutBadgedIconDrawable(ShortcutInfo info,int dpi){
            assert dpi==440 && info.user==work && info.activity==target;
            icons++;
            if(info.icon==null)throw new IllegalStateException();
            return info.icon;
        }
        public void startShortcut(String pkg,String id,Rect b,Object options,UserHandle user){
            starts++;
            assert user==work && pkg.equals("org.mail") && id.equals("write:a/b") && b==bounds;
            if(denyStart)throw new SecurityException();
        }
    ''')


def cases():
    stub('app.lawnchair.personal.Check', '''
        static Launcher c=new Launcher();
        static WorkspaceItemInfo item=new WorkspaceItemInfo();
        static LauncherApps apps=c.apps;
        static ShortcutInfo fixed(String id,int rank){return new ShortcutInfo(id,rank,false);}
        static ShortcutInfo dynamic(String id,int rank){return new ShortcutInfo(id,rank,true);}
        static List<HoldActions.Entry> load(String... expected){
            List<HoldActions.Entry> result=HoldActions.load(c,item);
            assert result.size()==expected.length;
            for(int i=0;i<expected.length;i++)assert result.get(i).label.equals(expected[i]);
            return result;
        }
        static boolean launch(HoldActions.Entry e){return HoldActions.launch(c,item,e,apps.bounds);}
        public static void main(String[] args){
            ShortcutInfo other=fixed("other",0), foreign=fixed("foreign",0), hidden=fixed("hidden",0),
                    disabled=fixed("off",0), pinned=fixed("pin",0), blank=fixed("blank",0);
            other.activity=new ComponentName();
            foreign.pkg="org.foreign";
            hidden.user=LauncherApps.self;
            disabled.enabled=false;
            pinned.manifest=false;
            blank.label="  ";
            apps.items=Arrays.asList(null,other,foreign,hidden,disabled,pinned,blank,fixed("",0));
            load();
            ShortcutInfo compose=fixed("write:a/b",3), reply=dynamic("Reply",1);
            compose.label=null;
            compose.longLabel="  Compose  ";
            reply.icon=null;
            apps.items=Arrays.asList(dynamic("Third",4),fixed("Last",6),dynamic("Second",2),
                    compose,reply,dynamic("Reply",1),fixed("Later",4),fixed("Later",5));
            List<HoldActions.Entry> rows=load("Compose","Reply","Second");
            assert apps.ids==null && apps.icons==3;
            HoldActions.Entry action=rows.get(0);
            assert action.icon==compose.icon && rows.get(1).icon==null;
            apps.items=Arrays.asList(fixed("Third",3),fixed("First",1),fixed("Next",2),reply);
            load("First","Next","Reply");
            apps.items=Arrays.asList(dynamic("B",1),dynamic("A",0),dynamic("C",1),dynamic("D",2));
            load("A","B","C");
            assert !launch(action) && apps.ids.equals(Collections.singletonList("write:a/b"));
            apps.items=Collections.singletonList(compose);
            apps.bounds=new Rect();
            assert launch(action) && apps.starts==1;
            compose.enabled=false; assert !launch(action);
            compose.enabled=true; compose.activity=new ComponentName(); assert !launch(action);
            compose.activity=LauncherApps.target; compose.user=LauncherApps.self; assert !launch(action);
            compose.user=LauncherApps.work;
            apps.denyQuery=true; load(); assert !launch(action);
            apps.denyQuery=false;
            int queries=apps.queries;
            item.user=LauncherApps.self; assert !launch(action);
            item.user=LauncherApps.work; item.target=new ComponentName(); assert !launch(action);
            item.target=LauncherApps.target; item.disabled=true; load(); assert !launch(action);
            item.disabled=false; c.users.quiet=true; load(); assert !launch(action);
            c.users.quiet=false; c.users.locked=true; load(); assert !launch(action);
            c.users.locked=false; apps.permission=false; load(); assert !launch(action);
            apps.permission=true; apps.enabled=false; load(); assert !launch(action);
            apps.enabled=true; c.destroyed=true; load(); assert !launch(action);
            assert apps.queries==queries && apps.starts==1;
            c.destroyed=false; apps.denyStart=true; assert !launch(action) && apps.starts==2;
            apps.items=null; load(); assert !launch(action);
            c.apps=null; load(); assert !launch(action);
            System.out.println("HoldActions OK: native ranking, filters, icons, profiles, revocation, launch");
        }
    ''')


if __name__ == '__main__':
    with TemporaryDirectory() as folder:
        tmp = Path(folder)
        fixtures()
        cases()
        run(['javac', '--release', '8', '-Xlint:-options', '-d', tmp, *tmp.glob('*.java'),
             home/'HoldActions.java', dock/'QuickSystem.java', dock/'QuickAction.java'], check=True)
        run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Check'], check=True)
