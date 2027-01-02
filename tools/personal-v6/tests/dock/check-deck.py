"""Check actual provider selection, fan order and all icon catalog paths on the JVM."""
from pathlib import Path
import subprocess
import tempfile

base = Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal'
sources = {
    "android.os.UserHandle": "public record UserHandle(int id) {}",
    "android.util.Pair": """public record Pair<A,B>(A a,B b) {
        public static <A,B> Pair<A,B> create(A a,B b){return new Pair<>(a,b);}
    }""",
    "android.content.Context": """public class Context {
        public android.content.pm.LauncherApps apps=new android.content.pm.LauncherApps();
        public <T> T getSystemService(Class<T> c){return c.cast(apps);}
        public android.content.pm.PackageManager getPackageManager(){return new android.content.pm.PackageManager();}
        public Context getResources(){return this;}
        public Context getDisplayMetrics(){return this;}
        public float density=3;
    }""",
    "android.content.pm.PackageManager": """public class PackageManager {
        public static class NameNotFoundException extends Exception {}
        public Drawable getUserBadgedIcon(Drawable raw,UserHandle user){return new Drawable(raw.name+user.id());}
        public CharSequence getUserBadgedLabel(CharSequence raw,UserHandle user){return raw.toString()+user.id();}
    }""",
    "android.content.pm.ApplicationInfo": """public class ApplicationInfo {
        String pkg;
        public int flags, icon=1;
        public boolean enabled=true;
        public static final int FLAG_SUSPENDED=1;
        ApplicationInfo(String p){pkg=p;}
        public Drawable loadUnbadgedIcon(PackageManager m){return new Drawable(pkg);}
        public String loadLabel(PackageManager m){return pkg;}
    }""",
    "android.content.pm.LauncherApps": """public class LauncherApps {
        public List<String> reads=new ArrayList<>();
        public ApplicationInfo getApplicationInfo(String pkg,int flags,UserHandle user)
                throws PackageManager.NameNotFoundException {
            assert user.id()>=0;
            reads.add(pkg+user.id());
            if(pkg.equals("gone"))throw new PackageManager.NameNotFoundException();
            return new ApplicationInfo(pkg);
        }
    }""",
    "android.appwidget.AppWidgetProviderInfo": """public class AppWidgetProviderInfo {
        String pkg;
        int id;
        public AppWidgetProviderInfo provider=this;
        public AppWidgetProviderInfo(String p,int user){pkg=p;id=user;}
        public String getPackageName(){return pkg;}
        public UserHandle getProfile(){return new UserHandle(id);}
        public Drawable loadIcon(android.content.Context c,int x){throw new AssertionError("provider icon");}
    }""",
    "app.lawnchair.hotseat.DockWidgets": """public class DockWidgets {
        public static DockWidgets INSTANCE=new DockWidgets();
        public Object prefs(android.content.Context c){return this;}
        public android.appwidget.AppWidgetProviderInfo info(android.content.Context c,String key){
            int i=Integer.parseInt(key);
            return new android.appwidget.AppWidgetProviderInfo(
                    new String[]{"mail","gone","lock","music","mail","clock"}[i],
                    new int[]{0,0,-1,0,1,0}[i]);
        }
    }""",
    "android.graphics.Canvas": """public class Canvas {
        public static List<String> draws=new ArrayList<>();
        public Canvas(Bitmap b){}
        public int save(){return 1;}
        public void translate(float x,float y){}
        public void rotate(float a,float x,float y){}
        public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p){}
        public void restoreToCount(int m){}
    }""",
    "android.graphics.Paint": """public class Paint {
        public static int ANTI_ALIAS_FLAG=1;public Paint(int n){} public void setColor(int c){}
    }""",
    "android.graphics.Path": """public class Path {
        public enum Direction {CW}
        public void moveTo(Object... a){} public void lineTo(Object... a){} public void close(){}
        public void addArc(Object... a){} public void arcTo(Object... a){} public void addCircle(Object... a){}
        public void addOval(Object... a){} public void addRoundRect(Object... a){}
        public void quadTo(Object... a){} public void cubicTo(Object... a){}
    }""",
    "android.graphics.Rect": "public class Rect {}",
    "android.graphics.Bitmap": """public class Bitmap {
        public enum Config{ARGB_8888}
        public static Bitmap createBitmap(int w,int h,Config c){assert w==h&&w==96;return new Bitmap();}
    }""",
    "android.graphics.drawable.BitmapDrawable": """public class BitmapDrawable extends Drawable {
        public BitmapDrawable(Object r,android.graphics.Bitmap b){super("stack");}
    }""",
    "android.graphics.drawable.Drawable": """public class Drawable {
        public String name;
        public Drawable(String n){name=n;}
        public void draw(android.graphics.Canvas c){c.draws.add(name);}
        public android.graphics.Rect copyBounds(){return null;}
        public void setBounds(int a,int b,int c,int d){}
        public void setBounds(android.graphics.Rect r){}
    }""",
    "app.lawnchair.personal.Probe": """
class QuickWidgetGroup {
    static List<Integer> data;
    QuickWidgetGroup(Object prefs,int slot){assert slot==7;}
    List<Integer> items(){return data;}
    String key(int i){return String.valueOf(i);}
}
class QuickShortcuts {interface AppReceiver {void loaded(CharSequence label,Drawable icon);}}
class QuickSystem {static boolean active(Object c,Object apps,UserHandle user){return user.id()>=0;}}
public class Probe {
    static String result;
    static void check(List<Integer> widgets,String expected,String... drawn){
        android.graphics.Canvas.draws.clear();
        QuickWidgetGroup.data=widgets;
        android.content.Context c=new android.content.Context();
        result=null;
        QuickDeck.load(c,7,(name,image)->result=name+"/"+image.name);
        assert Objects.equals(result,expected):result;
        assert android.graphics.Canvas.draws.equals(List.of(drawn)):android.graphics.Canvas.draws;
        assert Collections.frequency(c.apps.reads,"mail0")<=1;
    }
    public static void main(String[] argv){
        check(List.of(1,2),null);
        check(List.of(2,0,0),"mail0/mail0");
        check(List.of(3,0),"music0 · mail0/stack","mail0","music0");
        check(List.of(0,0,1,2,3,4,5),"mail0 · music0 · mail1/stack","mail1","music0","mail0");
        for(QuickAction.Icon mark:QuickAction.Icon.values())
            if(mark!=QuickAction.Icon.AUTO) QuickMark.path(mark.name());
        System.out.println("QuickDeck OK: distinct provider apps, profiles, missing entries, fan limit and icon paths");
    }
}"""
}
with tempfile.TemporaryDirectory(prefix='quick-deck-') as temp:
    out = Path(temp)
    for key, body in sources.items():
        pkg, name = key.rsplit('.', 1)
        (out / (name + '.java')).write_text('package ' + pkg + ';\nimport java.util.*;'
            'import android.os.UserHandle;import android.graphics.drawable.Drawable;\n' + body)
    subprocess.run(['javac', '-d', out, *out.glob('*.java'), base/'QuickAction.java',
                    base/'QuickDeck.java', base/'QuickMark.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.Probe'], check=True)
