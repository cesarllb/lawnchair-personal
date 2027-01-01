package app.lawnchair.personal;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import app.lawnchair.studio.Art;
import app.lawnchair.studio.StudioRuntime;
import app.lawnchair.studio.StudioStore;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.util.concurrent.ForkJoinPool;

/** One bounded sample of the authorized wallpaper source, never a desktop screenshot. */
public final class WallpaperInput {
    private static final int EDGE = 192;
    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile WallpaperField current;
    private static int requested = UNKNOWN;
    private static volatile int generation;
    private static long retryAt;
    private static Context application;
    private static boolean loading;

    private WallpaperInput() {}

    private static class Placeholder {
        static final WallpaperField field = WallpaperField.colors(0xff586476,0xff858094,0xff232e3f);
    }

    static WallpaperField get() {
        WallpaperField value = current;
        return value == null ? Placeholder.field : value;
    }

    // Launcher already checked the id. Only do work if an effect needs a sample.
    public static void resume(Context context, int id) {
        Context app = context.getApplicationContext();
        application = app;
        SharedPreferences prefs = app.getSharedPreferences("home_effects_v5",0);
        if ((prefs.getInt("drawer",0)==2 && prefs.getBoolean("drawer_3d",false))
                || StudioStore.INSTANCE.design(app).getArt() == Art.SPLATS) {
            request(app,id);
        } else if (id != requested) {
            reset();
        }
    }

    public static void studio(Context context) {
        Context app = context.getApplicationContext();
        application = app;
        request(app,wallpaperId(app));
    }

    // The gallery may finish persisting its private copy after Home already resumed.
    public static void saved(int id) {
        if (application != null) {
            reset();
            resume(application,id);
        }
    }

    private static void reset() {
        generation++;
        current = null;
        requested = UNKNOWN;
        loading = false;
    }

    private static int wallpaperId(Context app) {
        try {
            return WallpaperManager.getInstance(app).getWallpaperId(WallpaperManager.FLAG_SYSTEM);
        } catch (RuntimeException denied) {
            return -1;
        }
    }

    private static void request(Context app, int id) {
        if (id == requested && (loading || (current != null
                && SystemClock.uptimeMillis() < retryAt))) return;
        if (id != requested) current = null;
        requested = id;
        int token = ++generation;
        loading = true;
        ForkJoinPool.commonPool().execute(() -> {
            Bitmap photo;
            try {
                photo = SurfaceEffects.INSTANCE.readSource(app, EDGE);
            } catch (RuntimeException unavailable) {
                photo = null;
            }
            resolve(app, photo, id, token);
        });
    }

    // Reuse the editor's existing background read. A null image is a valid
    // result when Android only exposes the system palette.
    public static void editor(Context context, Bitmap photo) {
        Context app = context.getApplicationContext();
        int token = generation;
        int id = wallpaperId(app);
        WallpaperField field = read(app,photo);
        main.post(() -> {
            if (generation != token || wallpaperId(app) != id) return;
            ++generation;
            publish(id,field);
        });
    }

    private static void resolve(Context app, Bitmap photo, int id, int token) {
        WallpaperField field = read(app,photo);
        main.post(() -> {
            if (token != generation) return;
            int actual = wallpaperId(app);
            if (actual != id) {
                request(app,actual);
                return;
            }
            publish(id,field);
        });
    }

    private static void publish(int id, WallpaperField field) {
        requested = id;
        loading = false;
        retryAt = id > 0 && field.fromPhoto ? Long.MAX_VALUE : SystemClock.uptimeMillis()+5000L;
        current = field;
        DrawerScene.refresh();
        StudioRuntime.INSTANCE.changed$lawnchair();
    }

    private static WallpaperField read(Context app, Bitmap photo) {
        if (photo != null && !photo.isRecycled()) {
            try {
                int w = photo.getWidth(), h = photo.getHeight();
                float scale = Math.min(1f, (float)EDGE / Math.max(w,h));
                w = Math.max(1,Math.round(w*scale));
                h = Math.max(1,Math.round(h*scale));
                Bitmap small = Bitmap.createScaledBitmap(photo,w,h,true);
                int[] rgb = new int[w*h];
                small.getPixels(rgb,0,w,0,0,w,h);
                return new WallpaperField(w,h,rgb);
            } catch (RuntimeException unavailable) {
                // Hardware-only bitmaps cannot expose pixels.
            }
        }
        if (Build.VERSION.SDK_INT >= 27) {
            try {
                WallpaperField palette = Api27.palette(app);
                if (palette != null) return palette;
            } catch (RuntimeException denied) {
                // The ROM can restrict both forms of wallpaper access.
            }
        }
        return Placeholder.field;
    }

    private static final class Api27 {
        static WallpaperField palette(Context app) {
            WallpaperColors colors = WallpaperManager.getInstance(app)
                    .getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
            if (colors == null) return null;
            int top = colors.getPrimaryColor().toArgb();
            int middle = colors.getSecondaryColor() != null ? colors.getSecondaryColor().toArgb()
                    : WallpaperField.blend(top,0xffffffff,.26f);
            int bottom = colors.getTertiaryColor() != null ? colors.getTertiaryColor().toArgb()
                    : WallpaperField.blend(top,0xff000000,.52f);
            return WallpaperField.colors(top,middle,bottom);
        }
    }
}
