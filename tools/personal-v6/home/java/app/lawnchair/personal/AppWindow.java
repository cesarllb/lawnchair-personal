package app.lawnchair.personal;

import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Build;
import android.os.Process;
import android.view.Display;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** A separate activity, never a screenshot or a request to resize the user's foreground task. */
final class AppWindow implements TextureView.SurfaceTextureListener {
    private final Launcher home;
    private final WorkspaceItemInfo item;
    private final int width, height;
    private final FrameLayout panel;
    private final TextureView texture;
    private final TextView message;
    private final boolean es;
    private VirtualDisplay display;
    private Surface surface;
    private boolean released;

    // No fallback to a normal startActivity: the launcher couldn't retract it on finger-up.
    private static Intent target(Launcher home, WorkspaceItemInfo item) {
        if (Build.VERSION.SDK_INT < 29 || !Process.myUserHandle().equals(item.user)
                || item.isDisabled()) return null;
        PackageManager pm = home.getPackageManager();
        if (!pm.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)) return null;
        ComponentName component = item.getTargetComponent();
        if (component == null || component.getPackageName().equals(home.getPackageName())) return null;
        try {
            ActivityInfo info = pm.getActivityInfo(component, 0);
            // Singletons and document reuse could move an existing task into a disposable display.
            if (!info.enabled || !info.exported || info.launchMode != ActivityInfo.LAUNCH_MULTIPLE
                    || (info.documentLaunchMode != ActivityInfo.DOCUMENT_LAUNCH_NONE
                    && info.documentLaunchMode != ActivityInfo.DOCUMENT_LAUNCH_ALWAYS)
                    || (info.flags & ActivityInfo.FLAG_RELINQUISH_TASK_IDENTITY) != 0) return null;
        } catch (PackageManager.NameNotFoundException missing) {
            return null;
        }
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_NEW_DOCUMENT | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS | Intent.FLAG_ACTIVITY_NO_ANIMATION);
    }

    private static VirtualDisplay create(Launcher home, int w, int h, Surface surface) {
        DisplayManager manager = home.getSystemService(DisplayManager.class);
        if (manager == null) return null;
        int dpi = Math.min(home.getResources().getDisplayMetrics().densityDpi, Math.max(120, w * 160 / 360));
        return manager.createVirtualDisplay("Lawnchair Quick Look", w, h, dpi, surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
    }

    private static int allowed(Launcher home, VirtualDisplay vd, Intent intent) {
        if (Build.VERSION.SDK_INT < 29 || vd == null || intent == null) return -1;
        Display screen = vd.getDisplay();
        if (screen == null || !screen.isValid() || (screen.getFlags() & Display.FLAG_PRIVATE) == 0) return -1;
        int id = screen.getDisplayId();
        ActivityManager am = home.getSystemService(ActivityManager.class);
        if (id <= Display.DEFAULT_DISPLAY || am == null
                || !am.isActivityStartAllowedOnDisplay(home, id, intent)) return -1;
        return screen.isValid() && screen.getDisplayId() == id ? id : -1;
    }

    static boolean supported(Launcher home, WorkspaceItemInfo item) {
        VirtualDisplay probe = null;
        try {
            Intent intent = target(home, item);
            if (intent == null || !home.getWindow().getDecorView().isHardwareAccelerated()) return false;
            // Ask Android about this exact activity, without launching it or capturing screen content.
            probe = create(home, 360, 520, null);
            return allowed(home, probe, intent) > 0;
        } catch (RuntimeException denied) {
            return false;
        } finally {
            close(probe);
        }
    }

    AppWindow(Launcher home, WorkspaceItemInfo item, int w, int h) {
        this.home = home;
        this.item = item;
        width = w;
        height = h;
        es = NestedFolders.es(home);
        panel = new FrameLayout(home);
        FolderTheme theme = new FolderTheme(home);
        panel.setBackgroundColor(theme.card);
        texture = new TextureView(home);
        texture.setSurfaceTextureListener(this);
        panel.addView(texture, -1, -1);
        message = theme.text(es ? "Abriendo…" : "Opening…", 15, theme.quiet, false);
        message.setBackgroundColor(theme.card);
        message.setGravity(Gravity.CENTER);
        message.setPadding(theme.dp(22), 0, theme.dp(22), 0);
        panel.addView(message, -1, -1);
    }

    View view() { return panel; }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture buffer, int w, int h) {
        if (released || !panel.isAttachedToWindow() || !panel.hasWindowFocus()) return;
        try {
            Intent intent = target(home, item);
            if (intent != null) {
                buffer.setDefaultBufferSize(width, height);
                surface = new Surface(buffer);
                display = create(home, width, height, surface);
                int id = allowed(home, display, intent);
                if (id > 0 && !released && !home.isFinishing() && !home.isDestroyed()
                        && panel.isAttachedToWindow() && panel.hasWindowFocus()) {
                    home.startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(id).toBundle());
                    return;
                }
            }
        } catch (RuntimeException unavailable) {
            // OEM policies or provider visibility may change between selection and the hold.
        }
        release();
        message.setText(es ? "No se pudo abrir la vista. Elige un widget en Gestos de la app."
                : "Preview unavailable. Choose a widget in App gestures.");
    }

    @Override public void onSurfaceTextureUpdated(SurfaceTexture buffer) {
        if (!released && display != null) message.setVisibility(View.GONE);
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture buffer, int w, int h) {}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture buffer) {
        release();
        return true;
    }

    private static void close(VirtualDisplay screen) {
        if (screen != null) {
            try { screen.release(); } catch (RuntimeException alreadyRemoved) {}
        }
    }

    void release() {
        if (released) return;
        released = true;
        texture.setSurfaceTextureListener(null);
        close(display);
        display = null;
        if (surface != null) surface.release();
        surface = null;
    }
}
