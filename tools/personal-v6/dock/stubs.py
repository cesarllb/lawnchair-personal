"""Compile-time v6 Kotlin/Compose signatures. None of these go into classes25.dex."""
from pathlib import Path
import sys

def define(package, name, body, kind='class'):
    directory = Path(sys.argv[1]) / package.replace('.', '/')
    directory.mkdir(exist_ok=True, parents=True)
    file = directory / (name.split('<')[0].split()[0] + '.java')
    file.write_text(f'package {package}; public {kind} {name} {{ {body} }}\n')

def interface(package, name, methods=''):
    define(package, name, methods, 'interface')

define('kotlin', 'Unit', 'public static Unit INSTANCE;')
interface('kotlin.jvm.functions', 'Function0<R>', 'R invoke();')
interface('kotlin.jvm.functions', 'Function1<A,R>', 'R invoke(A a);')
interface('kotlin.jvm.functions', 'Function2<A,B,R>', 'R invoke(A a,B b);')
interface('kotlin.ranges', 'ClosedRange<T>')
define('kotlin.ranges', 'IntRange implements ClosedRange<Integer>', 'public IntRange(int start,int end) {}')

runtime = 'androidx.compose.runtime'
interface(runtime, 'State<T>', 'T getValue();')
interface(runtime, 'MutableState<T> extends State<T>', 'void setValue(T value);')
define(runtime, 'CompositionLocal', '')
define(runtime, 'ProvidableCompositionLocal extends CompositionLocal', '')
interface(runtime, 'Composer', '''
    Object consume(CompositionLocal local);
    void startReplaceGroup(int key);
    void endReplaceGroup();
    Object rememberedValue();
    void updateRememberedValue(Object value);
''')
interface('androidx.compose.ui', 'Modifier')
define('androidx.compose.ui.platform', 'AndroidCompositionLocals_androidKt',
       'public static native androidx.compose.runtime.ProvidableCompositionLocal getLocalContext();'
       'public static native androidx.compose.runtime.ProvidableCompositionLocal getLocalConfiguration();')
interface(runtime, 'MutableIntState', 'int getIntValue(); void setIntValue(int value);')
define(runtime, 'SnapshotIntStateKt', 'public static native MutableIntState mutableIntStateOf(int value);')
define(runtime, 'EffectsKt', '''
    public static native void SideEffect(kotlin.jvm.functions.Function0<kotlin.Unit> block, Composer composer, int changed);
''')
define(runtime + '.saveable', 'RememberSaveableKt', '''
    public static native <T> T rememberSaveable(Object[] inputs, kotlin.jvm.functions.Function0<T> init,
        androidx.compose.runtime.Composer composer, int changed);
''')
define('app.lawnchair.ui.preferences.destinations', 'DockPreferencesKt', '''
    public static native void preferenceTabRow(int active, kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer,Integer,kotlin.Unit> tabs,
        androidx.compose.runtime.Composer composer);
    public static native void preferenceTab(boolean active, kotlin.jvm.functions.Function0<kotlin.Unit> click,
        kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer,Integer,kotlin.Unit> text, androidx.compose.runtime.Composer composer);
    public static native void preferenceTabText(String label, androidx.compose.runtime.Composer composer);
''')
prefs = 'app.lawnchair.preferences'
define(prefs, 'BasePreferenceManager', 'public native android.content.SharedPreferences getSp();')
define(prefs, 'PreferenceManager extends BasePreferenceManager',
       'public static native PreferenceManager getInstance(android.content.Context context);')
interface(prefs, 'PreferenceAdapter<T>', 'androidx.compose.runtime.State<T> getState(); void onChange(T value);')
define(prefs, 'PreferenceAdapterImpl<T> implements PreferenceAdapter<T>', '''
    public PreferenceAdapterImpl(kotlin.jvm.functions.Function0<T> get, kotlin.jvm.functions.Function1<T,kotlin.Unit> set) {}
    public native androidx.compose.runtime.State<T> getState();
    public native void onChange(T value);
''')
define('app.lawnchair.ui.preferences.visual', 'Finish', 'public Finish(int mode,int tint,int strength) {} '
       'public native int getOpacity(); public native int getMode(); public native int getRadius();')

controls = 'app.lawnchair.ui.preferences.components.controls'
define(controls, 'ListPreferenceEntry<T>', '''
    public ListPreferenceEntry(T value, boolean enabled, kotlin.jvm.functions.Function2 widget,
            kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer,Integer,String> label) {}
''')
for name, signature in {
    'ListPreference': 'app.lawnchair.preferences.PreferenceAdapter a, java.util.List entries, String label, androidx.compose.ui.Modifier m, boolean enabled, String desc, kotlin.jvm.functions.Function2 end',
    'SliderPreference': 'String label, app.lawnchair.preferences.PreferenceAdapter a, kotlin.ranges.ClosedRange range, int step, boolean percentage, String unit, boolean enabled',
    'SwitchPreference': 'app.lawnchair.preferences.PreferenceAdapter a, String label, androidx.compose.ui.Modifier m, String desc, boolean enabled, kotlin.jvm.functions.Function0 longPress',
}.items():
    define(controls, name + 'Kt', f'public static native void {name}({signature},androidx.compose.runtime.Composer composer,int changed,int defaults);')
define('app.lawnchair.qsb', 'LawnQsbLayout',
       'public static native void activatePill(android.content.Context context,boolean edit);'
       'public static native void activateQuick(android.content.Context context);')
define('app.lawnchair.qsb.providers', 'Google', '''
    public static Google INSTANCE;
    public native int getIcon();
    public native android.content.Intent createSearchIntent();
    public native android.content.Intent createWebsiteIntent();
''')
