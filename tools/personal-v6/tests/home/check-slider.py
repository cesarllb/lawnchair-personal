"""Run the desktop slider's JVM checks. An optional APK verifies all three entry points."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
from zipfile import ZipFile


JAVA = Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal'


def jvm(root):
    def source(name, body):
        package, cls = name.rsplit('.', 1)
        (root / (cls + '.java')).write_text('package ' + package + ';\n' + body, encoding='utf-8')

    source('android.content.Context', '''
public class Context {
    public final SharedPreferences store = new SharedPreferences();
}''')
    source('android.content.SharedPreferences', '''
public class SharedPreferences {
    public final java.util.Map<String,Object> values = new java.util.HashMap<>();
    public int writes;
    public String getString(String key, String absent) {
        return (String)values.getOrDefault(key, absent);
    }
    public Editor edit() { return new Editor(); }
    public final class Editor {
        String name, value;
        public Editor putString(String key, String data) { name=key; value=data; return this; }
        public void apply() { values.put(name, value); writes++; }
    }
}''')
    source('app.lawnchair.personal.QuickShortcuts', '''
class QuickShortcuts {
    static android.content.SharedPreferences prefs(android.content.Context c) { return c.store; }
}''')
    source('app.lawnchair.personal.CheckSlider', r'''
import android.content.Context;
import java.util.Collections;
import static app.lawnchair.personal.SliderConfig.*;

public class CheckSlider {
    static final QuickAction personal = QuickAction.app(0, "com.test/com.test.App");
    static final QuickAction work = QuickAction.app(21, personal.component);
    static final QuickAction shortcut = QuickAction.shortcut(21, "com.test", "a:b\nMúsica / 個人");

    static void defaults(SliderConfig config) {
        assert !config.enabled && config.avoidDock && config.edge == TOP && config.length == 100;
        assert config.position == 50 && config.items.isEmpty();
    }

    static void rejected(Context c, SliderConfig draft) {
        int n = c.store.writes;
        Object before = c.store.values.get(KEY);
        assert !draft.save(c);
        assert c.store.writes == n && c.store.values.get(KEY) == before;
    }

    static void persistence() {
        assert TOP == 0 && RIGHT == 1 && BOTTOM == 2 && LEFT == 3 && LIMIT == 32;
        assert "desktop_slider_v1".equals(KEY);
        Context c = new Context();
        c.store.values.put("slot_count", "8");
        SliderConfig draft = load(c), cancelled = load(c);
        defaults(draft);
        cancelled.items.add(work);
        cancelled.enabled = true;
        defaults(load(c));
        assert c.store.writes == 0;
        draft.enabled = true;
        rejected(c, draft); // A visible rail always has at least one target.
        draft.items.add(personal);
        draft.items.add(work);
        draft.items.add(shortcut);
        draft.edge = RIGHT;
        draft.avoidDock = false;
        draft.length = 25;
        draft.position = 100;
        assert draft.save(c) && c.store.writes == 1;
        assert c.store.values.size() == 2 && "8".equals(c.store.values.get("slot_count"));
        String raw = "1:1:1:25:100:0\n"+personal.encode()+"\n"+work.encode()+"\n"+shortcut.encode();
        assert raw.equals(c.store.values.get(KEY)) && !raw.contains("Música");
        rejected(c, cancelled); // A stale sheet must not replace a newer save.
        SliderConfig next = load(c);
        assert next.enabled && !next.avoidDock && next.edge == RIGHT && next.length == 25 && next.position == 100;
        assert next.items.size() == 3 && next.items.get(0).serial == 0 && next.items.get(1).serial == 21;
        assert next.items.get(2).shortcutId.equals(shortcut.shortcutId);
        Collections.swap(next.items, 0, 2);
        next.items.remove(1);
        next.enabled = false;
        next.avoidDock = true;
        for (int edge=TOP; edge<=LEFT; edge++) {
            next.edge = edge;
            next.position = 0;
            assert next.save(c);
            SliderConfig copy = load(c);
            assert !copy.enabled && copy.avoidDock && copy.edge == edge && copy.position == 0;
            assert copy.items.size() == 2 && copy.items.get(0).encode().equals(shortcut.encode());
            assert copy.items.get(1).encode().equals(personal.encode());
        }
        next.items.clear();
        assert next.save(c) && load(c).items.isEmpty();
        for (int i=0; i<LIMIT; i++) next.items.add(QuickAction.app(i, personal.component));
        next.enabled = true;
        assert next.save(c);
        for (int i=0; i<LIMIT; i++) assert load(c).items.get(i).serial == i;
        next.items.add(QuickAction.app(LIMIT, personal.component));
        rejected(c, next);
        next.items.remove(LIMIT);
        for (QuickAction invalid : new QuickAction[]{personal, QuickAction.of(QuickAction.Kind.ADD),
                QuickAction.of(QuickAction.Kind.WIDGETS), QuickAction.of(QuickAction.Kind.CLOCK),
                QuickAction.app(5, "pkg/One\nAPP:5:pkg/Two"), QuickAction.app(5, "pkg/Two\r")}) {
            next.items.set(LIMIT-1, invalid);
            rejected(c, next);
        }
        next.items.set(LIMIT-1, shortcut);
        next.length = 24; rejected(c, next);
        next.length = 101; rejected(c, next);
        next.length = 80;
        next.position = -1; rejected(c, next);
        next.position = 101; rejected(c, next);
        next.position = 50;
        next.edge = -1; rejected(c, next);
        next.edge = 4; rejected(c, next);
        assert load(c).items.size() == LIMIT;
    }

    static void corrupt() {
        String app = "\n"+personal.encode(), full = "1:1:2:100:50:1";
        StringBuilder excess = new StringBuilder(full);
        for (int i=0; i<=LIMIT; i++) excess.append('\n').append(QuickAction.app(i, personal.component).encode());
        for (Object invalid : new Object[]{true, "", "1:0:3", full, full+app+"\n", full+app+app,
                full+"\nWIDGETS", full+"\nSHORTCUT:0:pkg:?", full+"\nAPP:-1:pkg/App",
                full+"\nAPP:001:pkg/App", full+"\nAPP:1:noactivity", full+"\nGOOGLE",
                "2:1:1:100:50:1"+app, "1:2:0:100:50:1"+app, "1:1:4:100:50:1"+app,
                "1:1:2:24:0:1"+app, "1:1:2:25:101:0"+app, "1:1:2:25:0:2"+app,
                excess.toString(), full+"\nAPP:0:pkg/"+new String(new char[65536]).replace('\0','x')}) {
            Context c = new Context();
            c.store.values.put(KEY, invalid);
            SliderConfig config = load(c);
            defaults(config);
            assert c.store.writes == 0;
            config.items.add(work);
            config.enabled = true;
            assert config.save(c) && load(c).items.get(0).serial == 21;
        }
    }

    static int geometry() {
        int checks = 0;
        // Coordinates already exclude system insets and, optionally, the dock.
        for (int[] area : new int[][]{
                {0,0,390,844,56,104}, {18,41,373,654,56,104}, {133,67,2285,913,154,286},
                {0,12,321,252,48,48}, {20,13,76,69,56,104}, {23,9,98,123,56,104}}) {
            int l=area[0], t=area[1], r=area[2], b=area[3], thick=area[4], min=area[5];
            for (int edge=TOP; edge<=LEFT; edge++) {
                boolean side = edge == LEFT || edge == RIGHT;
                int available = side ? b-t : r-l;
                int previousSpan = -1;
                for (int length=25; length<=100; ++length) {
                    int previousStart = -1;
                    for (int position=0; position<=100; ++position) {
                        SliderBounds rail = SliderBounds.place(edge,length,position,l,t,r,b,thick,min);
                        assert rail != null && rail.left >= l && rail.top >= t && rail.right <= r && rail.bottom <= b;
                        int w=rail.right-rail.left, h=rail.bottom-rail.top;
                        assert (side ? w : h) == thick;
                        assert edge == TOP ? rail.top == t : edge == RIGHT ? rail.right == r
                                : edge == BOTTOM ? rail.bottom == b : rail.left == l;
                        int span = side ? h : w;
                        int offset = side ? rail.top-t : rail.left-l;
                        assert span >= Math.min(available,min) && span <= available;
                        assert span >= previousSpan && offset >= previousStart;
                        assert Math.abs(span-Math.min(available,Math.max(min,available*length/100.0))) <= 0.501;
                        assert Math.abs(offset-(available-span)*position/100.0) <= 0.501;
                        if (position == 0 || length == 100) assert offset == 0;
                        if (position == 100 || length == 100) assert span+offset == available;
                        previousStart = offset;
                        previousSpan = span;
                        ++checks;
                    }
                }
                assert SliderBounds.place(edge,100,50,l,t,l+thick-1,b,thick,min) == null;
                assert SliderBounds.place(edge,100,50,l,t,r,t+thick-1,thick,min) == null;
                assert SliderBounds.place(edge,25,0,r,b,l,t,thick,min) == null;
            }
        }
        return checks;
    }

    public static void main(String[] args) {
        persistence();
        corrupt();
        System.out.println("Slider: app and shortcut profiles, draft safety, corrupt inputs, 32-item limit and "
                +geometry()+" placements OK");
    }
}''')
    files = [JAVA / (name + '.java') for name in ('QuickAction', 'SliderConfig', 'SliderBounds')]
    subprocess.run(['javac', '--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-d', root,
                    *files, *root.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.CheckSlider'], check=True)


def dex(root, apk):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
    personal = 'app.lawnchair.personal.'
    owner = 'Lapp/lawnchair/personal/'

    def read(index, prefix):
        # Read one DEX at a time. Only retain methods in the relevant classes.
        path = Path(apk.extract(f'classes{index}.dex', root))
        code = subprocess.check_output([tool, '-d', path], encoding='utf-8', errors='replace')
        path.unlink()
        pattern = r'\|\[[0-9a-f]+\] (' + re.escape(prefix) + r'[^\n]*:\([^\n]*)\n(.*?)      catches '
        methods = dict(re.findall(pattern, code, flags=re.S))
        assert methods, (index, prefix)
        return methods

    def one(methods, name):
        matches = [v for k, v in methods.items() if k.startswith(name + ':(')]
        assert len(matches) == 1, (name, len(matches))
        return matches[0]

    helpers = read(25, personal + 'Slider')

    def hook(methods, target):
        # Cross-check the full method descriptor, including Compose/Kotlin return types.
        cls, name = target.split('.')
        call = re.escape(owner + cls + ';.' + name + ':')
        matches = [(method, sig) for method, body in methods.items()
                   for sig in re.findall(r'invoke-static[^\n]*?' + call + r'(\([^)]*\)[^\s,]+)', body)]
        assert len(matches) == 1, (target, matches)
        caller, descriptor = matches[0]
        assert personal + target + ':' + descriptor in helpers, (target, descriptor)
        return caller, descriptor

    launcher = 'app.lawnchair.LawnchairLauncher'
    home = read(17, launcher + '.')
    caller, desc = hook(home, 'SliderRail.install')
    assert caller == launcher + '.onCreate:(Landroid/os/Bundle;)V'
    assert desc == '(Lcom/android/launcher3/Launcher;)V'
    assert home[caller].index('invoke-super') < home[caller].index('SliderRail;.install:')

    style = 'app.lawnchair.ui.popup.HomeStyleSheetKt.'
    caller, _ = hook(read(5, style), 'SliderEntry.add')
    assert caller.startswith(style + 'showHomeStyleSheet')

    prefs = 'app.lawnchair.ui.preferences.destinations.HomeScreenPreferencesKt.'
    settings = read(14, prefs)
    caller, desc = hook(settings, 'SliderEntry.settings')
    assert caller.startswith(prefs + 'sliderSettings:(') and desc.startswith('()')
    assert any('HomeScreenPreferencesKt;.sliderSettings:' in body for method, body in settings.items()
               if method.startswith(prefs + 'HomeScreenPreferences'))
    assert 'AndroidView' in settings[caller]

    rail = '\n'.join(body for method, body in helpers.items() if method.startswith(personal + 'SliderRail'))
    entry = '\n'.join(body for method, body in helpers.items() if method.startswith(personal + 'SliderEntry'))
    show = 'show:(Landroid/view/View;Z)V'
    assert personal + 'SliderEditor.' + show in helpers
    for body in (rail, entry):
        assert owner + 'SliderEditor;.' + show in body
    bounds = 'place:(IIIIIIIII)Lapp/lawnchair/personal/SliderBounds;'
    assert personal + 'SliderBounds.' + bounds in helpers and owner + 'SliderBounds;.' + bounds in rail
    assert 'SliderConfig;.load:' in rail
    assert ".registerCallback:" in rail and ".unregisterCallback:" in rail
    assert "QuickShortcuts;.launch:" in rail and "QuickShortcuts;.resolve:" in rail
    assert "HorizontalScrollView;" in rail and "Landroid/widget/ScrollView;" in rail
    assert 'QuickShortcuts;.editable:' in one(helpers, personal + 'SliderEditor.show')
    commit = one(helpers, personal + 'SliderEditor.commit')
    assert commit.index('QuickShortcuts;.editable:') < commit.index('SliderConfig;.save:')
    assert 'QuickPicker;.show:' in one(helpers, personal + 'SliderEditor.pick')
    assert 'SharedPreferences$Editor;.apply:' in one(helpers, personal + 'SliderConfig.save')
    print('Slider APK: Home, Personalize, Settings, geometry, edit lock and picker linked in DEX 5/14/17/25')


if __name__ == '__main__':
    with TemporaryDirectory() as directory:
        root = Path(directory)
        jvm(root)
        for path in sys.argv[1:]:
            with ZipFile(path) as package:
                dex(root, package)
