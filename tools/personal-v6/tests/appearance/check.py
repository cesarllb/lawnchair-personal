"""Exercise real dock migration and editor events against in-memory v6 stores."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
source = here.parents[1] / 'dock/java/app/lawnchair/personal/DockStyle.java'

with TemporaryDirectory() as out:
    def stub(qualified, body):
        f = Path(out, *qualified.split('.')).with_suffix('.java')
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text('package ' + qualified.rsplit('.', 1)[0] + ';\n' + body)

    stub('android.content.SharedPreferences', '''
import java.util.*;
public class SharedPreferences {
    public final Map<String,Object> data = new HashMap<>();
    public Map<String,?> getAll() { return data; }
    public boolean contains(String key) { return data.containsKey(key); }
    public boolean getBoolean(String key,boolean def) { return (Boolean)data.getOrDefault(key,def); }
    public int getInt(String key,int def) { return (Integer)data.getOrDefault(key,def); }
    public Editor edit() { return new Editor(); }
    public class Editor {
        private final Map<String,Object> next = new HashMap<>();
        public Editor putInt(String k,int v) { next.put(k,v); return this; }
        public Editor putBoolean(String k,boolean v) { next.put(k,v); return this; }
        public void apply() { data.putAll(next); }
    }
}''')
    stub('android.content.Context', '''
public class Context {
    public static final int MODE_PRIVATE = 0;
    public final SharedPreferences legacy = new SharedPreferences(), fx = new SharedPreferences();
    public SharedPreferences getSharedPreferences(String name,int flags) {
        assert "home_effects_v5".equals(name) && flags == 0;
        return fx;
    }
    public Context getApplicationContext() { return this; }
}''')
    stub('app.lawnchair.preferences.PreferenceManager', '''
import android.content.*;
public class PreferenceManager {
    private Context ctx;
    public static PreferenceManager getInstance(Context c) {
        PreferenceManager pm = new PreferenceManager();
        pm.ctx = c;
        return pm;
    }
    public SharedPreferences getSp() { return ctx.legacy; }
}''')
    stub('app.lawnchair.ui.preferences.visual.Finish', '''
public class Finish {
    public final int mode, tint, radius;
    public Finish(int m,int t,int r) { mode=m; tint=t; radius=r; }
}''')
    stub('app.lawnchair.ui.preferences.visual.SurfaceEffects', '''
import java.util.Map;
import android.content.Context;
public class SurfaceEffects {
    public static final SurfaceEffects INSTANCE = new SurfaceEffects();
    public void save(Context c, Map<String,Finish> data) {
        assert data.size() == 1;
        Finish f = data.get("dock");
        c.fx.edit().putInt("dock", f.mode).putInt("dock_tint", f.tint)
            .putInt("dock_radius", f.radius).putInt("revision",c.fx.getInt("revision",0)+1).apply();
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', out, *Path(out).rglob('*.java'),
         source, here / 'CheckAppearance.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckAppearance'], check=True)
