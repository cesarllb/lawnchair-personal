"""Minimal compile-time signatures for v6. These classes are never packaged."""
from pathlib import Path
import sys
base = Path(sys.argv[1]) / 'app/lawnchair/studio'
base.mkdir(exist_ok=True, parents=True)
members = {
    'Scene': 'public Scene(int w, int h, int page, java.util.List<?> items) {} public native int getWidth(); public native int getHeight(); public native int getPage(); public native java.util.List<Target> getTargets();',
    'Design': 'public Design(Art art, int seed, int color, int density, int shape, int movement, Motion motion, boolean gradient, int opacity) {} public native Art getArt(); public native boolean getGradient(); public native Motion getMotion(); public native int getColor(); public native int getSeed(); public native int getDensity(); public native int getShape(); public native int getMovement(); public native int getOpacity();',
    'Art': 'public static Art FLOW, OFF, SPLATS, ORBIT, BOTANICAL, CONSTELLATION, MATERIAL, DOODLE;',
    'Page': 'public Page(Scene scene, Design design) {} public native void draw(android.graphics.Canvas canvas, float time, Pulse pulse);',
    'Pulse': 'public Pulse(float x, float y, float progress) {} public native float getProgress(); public native float getX(); public native float getY();',
    'Motion': 'public static Motion STATIC, INTERACTIVE, DYNAMIC;',
    'ArtRendererKt': 'public static native float access$hue(Scene scene, Design design);',
    'StudioRuntime': 'public static StudioRuntime INSTANCE; public native void changed$lawnchair(); public native Target target(android.view.View view);',
    'StudioStore': 'public static StudioStore INSTANCE; public native Design design(android.content.Context context); '
        'public native Decor decor(android.content.Context c,int id,Kind kind); '
        'public native void setDecor(android.content.Context c,int id,Kind kind,Decor decor,boolean all);',
    'ArtRenderer': 'public static ArtRenderer INSTANCE; public native void draw(android.graphics.Canvas canvas, Scene scene, Design design, float t, Pulse pulse);'
}
for name, body in members.items():
    (base / (name + '.java')).write_text('package app.lawnchair.studio; public final class ' + name + ' { ' + body + ' }\n')

def stub(package, name, definition):
    folder = Path(sys.argv[1]) / package.replace('.', '/')
    folder.mkdir(exist_ok=True, parents=True)
    (folder / (name + '.java')).write_text(f'package {package}; public final class {name}{definition}\n')


stub('app.lawnchair.ui.popup', 'WallpaperScene', ' { public native android.graphics.Bitmap render(int w,int h); }')
stub('kotlin', 'Pair', '<A,B> { public Pair(A a,B b) {} public native A getFirst(); public native B getSecond(); }')
stub('app.lawnchair.ui.preferences.visual', 'SurfaceEffects',
     ' { public static SurfaceEffects INSTANCE; public native android.graphics.Bitmap readSource(android.content.Context c,int edge); '
     'public native android.graphics.Bitmap blurred(android.graphics.Bitmap source, int radius); '
     'public static native void rememberWallpaper(android.content.Context c,android.graphics.Bitmap b); '
     'public static native Finish style(android.content.Context c,String area); '
     'public static native int alpha(android.content.Context c, String area, int fallback); '
     'public static native void backdrop(android.view.View view, android.graphics.Canvas canvas, String area, android.graphics.Path clip); '
     'public native Finish current(String area,androidx.compose.runtime.Composer composer,int changed); '
     'public native void save(android.content.Context context, java.util.Map<String,Finish> changes); }')
