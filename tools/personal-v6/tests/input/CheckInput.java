package app.lawnchair.personal;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import app.lawnchair.studio.StudioRuntime;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.util.Arrays;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;

public final class CheckInput {
    private static final Context app = new Context();
    private static final int RED = 0xffcc3300, BLUE = 0xff2299dd;

    private static void expect(int color) {
        WallpaperField field = WallpaperInput.get();
        int center = field.sample(.5f, .5f, .5f);
        assert ((field.palette[field.tile(center)] ^ color) & 0xffffff) == 0;
        assert DrawerScene.changes == StudioRuntime.INSTANCE.changes;
    }

    private static void resume(int id) {
        WallpaperManager.id = id;
        WallpaperInput.resume(app, id);
    }

    public static void main(String[] args) throws Exception {
        WallpaperField placeholder = WallpaperInput.get();
        app.prefs.drawer = 2;
        SurfaceEffects.photo = new Bitmap(RED);
        resume(1);
        app.prefs.enabled = true;
        resume(2);
        Handler.next().run();
        expect(RED);
        assert SurfaceEffects.reads == 1 && WallpaperManager.reads == 0;
        System.out.println("OK explicit 3D opt-in, direct scaled image");

        SurfaceEffects.photo = null;
        WallpaperManager.colors = new WallpaperColors();
        resume(3);
        assert WallpaperInput.get() == placeholder;
        Handler.next().run();
        WallpaperField palette = WallpaperField.colors(0xff127833, 0xff61d5c0, 0xff080321);
        assert Arrays.equals(WallpaperInput.get().palette, palette.palette);
        assert WallpaperManager.reads == 1;
        System.out.println("OK wallpaper change clears old photo, palette fallback");

        Build.VERSION.SDK_INT = 26;
        SurfaceEffects.denied = true;
        resume(4);
        Handler.next().run();
        assert WallpaperInput.get() == placeholder && WallpaperManager.reads == 1;
        SurfaceEffects.denied = false;
        SurfaceEffects.photo = new Bitmap(BLUE);
        resume(5);
        Handler.next().run();
        expect(BLUE);
        Build.VERSION.SDK_INT = 34;
        System.out.println("OK API 26 denied and direct paths never request WallpaperColors");

        // Simulate a system wallpaper change before the read reaches the UI.
        resume(6);
        Runnable stale = Handler.next();
        SurfaceEffects.photo = new Bitmap(RED);
        WallpaperManager.id = 7;
        int changes = DrawerScene.changes;
        stale.run();
        assert DrawerScene.changes == changes;
        Handler.next().run();
        expect(RED);
        System.out.println("OK mismatched wallpaper id triggers fresh sample");

        // The gallery can save a better source for the very same wallpaper id.
        resume(8);
        stale = Handler.next();
        SurfaceEffects.photo = new Bitmap(BLUE);
        WallpaperInput.saved(8);
        changes = DrawerScene.changes;
        stale.run();
        assert DrawerScene.changes == changes;
        Handler.next().run();
        expect(BLUE);
        System.out.println("OK old generation cannot publish after a newer same-id request");

        SurfaceEffects.photo = new Bitmap(RED);
        SurfaceEffects.photo.hardware = true;
        resume(9);
        Handler.next().run();
        assert Arrays.equals(WallpaperInput.get().palette, palette.palette);
        SurfaceEffects.photo = new Bitmap(RED);
        int reads = SurfaceEffects.reads;
        SystemClock.now += 4999;
        resume(9);
        assert ForkJoinPool.commonPool().awaitQuiescence(2, TimeUnit.SECONDS);
        assert SurfaceEffects.reads == reads && Handler.queue.isEmpty() : "Early retry";
        SystemClock.now++;
        resume(9);
        Handler.next().run();
        assert SurfaceEffects.reads == reads + 1;
        expect(RED);
        System.out.println("OK unreadable bitmap retries after five seconds");

        WallpaperInput.editor(app, new Bitmap(BLUE));
        stale = Handler.next();
        WallpaperInput.saved(9);
        changes = DrawerScene.changes;
        stale.run();
        assert DrawerScene.changes == changes : "Stale editor sample published";
        Handler.next().run();
        expect(RED);
        System.out.println("OK editor result discarded when gallery stores a newer copy");
    }
}
