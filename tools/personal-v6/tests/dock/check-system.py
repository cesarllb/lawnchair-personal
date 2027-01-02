"""Exercise the actual LauncherApps adapter against a small multi-profile Android model."""
from pathlib import Path
import subprocess
import tempfile

base = Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal'
tmp = tempfile.TemporaryDirectory()
root = Path(tmp.name)


def stub(name, body):
    p = root / (name.replace('.', '/') + '.java')
    p.parent.mkdir(parents=True, exist_ok=True)
    package, cls = name.rsplit('.', 1)
    p.write_text(f'''package {package};
        import android.os.*; import android.content.pm.*; import android.graphics.drawable.Drawable;
        import java.util.*;
        public class {cls} {{ {body} }}''')


stub('android.os.Build', 'public static class VERSION { public static int SDK_INT = 35; }')
stub('android.os.UserHandle', '''
    public final int id;
    public UserHandle(int id) {this.id=id;}
''')
stub('android.os.Process', 'public static UserHandle myUserHandle(){return LauncherApps.home;}')
stub('android.os.UserManager', '''
    public static final String USER_TYPE_PROFILE_PRIVATE = "private";
    public boolean locked, paused;
    public boolean isUserUnlocked(UserHandle user){return !locked;}
    public boolean isQuietModeEnabled(UserHandle user){return paused;}
    public long getSerialNumberForUser(UserHandle user){return 100 + user.id;}
    public UserHandle getUserForSerialNumber(long serial){
        for(UserHandle user: LauncherApps.profiles) if(user.id+100==serial)return user;
        return null;
    }
''')
stub('android.content.Context', '''
    public LauncherApps apps = new LauncherApps();
    public UserManager users = new UserManager();
    public <T> T getSystemService(Class<T> cls){return cls.cast(cls==LauncherApps.class?(Object)apps:users);}
    public Context getResources(){return this;}
    public Context getDisplayMetrics(){return this;}
    public int densityDpi = 420;
    public Context getPackageManager(){return this;}
    public CharSequence getUserBadgedLabel(CharSequence text, UserHandle user){return user.id+":"+text;}
''')
stub('android.graphics.drawable.Drawable', '')
stub('android.content.pm.LauncherUserInfo', '''
    public UserHandle user;
    public String getUserType(){return user.id==3?"private":"work";}
''')
stub('android.content.pm.LauncherActivityInfo', '''
    private final UserHandle user;
    public LauncherActivityInfo(UserHandle user){this.user=user;}
    public UserHandle getUser(){return user;}
    public LauncherActivityInfo getComponentName(){return this;}
    public String getPackageName(){return "org.example";}
    public CharSequence getLabel(){return "Mail";}
    public Drawable getBadgedIcon(int dpi){return LauncherApps.app;}
''')
stub('android.content.pm.ShortcutInfo', '''
    final UserHandle user; final String id;
    public ShortcutInfo(UserHandle user,String id){this.user=user;this.id=id;}
    public CharSequence getShortLabel(){return id.equals("write:a/b")?null:"Read";}
    public CharSequence getLongLabel(){return "Compose";}
    public UserHandle getUserHandle(){return user;}
    public boolean isEnabled(){return !id.equals("off");}
    public String getPackage(){return "org.example";}
    public String getId(){return id;}
''')
stub('android.content.pm.LauncherApps', '''
    public static final UserHandle home=new UserHandle(0), work=new UserHandle(2), hidden=new UserHandle(3);
    public static List<UserHandle> profiles=Arrays.asList(home, work, hidden);
    public static Drawable app = new Drawable(), deep = new Drawable();
    public boolean permitted=true, noIcon=false, removed=false;
    public int queries=0, starts=0, catalogs=0, icons=0;
    public List<UserHandle> getProfiles(){return profiles;}
    public LauncherUserInfo getLauncherUserInfo(UserHandle u){
        LauncherUserInfo info=new LauncherUserInfo();info.user=u;return info;
    }
    public boolean hasShortcutHostPermission(){return permitted;}
    public List<LauncherActivityInfo> getActivityList(String pkg,UserHandle u){
        catalogs++;
        return Arrays.asList(new LauncherActivityInfo(hidden),new LauncherActivityInfo(u));
    }
    public List<ShortcutInfo> getShortcuts(ShortcutQuery q,UserHandle u){
        assert u!=hidden && permitted && q.flags==7;
        queries++;
        if(q.pkg!=null) assert q.pkg.equals("org.example") && q.ids.equals(Arrays.asList("write:a/b"));
        if(removed)return null;
        return Arrays.asList(new ShortcutInfo(u,"off"), new ShortcutInfo(u,"read"),
            new ShortcutInfo(hidden,"leak"), new ShortcutInfo(u,"write:a/b"),new ShortcutInfo(u,"read"));
    }
    public Drawable getShortcutBadgedIconDrawable(ShortcutInfo si,int dpi){
        assert dpi==420 && si.user==work && si.id.equals("write:a/b");
        icons++;
        return noIcon?null:deep;
    }
    public void startShortcut(String pkg,String id,Object bounds,Object options,UserHandle user){
        assert pkg.equals("org.example") && id.equals("write:a/b") && user==work;
        starts++;
    }
    public static class ShortcutQuery {
        public static final int FLAG_MATCH_DYNAMIC=1, FLAG_MATCH_MANIFEST=2, FLAG_MATCH_PINNED=4;
        int flags; String pkg; List<String> ids;
        public ShortcutQuery setPackage(String p){pkg=p;return this;}
        public ShortcutQuery setShortcutIds(List<String> i){ids=i;return this;}
        public ShortcutQuery setQueryFlags(int n){flags=n;return this;}
    }
''')
stub('app.lawnchair.personal.CheckSystem', '''
    public static void main(String[] args) {
        android.content.Context c=new android.content.Context();
        List<String> names=new ArrayList<>(); List<QuickAction> actions=new ArrayList<>();
        List<LauncherActivityInfo> owners=new ArrayList<>();
        List<ShortcutInfo> shortcuts=new ArrayList<>();
        assert QuickSystem.list(c,(action,publisher,name,owner,shortcut)->{
            actions.add(action); names.add(publisher+" · "+name); owners.add(owner); shortcuts.add(shortcut);
            assert owner.getUser()==shortcut.getUserHandle();
        });
        assert c.apps.catalogs==2 && c.apps.icons==0;
        assert QuickSystem.icon(c,c.apps,shortcuts.get(3),owners.get(3))==LauncherApps.deep;
        c.apps.noIcon=true;
        assert QuickSystem.icon(c,c.apps,shortcuts.get(3),owners.get(3))==LauncherApps.app;
        assert QuickSystem.icon(c,c.apps,shortcuts.get(3),owners.get(0))==null;
        assert c.apps.catalogs==2 && c.apps.queries==2 && c.apps.icons==3;
        c.apps.noIcon=false;
        assert names.equals(Arrays.asList("0:Mail · Read","0:Mail · Compose","2:Mail · Read","2:Mail · Compose"));
        assert c.apps.queries==2;
        QuickAction a=QuickAction.decode(0,actions.get(3).encode());
        assert a.serial==102;
        List<Drawable> icons=new ArrayList<>();
        QuickSystem.resolve(c,a,(name,icon)->{assert name.equals(names.get(3));icons.add(icon);});
        c.apps.noIcon=true;
        QuickSystem.resolve(c,a,(name,icon)->icons.add(icon));
        c.apps.removed=true;
        QuickSystem.resolve(c,a,(name,icon)->icons.add(icon));
        assert icons.equals(Arrays.asList(LauncherApps.deep, LauncherApps.app));
        c.apps.removed=false;
        assert QuickSystem.launch(c,a);
        for(long serial: new long[]{103,999})
            assert !QuickSystem.launch(c,QuickAction.shortcut(serial,a.packageName,a.shortcutId));
        c.users.locked=true;
        assert !QuickSystem.launch(c,a);
        c.users.locked=false;c.users.paused=true;
        assert !QuickSystem.launch(c,a);
        c.users.paused=false;c.apps.permitted=false;
        assert !QuickSystem.launch(c,a);
        assert !QuickSystem.list(c,(action,publisher,name,owner,shortcut)->{throw new AssertionError();});
        assert c.apps.starts==1 && c.apps.queries==5;
        Build.VERSION.SDK_INT=26;
        c.apps.permitted=true;
        assert QuickSystem.launch(c,a);
        System.out.println("System shortcuts, profile isolation, icon fallback, withdrawal and host permission OK");
    }
''')
subprocess.run(['javac', '-d', root, base / 'QuickSystem.java', base / 'QuickAction.java',
                *root.rglob('*.java')], check=True)
subprocess.run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.CheckSystem'], check=True)
