package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.Looper;
import app.lawnchair.studio.Art;
import app.lawnchair.studio.ArtRendererKt;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.Pulse;
import app.lawnchair.studio.Scene;
import app.lawnchair.studio.StudioStore;
import java.util.Collections;

/** Shared by the real desktop, the Studio picker, previews and PNG export. */
public final class SplatRenderer {
    private static final SplatRenderer desktop = new SplatRenderer();
    private static final SplatRenderer worker = new SplatRenderer();
    // Studio can render both tiles in one pass. Keep their buffers separate
    // instead of replacing the entire atlas when moving between thumbnails.
    private static final SplatRenderer orbit = new SplatRenderer();
    private static final SplatRenderer orbitWorker = new SplatRenderer();
    private static final SplatRenderer apps = new SplatRenderer();
    private static final SplatRenderer sample = new SplatRenderer();
    private Design preset;
    private float drawerTime = -1, drawerProgress;
    private int visibleSplats;
    private static boolean tracking;

    private final Paint gradient = new Paint(Paint.DITHER_FLAG);
    private final Paint ink = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint legacy = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final float[] affine = {1,0,0,0,1,0,0,0,1};
    private final Rect src = new Rect();
    private final RectF unit = new RectF(0,0,1,1);
    private OrbitalCloud cloud;
    private Bitmap atlas;
    private Scene lastScene;
    private int lastTone;
    private float hue;
    private int accent;
    private boolean useQuads = true;
    private long lastPan;
    private float panX, panY;

    private SplatRenderer() {}

    public static void sensors(Context context, Design design, boolean animate) {
        boolean wanted = animate && (design.getArt() == Art.SPLATS || design.getArt() == Art.ORBIT)
                && design.getMotion() == Motion.DYNAMIC
                && design.getMovement() > 0 && design.getOpacity() > 0;
        if (wanted && !tracking) {
            tracking = true;
            Tilt.start(context);
        } else if (!wanted && tracking) {
            stop();
        }
    }

    public static void stop() {
        if (tracking) Tilt.stop();
        tracking = false;
        desktop.panX = desktop.panY = 0;
        desktop.lastPan = 0;
        orbit.panX = orbit.panY = 0;
        orbit.lastPan = 0;
    }

    public static boolean isPanning() {
        return tracking && Tilt.isMoving();
    }

