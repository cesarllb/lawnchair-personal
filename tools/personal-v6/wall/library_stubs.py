"""Compile-only signatures for Studio's existing preset store and preview."""
from pathlib import Path
import sys

studio = Path(sys.argv[1]) / "app/lawnchair/studio"


def extend(name, members):
    path = studio / (name + ".java")
    header = (path.read_text() if path.exists()
              else f"package app.lawnchair.studio; public final class {name} {{}}")
    path.write_text(header.rstrip()[:-1] + members + "}\n")


extend("StudioStore", """
    public native java.util.Map<String,Design> presets(android.content.Context c);
    public native void putPreset(android.content.Context c, String name, Design style);
    public native String encode(Design d);
    public native Design decode(String code);
""")
extend("StudioCanvasKt", """
    public static native int getTitleRes(Art art);
""")
extend("StudioPreview", """
    public static StudioPreview INSTANCE;
    public native void draw(android.graphics.Canvas canvas, android.content.Context c, Scene scene,
        Design style, float time, android.graphics.Bitmap source, boolean items, Pulse pulse);
""")
