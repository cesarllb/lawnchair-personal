package personal.backupcheck;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

/** Instrumentation only. Runs native suspend functions in a disposable emulator. */
public final class BackupProbe extends Instrumentation {
    private Bundle args;
    private ClassLoader loader;
    private Class<?> continuation;
    @Override public void onCreate(Bundle b) { args = b; start(); }

    private void await(Object owner, String method, Class<?>[] types, Object... values)
            throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        Throwable[] error = new Throwable[1];
        Object callback = Proxy.newProxyInstance(loader, new Class<?>[]{continuation}, (obj, call, a) -> {
            if (call.getName().equals("getContext"))
                return loader.loadClass("kotlin.coroutines.EmptyCoroutineContext").getField("INSTANCE").get(null);
            if (call.getName().equals("resumeWith")) {
                try {
                    loader.loadClass("kotlin.ResultKt").getMethod("throwOnFailure", Object.class).invoke(null, a[0]);
                } catch (Throwable failed) {
                    error[0] = failed;
                } finally { done.countDown(); }
            }
            return null;
        });
        Method operation = owner.getClass().getMethod(method, types);
        values[values.length - 1] = callback;
        Object result = operation.invoke(owner, values);
        if (result instanceof Enum && "COROUTINE_SUSPENDED".equals(((Enum<?>) result).name())
                && !done.await(180, TimeUnit.SECONDS)) throw new AssertionError("Timed out: " + method);
        if (error[0] != null) throw new AssertionError(method, error[0]);
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            waitForIdleSync();
            Context c = getTargetContext();
            if (!new File(c.getFilesDir(), "disposable-backup-test").isFile())
                throw new IllegalStateException("This test requires an isolated test profile");
            String step = args.getString("step", "inspect");
            int mask = Integer.parseInt(args.getString("contents", "1"));
            loader = c.getClassLoader();
            continuation = loader.loadClass("kotlin.coroutines.Continuation");
            Class<?> backup = loader.loadClass("app.lawnchair.backup.LawnchairBackup");
            if ("suite".equals(step)) {
                // Use a known, readable system wallpaper only in the opted-in test profile.
                Bitmap image = Bitmap.createBitmap(96, 144, Bitmap.Config.ARGB_8888);
                image.eraseColor(0xff428579);
                WallpaperManager.getInstance(c).setBitmap(image, null, false, WallpaperManager.FLAG_SYSTEM);
                image.recycle();
                for (int options : new int[]{1, 2, 3}) create(c, backup, options, result, true);
                restore(c, backup, 3, 3);
            } else {
                if ("create".equals(step) || "roundtrip".equals(step))
                    create(c, backup, mask, result, false);
                if ("restore".equals(step) || "roundtrip".equals(step))
                    restore(c, backup, mask, Integer.parseInt(args.getString("selected", "" + mask)));
            }
            result.putString("probe", "OK " + step);
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failed) {
            result.putString("probe", Log.getStackTraceString(failed));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private File path(Context c, int mask) {
        return new File(c.getFilesDir(), "probe-" + mask + ".lawnchairbackup");
    }

    private void create(Context c, Class<?> backup, int mask, Bundle result, boolean check) throws Exception {
        File file = path(c, mask);
        Bitmap bitmap = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xff253577);
        await(backup.getField("Companion").get(null), "create",
                new Class<?>[]{Context.class, int.class, Bitmap.class, Uri.class, continuation},
                c, mask, bitmap, Uri.fromFile(file), null);
        bitmap.recycle();
        try (ZipFile zip = new ZipFile(file)) {
            if (zip.getEntry("info.pb") == null) throw new AssertionError("No info");
            result.putInt("entries" + mask, zip.size());
            if (!check) return;
            if (mask == 2 && zip.size() != 2) throw new AssertionError("Unexpected layout");
            if (((mask & 2) != 0) != (zip.getEntry("wallpaper.png") != null))
                throw new AssertionError("Unexpected wallpaper selection " + mask);
            if ((mask & 1) != 0) {
                for (String name : new String[]{"launcher.db", "screenshot.png", "dock_quick_v1.xml",
                        "folder_shelf_ui.xml", "wallpaper_studio.xml", "home_effects_v5.xml",
                        "personal-v1.list", "personal-device-v1.xml"})
                    if (zip.getEntry(name) == null) throw new AssertionError("Missing " + name);
            }
        }
    }

    private void restore(Context c, Class<?> backup, int mask, int selected) throws Exception {
        Object target = backup.getConstructor(Context.class, Uri.class).newInstance(c, Uri.fromFile(path(c, mask)));
        await(target, "readInfoAndPreview", new Class<?>[]{continuation}, (Object) null);
        await(target, "restore", new Class<?>[]{int.class, continuation}, selected, null);
        if ((mask & selected & 1) != 0 && !new File(c.getFilesDir(), "pending_restore/ready").isFile())
            throw new AssertionError("Not staged");
    }
}
