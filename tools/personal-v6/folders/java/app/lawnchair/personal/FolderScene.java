package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.util.concurrent.ForkJoinPool;

/** A single still of the authorized wallpaper and Studio art per editor.
 * Never read the desktop view or blur the folder's icons. */
final class FolderScene {
    private final View sample;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint();
    private final RectF destination = new RectF();
    private final Runnable start = this::blur;
    private Bitmap source, filtered;
    private int radius, ready, revision, w, h;
    private boolean running, attached;

    FolderScene(View sample) { this.sample = sample; }

    void attach() {
        attached = true;
        Context app = sample.getContext().getApplicationContext();
        int generation = ++revision;
        ForkJoinPool.commonPool().execute(() -> {
            Bitmap still = null;
            try {
                still = SurfaceEffects.INSTANCE.readSource(app, 480);
            } catch (RuntimeException unavailable) {
                // Android can decline access to live or system wallpaper.
            }
            if (still == null || still.isRecycled()) still = landscape();
            Bitmap scene = LiveBackdrop.preview(app, still);
            main.post(() -> {
                if (!attached || generation != revision) return;
                source = scene;
                sample.invalidate();
                blur();
            });
        });
    }

    void detach() {
        attached = false;
        ++revision;
        main.removeCallbacks(start);
        source = filtered = null;
        running = false;
        ready = 0;
    }

    void request(int next) {
        if (next == radius) return;
        radius = next;
        main.removeCallbacks(start);
        if (next > 0 && attached) main.postDelayed(start, 65);
    }

    private void blur() {
        if (!attached || running || source == null || radius == 0 || ready == radius) return;
        Bitmap original = source;
        int strength = radius, generation = revision;
        running = true;
        ForkJoinPool.commonPool().execute(() -> {
            Bitmap result;
            try {
                result = SurfaceEffects.INSTANCE.blurred(original, strength);
            } catch (RuntimeException unavailable) {
                result = null;
            }
            Bitmap value = result;
            main.post(() -> {
                if (!attached || generation != revision) return;
                running = false;
                if (strength != radius) {
                    blur();
                    return;
                }
                filtered = value;
                ready = strength;
                sample.invalidate();
            });
        });
    }

    void background(Canvas c, int width, int height) {
        if (width != w || height != h) {
            w = width;
            h = height;
            shade.setShader(new LinearGradient(0, height * .55f, 0, height, 0x00100c25,
                    0xcc100c25, Shader.TileMode.CLAMP));
        }
        if (source == null || source.isRecycled()) return;
        float scale = Math.max(width / (float) source.getWidth(), height / (float) source.getHeight());
        float x = (width - scale * source.getWidth()) / 2;
        float y = (height - scale * source.getHeight()) / 2;
        destination.set(x, y, width - x, height - y);
        c.drawBitmap(source, null, destination, image);
    }

    void inside(Canvas c, Path clip) {
        if (radius == 0 || filtered == null || filtered.isRecycled() || source == null) return;
        int save = c.save();
        c.clipPath(clip);
        c.drawBitmap(filtered, null, destination, image);
        c.restoreToCount(save);
    }

    void scrim(Canvas c) { c.drawRect(0, 0, w, h, shade); }

    private static Bitmap landscape() {
        Bitmap background = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(background);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 90, 230,
                new int[]{0xff514573, 0xffbd80a5, 0xffffae8b}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 480, 270, p);
        p.setShader(null);
        p.setColor(0xffffdfbd);
        c.drawCircle(388, 89, 40, p);
        Path path = new Path();
        path.moveTo(0, 112);
        path.cubicTo(164, 113, 224, 247, 480, 142);
        path.lineTo(480, 270); path.lineTo(0, 270); path.close();
        p.setColor(0xffad5272);
        c.drawPath(path, p);
        path.rewind();
        path.moveTo(0, 212);
        path.cubicTo(198, 262, 279, 121, 480, 120);
        path.lineTo(480, 270); path.lineTo(0, 270); path.close();
        p.setColor(0xff623a65);
        c.drawPath(path, p);
        return background;
    }
}
