"""Check per-icon Peek bindings. Optionally verify the listener DEX or full APK."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile


def java(tmp):
    source = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal/SwipeWidget.java'

    def stub(name, code):
        (tmp / (name + '.java')).write_text(code)

    stub('View', '''package android.view; public class View {
        public Object tag;
        public Object getTag() { return tag; }
    }''')
    stub('SharedPreferences', '''package android.content;
        import java.util.*;
        public class SharedPreferences {
            public Map<String,Object> data = new HashMap<>();
            public int getInt(String key,int fallback) { return (Integer)data.getOrDefault(key,fallback); }
            public Map<String,?> getAll() { return new HashMap<>(data); }
            public SharedPreferences edit() { return this; }
            public SharedPreferences remove(String key) { data.remove(key); return this; }
            public void apply() {}
        }''')
    stub('Launcher', '''package com.android.launcher3;
        public class Launcher { public Launcher getApplicationContext() { return this; } }''')
    stub('WorkspaceItemInfo', '''package com.android.launcher3.model.data;
        public class WorkspaceItemInfo {
            public int itemType=0,container=-100,id=7;
            public Integer user=13;
            public boolean disabled;
            public boolean isDisabled() { return disabled; }
            public WorkspaceItemInfo getTargetComponent() { return this; }
            public String flattenToString() { return "dial/dial.Home"; }
        }''')
    stub('AppWidgetHost', '''package android.appwidget;
        import java.util.*;
        public class AppWidgetHost {
            public static final List<Integer> released=new ArrayList<>();
            public static boolean unavailable;
            public AppWidgetHost(Object context,int host) { assert host==3405; }
            public int[] getAppWidgetIds() {
                if (unavailable) throw new SecurityException();
                return new int[]{101,102,103,104,105};
            }
        }''')
    stub('AppWidgetProviderInfo', '''package android.appwidget;
        public class AppWidgetProviderInfo {}''')
    stub('DockWidgets', '''package app.lawnchair.hotseat;
        import android.appwidget.*;
        import android.content.SharedPreferences;
        public class DockWidgets {
            public static final DockWidgets INSTANCE=new DockWidgets();
            public final SharedPreferences state=new SharedPreferences();
            public SharedPreferences prefs(Object home) { return state; }
            public AppWidgetProviderInfo info(Object home,String key) {
                return state.getInt(key,0)==101 ? new AppWidgetProviderInfo() : null;
            }
            public CharSequence labelForProvider(Object home,AppWidgetProviderInfo provider) {
                assert provider!=null;
                return new StringBuilder("Calls");
            }
            public void replace(Object home,AppWidgetHost host,String key,int value) {
                assert value==0;
                AppWidgetHost.released.add(state.getInt(key,0));
                state.data.remove(key);
            }
        }''')
    stub('PeekWidgets', '''package app.lawnchair.peek;
        import app.lawnchair.hotseat.DockWidgets;
        import com.android.launcher3.model.data.WorkspaceItemInfo;
        public class PeekWidgets {
            public static final PeekWidgets INSTANCE=new PeekWidgets();
            public boolean hasSwipeWidget(android.view.View v) {
                WorkspaceItemInfo item=(WorkspaceItemInfo)v.getTag();
                return DockWidgets.INSTANCE.state.getInt(
                    "peek_v4:icon:"+item.id+":"+item.user+":dial/dial.Home",0)>0;
            }
        }''')
    stub('Probe', '''package app.lawnchair.personal;
        import java.util.*;
        import android.appwidget.AppWidgetHost;
        import android.view.View;
        import com.android.launcher3.Launcher;
        import com.android.launcher3.model.data.WorkspaceItemInfo;
        import static app.lawnchair.personal.SwipeWidget.*;
        public class Probe {
            public static void main(String[] args) {
                Launcher home=new Launcher();
                WorkspaceItemInfo item=new WorkspaceItemInfo();
                View icon=new View();
                assert !enabled(icon) && !enabled(null) && !supported(null);
                icon.tag=item;
                assert supported(item) && !enabled(icon) && label(home,item)==null;
                String key="peek_v4:icon:7:13:dial/dial.Home";
                Map<String,Object> data=app.lawnchair.hotseat.DockWidgets.INSTANCE.state.data;
                data.put(key,101);
                data.put("peek_v4:icon:7:0:dial/dial.Home",102);
                data.put("peek_v4:icon:8:13:dial/dial.Home",103);
                data.put("peek_v4:folder:7:0",104);
                data.put("dock_widget_first",300);
                data.put("double_widget:13:dial/dial.Home:hold",301);
                data.put("double_widget:13:dial/dial.Home",302);
                assert "Calls".equals(label(home,item)) && enabled(icon);
                item.container=-101;
                assert supported(item) && enabled(icon) && id(home,item)==101;
                item.user=0;
                assert id(home,item)==102 && label(home,item)==null && enabled(icon);
                item.user=13;
                item.id=8;
                assert id(home,item)==103;
                item.id=-1;
                assert !supported(item);
                item.id=7;
                item.container=-103;
                assert !supported(item) && !enabled(icon) && id(home,item)==0;
                clear(home,item);
                item.container=4;
                assert !supported(item);
                item.container=-100;
                item.disabled=true;
                assert !supported(item);
                item.disabled=false;
                item.itemType=6;
                assert !supported(item);
                item.itemType=0;
                int before=id(home,item);
                assert before==101 && id(home,item)==before;
                data.put(key,105);
                assert id(home,item)>0 && id(home,item)!=before;
                Map<String,Object> expected=new HashMap<>(data);
                expected.remove(key);
                clear(home,item);
                clear(home,item);
                assert data.equals(expected) && !enabled(icon);
                // Shared, stale or unverifiable references are forgotten locally.
                for (int id : new int[]{104,103,300,301,101}) {
                    data.put(key,id);
                    AppWidgetHost.unavailable=id==101;
                    clear(home,item);
                    assert data.equals(expected);
                }
                assert AppWidgetHost.released.equals(Collections.singletonList(105));
                System.out.println("Swipe widget placement, profile, labels and scoped release OK");
            }
        }''')
    subprocess.run(['javac', '-d', tmp, source, *tmp.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Probe'], check=True)


def dex(tmp, path):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index):
        if path.suffix == '.dex':
            return subprocess.check_output([tool, '-d', path], encoding='utf8', errors='replace')
        with zipfile.ZipFile(path) as apk:
            file = Path(apk.extract(f'classes{index}.dex', tmp))
        try:
            return subprocess.check_output([tool, '-d', file], encoding='utf8', errors='replace')
        finally:
            file.unlink()

    def method(code, name, *steps):
        start = code.index(name + ':(')
        body = code[start:code.index('      catches ', start)]
        for step in steps:
            assert step in body, (name, step)
            body = body.split(step, 1)[1]

    listener = dump(9)
    prefix = 'app.lawnchair.gestures.IconGestureListener.'
    check = 'PhoneFavorites;.swipeEnabled:(Landroid/view/View;)Z'
    show = 'PhoneFavorites;.showSwipe:(Landroid/view/View;)Z'
    assert listener.count(check) == 3 and listener.count(show) == 1
    method(listener, prefix + 'hasAnyGestureConfigured', '.hasSwipeWidget:', check)
    method(listener, prefix + 'hasGestureConfigured', '.SWIPE_UP:', 'if-ne ', '.hasSwipeWidget:', check)
    method(listener, prefix + 'handleGesture', '.SWIPE_UP:', 'if-ne ', check, 'move-result v4',
           'if-nez v4', '.hasSwipeWidget:', '.animateSwipe:', '.playToken:', 'if-eqz v4',
           show, 'return v1', 'WidgetWindow;.showForIcon:', 'return v1', '.resolveGesture:')
    if path.suffix != '.dex':
        peek = dump(14)
        method(peek, 'app.lawnchair.peek.PeekWidgets.iconKey', '.id:', '.user:', '.hashCode:',
               '.flattenToString:', 'peek_v4:icon:')
        method(peek, 'app.lawnchair.peek.PeekWidgets.configureIcon', '-100 ', '-101 ', '.iconKey:', '.open$lawnchair:')
        helpers = dump(25)
        for name in ('swipeEnabled', 'showSwipe'):
            assert f'app.lawnchair.personal.PhoneFavorites.{name}:(Landroid/view/View;)Z' in helpers
        method(helpers, 'app.lawnchair.personal.SwipeWidget.clear', '3405 ', '.getAppWidgetIds:', '.replace:')
    print('Native swipe recognizer, phone priority and widget fallback verified')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as temp:
        java(Path(temp))
        if len(sys.argv) > 1:
            dex(Path(temp), Path(sys.argv[1]))
