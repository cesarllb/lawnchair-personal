"""Minimal compile-time signatures for v6. These classes are never packaged."""
from pathlib import Path
import sys
base = Path(sys.argv[1]) / 'app/lawnchair/studio'
base.mkdir(exist_ok=True, parents=True)
members = {
    'Scene': 'public Scene(int w, int h, int page, java.util.List<?> items) {} public native int getWidth(); public native int getHeight();',
    'Design': 'public native Art getArt(); public native boolean getGradient();',
    'Art': 'public static Art OFF;',
    'Pulse': '',
    'StudioStore': 'public static StudioStore INSTANCE; public native Design design(android.content.Context context);',
    'ArtRenderer': 'public static ArtRenderer INSTANCE; public native void draw(android.graphics.Canvas canvas, Scene scene, Design design, float t, Pulse pulse);'
}
for name, body in members.items():
    (base / (name + '.java')).write_text('package app.lawnchair.studio; public final class ' + name + ' { ' + body + ' }\n')