    public static void draw(Canvas canvas, Scene scene, Design design, float seconds, Pulse pulse) {
        if (scene.getWidth() < 1 || scene.getHeight() < 1) return;
        // Thumbnail and export jobs share a bounded cache independent of the main thread.
        boolean planet = design.getArt() == Art.ORBIT;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            (planet ? orbit : desktop).frame(canvas, scene, design, seconds, pulse);
        } else {
            SplatRenderer target = planet ? orbitWorker : worker;
            synchronized (target) {
                target.frame(canvas, scene, design, seconds, pulse);
            }
        }
    }

    private void prepare(Scene scene, Design design) {
        int seed = design.getSeed() + 592019 * scene.getPage();
        int w = scene.getWidth(), h = scene.getHeight();
        int density = Math.max(0, Math.min(100, design.getDensity()));
        if (design.getArt() == Art.ORBIT) {
            float tone = hue;
            if (scene != lastScene || design.getColor() != lastTone) {
                tone = ArtRendererKt.access$hue(scene, design);
                lastScene = scene;
                lastTone = design.getColor();
            }
            prepare(w,h,seed,density,tone,null,0);
        } else {
            prepare(w,h,seed,density,0,WallpaperInput.get(),design.getColor());
        }
    }

    private void prepare(int w, int h, int seed, int density, float tone, WallpaperField field, int color) {
        if (cloud != null && cloud.seed == seed && cloud.width == w && cloud.height == h
                && cloud.density == density && hue == tone && cloud.field == field && accent == color) return;
        boolean recolor = atlas == null || hue != tone || cloud.field != field || accent != color;
        accent = color;
        boolean resize = cloud == null || cloud.width != w || cloud.height != h;
        hue = tone;
        cloud = new OrbitalCloud(w, h, seed, density, hue, field);
        if (field != null && color != 0) {
            for (int i=0; i<cloud.palette.length; ++i) {
                int original = cloud.palette[i];
                int tinted = WallpaperField.blend(original,color,.2f);
                cloud.palette[i] = (original & 0xff000000) | (tinted & 0xffffff);
            }
        }
        if (recolor) {
            int side = OrbitalCloud.SIDE;
            atlas = Bitmap.createBitmap(cloud.atlas(), side, side, Bitmap.Config.ARGB_8888);
            atlas.setDensity(Bitmap.DENSITY_NONE);
            ink.setShader(new BitmapShader(atlas, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        }
        if (!resize && !recolor) return;
        gradient.setShader(new LinearGradient(.16f*w, 0, .8f*w, h,
                new int[]{cloud.palette[229],cloud.palette[230],cloud.palette[231]},
                new float[]{0,.51f,1},Shader.TileMode.CLAMP));
    }

    private void frame(Canvas canvas, Scene scene, Design design, float time, Pulse pulse) {
        prepare(scene, design);
        int w = cloud.width, h = cloud.height;
        int saved = canvas.save();
        try {
            canvas.clipRect(0,0,w,h);
            if (design.getGradient()) canvas.drawRect(0,0,w,h,gradient);
            if (design.getOpacity() <= 0) return;
            boolean dynamic = design.getMotion() == Motion.DYNAMIC;
            float movement = design.getMotion() == Motion.STATIC ? 0 : design.getMovement() * .01f;
            float x = 0f, y = 0f;
            if ((this == desktop || this == orbit) && dynamic && tracking) {
                smoothTilt();
                x = panX;
                y = panY;
            }
            if (pulse != null && movement > 0) {
                float wave = (float)Math.sin(Math.PI*pulse.getProgress());
                x += wave*(pulse.getX()/w-.5f)*1.75f;
                y += wave*(pulse.getY()/h-.5f)*1.65f;
            }
            int n = cloud.project(time, movement, design.getShape()*.01f, x, y);
            int alpha = Math.min(255, (255*design.getOpacity()+50)/100);
            paint(canvas, n, alpha);
        } finally {
            canvas.restoreToCount(saved);
        }
    }

    private void smoothTilt() {
        // Smooth the 25 Hz samples between display refreshes.
        long now = System.nanoTime();
        float step = lastPan == 0 ? 1f : (float)(1 - Math.exp(-(now-lastPan)/32_000_000.0));
        lastPan = now;
        panX += (Tilt.x()-panX)*step;
        panY += (Tilt.y()-panY)*step;
    }

    static void resetDrawer() {
        apps.preset = sample.preset = null;
        apps.drawerTime = -1;
        apps.lastPan = 0;
        apps.panX = apps.panY = 0;
    }

    // The drawer and its editor own their geometry. Neither needs a live desktop frame.
    static void drawer(Canvas canvas, Context context, int w, int h, float time, float depth,
                       float progress, boolean animate, boolean preview) {
        SplatRenderer r = preview ? sample : apps;
        WallpaperField input = WallpaperInput.get();
        if (r.preset == null || r.cloud == null || r.cloud.width != w || r.cloud.height != h
                || r.cloud.field != input) {
            r.drawerTime = -1;
            r.preset = StudioStore.INSTANCE.design(context);
            if (r.preset.getArt() == Art.SPLATS) {
                r.prepare(new Scene(w, h, 0, Collections.emptyList()), r.preset);
            } else {
                r.prepare(w,h,0,55,0,input,0);
            }
        }
        if (animate) r.smoothTilt();
        float size = r.preset.getArt() == Art.SPLATS ? r.preset.getShape()*.01f : .50f;
        // Reuse the projected vertices between small moves on high refresh
        // displays. The clip, translation and alpha still follow every event.
        if (!animate || preview || progress <= 0 || progress >= 1 || r.drawerTime < 0
                || time < r.drawerTime || time - r.drawerTime >= .024f
                || Math.abs(progress - r.drawerProgress) >= .055f) {
            r.visibleSplats = r.cloud.projectDrawer(time, depth, progress, size,
                    animate ? r.panX : 0f, animate ? r.panY : 0f);
            r.drawerTime = animate && !preview ? time : -1;
            r.drawerProgress = progress;
        }
        int n = r.visibleSplats;
        canvas.drawRect(0, 0, w, h, r.gradient);
        r.paint(canvas, n, 255);
    }

    private void paint(Canvas canvas, int n, int alpha) {
        if (n == 0) return;
        if (useQuads && (!canvas.isHardwareAccelerated() || Build.VERSION.SDK_INT >= 29)) {
            ink.setAlpha(alpha);
            try {
                // Android counts vertex coordinates (two floats per vertex).
                canvas.drawVertices(Canvas.VertexMode.TRIANGLES, n*8, cloud.xy, 0,
                        cloud.uv, 0, null, 0, cloud.indices, 0, n*6, ink);
                return;
            } catch (UnsupportedOperationException unsupported) {
                useQuads = false;
            }
        }
        legacy.setAlpha(alpha);
        drawIndividual(canvas,n);
    }

    // Older hardware canvases have no textured-vertex support.
    private void drawIndividual(Canvas canvas, int n) {
        float[] v = cloud.xy;
        for (int i=0; i<8*n; i+=8) {
            int left=(int)cloud.uv[i], top=(int)cloud.uv[i+1];
            src.set(left,top,left+OrbitalCloud.TILE,top+OrbitalCloud.TILE);
            affine[0]=v[i+2]-v[i]; affine[1]=v[i+6]-v[i]; affine[2]=v[i];
            affine[3]=v[i+3]-v[i+1]; affine[4]=v[i+7]-v[i+1]; affine[5]=v[i+1];
            matrix.setValues(affine);
            int saved = canvas.save();
            canvas.concat(matrix);
            canvas.drawBitmap(atlas,src,unit,legacy);
            canvas.restoreToCount(saved);
        }
    }
}
