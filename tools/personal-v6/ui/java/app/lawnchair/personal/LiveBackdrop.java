package app.lawnchair.personal;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.util.SparseArray;
import android.view.View;
import android.view.Window;
import app.lawnchair.studio.Art;
import app.lawnchair.studio.ArtRenderer;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Pulse;
import app.lawnchair.studio.Scene;
import app.lawnchair.studio.StudioStore;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.WeakHashMap;

/** Keep Studio art separate from icons, labels and widget contents. */
public final class LiveBackdrop {
    private LiveBackdrop() {}

    private static final String PREFS = "home_effects_v5";
    private static final int GAUSSIAN = 2;
    private static final String[] ZONES = {"home", "dock", "folders", "drawer", "menus", "search", "widgets"};
    // The editor can use the last immutable scene on its worker without touching the view tree.
    private static volatile Scene previewScene;
    private static boolean failed;
    private static int pendingTint;
    private static WeakReference<Activity> owner = new WeakReference<>(null);
    private static final WeakHashMap<View, Boolean> surfaces = new WeakHashMap<>();
    private static int revision;

    public static int sampleEdge(int radius) {
        // Bound the kernel size at high strengths, retain fine detail at low strengths.
        return Math.min(480, 4800 / Math.max(1, Math.min(50, radius)));
    }

    public static Bitmap preview(Context context, Bitmap wallpaper) {
        if (Build.VERSION.SDK_INT < 31) return wallpaper;
        try {
            Design design = StudioStore.INSTANCE.design(context);
            if (design.getArt() == Art.OFF) return wallpaper;
            Scene scene = previewScene;
            if (scene == null || scene.getWidth() <= 0 || scene.getHeight() <= 0) {
                android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
                scene = new Scene(Math.max(1, metrics.widthPixels), Math.max(1, metrics.heightPixels),
                        0, Collections.emptyList());
            }
            float scale = 600f / Math.max(scene.getWidth(), scene.getHeight());
            int w = Math.max(1, Math.round(scene.getWidth() * scale));
            int h = Math.max(1, Math.round(scene.getHeight() * scale));
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            if (wallpaper == null) {
                canvas.drawColor(0xff24303a);
            } else if (!design.getGradient()) {
                float cover = Math.max((float) w / wallpaper.getWidth(), (float) h / wallpaper.getHeight());
                float x = (w - cover * wallpaper.getWidth()) / 2f;
                float y = (h - cover * wallpaper.getHeight()) / 2f;
                canvas.drawBitmap(wallpaper, null, new RectF(x, y, w - x, h - y), new Paint(Paint.FILTER_BITMAP_FLAG));
            }
            canvas.scale(scale, scale);
            ArtRenderer.INSTANCE.draw(canvas, scene, design, 0f, null);
            return out;
        } catch (RuntimeException unavailable) {
            return wallpaper;
        }
    }

    // Android may temporarily refuse the static wallpaper. Retry on resume, never per frame.
    public static boolean resume(Context context) {
        if (context instanceof Activity) {
            owner = new WeakReference<>((Activity) context);
            if (Build.VERSION.SDK_INT >= 31) Api31.systemBlur(false, 0);
        }
        boolean retry = failed;
        failed = false;
        return retry;
    }

    public static void sourceResult(boolean missing, int radius) {
        failed |= missing;
        if (Build.VERSION.SDK_INT >= 31) Api31.systemBlur(missing, radius);
    }

    // UI thread. A child display list may hold an old Gaussian node, or no
    // node at all if Studio or blur was off when that child last drew.
    public static void watch(View view) {
        if (view != null) surfaces.put(view, Boolean.TRUE);
    }

    public static void rebind() {
        for (View view : surfaces.keySet().toArray(new View[0])) {
            if (view != null) view.invalidate();
        }
    }

    public static int revision() {
        return revision;
    }

    public static void refresh() {
        ++revision;
        if (Build.VERSION.SDK_INT >= 31) Api31.clear();
        rebind();
    }

    public static void begin(View root, Canvas canvas) {
        watch(root);
        pendingTint = 0;
        if (Build.VERSION.SDK_INT >= 31) Api31.begin(root, canvas);
    }

    public static void tint(int color) {
        pendingTint = color;
    }

    // Apply the tint above the gradient, but below the per-item decorations.
    private static void applyTint(Canvas canvas) {
        if ((pendingTint >>> 24) != 0) canvas.drawColor(pendingTint);
        pendingTint = 0;
    }

    public static void end(Canvas canvas) {
        applyTint(canvas);
        if (Build.VERSION.SDK_INT >= 31) Api31.end();
    }

    public static void art(ArtRenderer renderer, Canvas canvas, Scene scene, Design design,
                           float time, Pulse pulse) {
        art(renderer, canvas, scene, design, time, pulse, null);
    }

    public static void art(ArtRenderer renderer, Canvas canvas, Scene scene, Design design,
                           float time, Pulse pulse, Frame frame) {
        boolean painted = false;
        if (Build.VERSION.SDK_INT >= 31 && design.getArt() != Art.OFF) {
            if (scene != previewScene) previewScene = scene;
            painted = Api31.render(renderer, canvas, scene, design, time, pulse, frame);
        }
        if (!painted && frame != null && Build.VERSION.SDK_INT >= 29
                && design.getArt() != Art.OFF && canvas.isHardwareAccelerated()
                && scene.getWidth() > 0 && scene.getHeight() > 0) {
            Api29.direct(frame, renderer, canvas, scene, design, time, pulse);
            painted = true;
        }
        if (!painted) renderer.draw(canvas, scene, design, time, pulse);
        applyTint(canvas);
    }

    /** Per StudioLayer; never cache a Canvas, Activity, icon contents or tint. */
    public static final class Frame {
        private Object direct, node;
        private Scene scene;
        private Design design;
        private Pulse pulse;
        private float time;
        private int version;

        public void clear() {
            direct = node = null;
            scene = null;
            design = null;
            pulse = null;
        }
    }

    // RenderNode can be used without Gaussian effects on Android 10 and 11.
    private static final class Api29 {
        static void direct(Frame frame, ArtRenderer renderer, Canvas canvas, Scene scene,
                           Design design, float time, Pulse pulse) {
            if (frame.direct == null) frame.direct = new RenderNode("Studio frame");
            RenderNode node = (RenderNode) frame.direct;
            node.setPosition(0, 0, scene.getWidth(), scene.getHeight());
            record(node, frame, renderer, scene, design, time, pulse);
            canvas.drawRenderNode(node);
        }

        static void record(RenderNode node, Frame frame, ArtRenderer renderer, Scene scene,
                           Design design, float time, Pulse pulse) {
            if (frame != null && frame.node == node && frame.scene == scene && frame.design == design
                    && frame.version == revision && frame.time == time
                    && java.util.Objects.equals(frame.pulse, pulse) && node.hasDisplayList()) return;
            Canvas record = node.beginRecording();
            try {
                renderer.draw(record, scene, design, time, pulse);
            } finally {
                node.endRecording();
            }
            if (frame != null) {
                frame.node = node;
                frame.scene = scene;
                frame.design = design;
                frame.time = time;
                frame.pulse = pulse;
                frame.version = revision;
            }
        }
    }

    public static void overlay(View view, Canvas canvas, String area, Path clip) {
        watch(view);
        if (Build.VERSION.SDK_INT >= 31 && view != null && !"home".equals(area)
                && canvas.isHardwareAccelerated()) {
            Api31.overlay(view.getRootView(), view, canvas, area, clip, false);
        }
    }

    // PopupWindow has its own root. Only an explicit source on the launcher
    // may supply Studio artwork to the popup, after the usual wallpaper pass.
    public static void popup(View source, View target, Canvas canvas, String area, Path clip) {
        if (Build.VERSION.SDK_INT >= 31 && source != null && target != null
                && canvas.isHardwareAccelerated() && source.getRootView() != target.getRootView()) {
            watch(target);
            Api31.overlay(source.getRootView(), target, canvas, area, clip, true);
        }
    }

    // Keep all RenderEffect references in a separate class on older Android releases.
    private static final class Api31 {
        private static final WeakHashMap<View, Api31> windows = new WeakHashMap<>();
        private static Api31 active;
        private static WeakReference<Window> blurredWindow = new WeakReference<>(null);
        private static final int[] location = new int[2];
        private final int[] radii = new int[ZONES.length];
        private final SparseArray<RenderNode> filters = new SparseArray<>();
        private RenderNode raw;
        private int width, height, rootX, rootY;
        private boolean hasArt;

        private Api31(Context context) {
            SharedPreferences p = context.getSharedPreferences(PREFS, 0);
            for (int i = 0; i < ZONES.length; ++i) {
                // The 3D drawer paints independently. Don't keep the desktop recording
                // and its full-size GPU resources alive just for this preference.
                if ("drawer".equals(ZONES[i]) && p.getBoolean("drawer_3d", false)) continue;
                if (p.getInt(ZONES[i], 0) == GAUSSIAN) {
                    radii[i] = Math.max(1, Math.min(50, p.getInt(ZONES[i] + "_radius", 20)));
                    if (raw == null) raw = new RenderNode("Studio artwork");
                }
            }
        }

        static void systemBlur(boolean missing, int radius) {
            Activity a = owner.get();
            if (a == null || a.isDestroyed()) return;
            SharedPreferences p = a.getSharedPreferences(PREFS, 0);
            if (missing && p.getInt("home", 0) != GAUSSIAN) return;
            int homeRadius = p.getInt("home_radius", 20);
            if (radius != 0 && radius != homeRadius) return;
            Window window = a.getWindow();
            if (window == null || (!missing && blurredWindow.get() != window)) return;
            // Optional compositor fallback only for a wallpaper the app cannot read.
            try {
                if (!missing || a.getWindowManager().isCrossWindowBlurEnabled()) {
                    window.setBackgroundBlurRadius(missing ? Math.min(150, 3 * homeRadius) : 0);
                    if (missing) blurredWindow = new WeakReference<>(window);
                    else blurredWindow.clear();
                }
            } catch (RuntimeException unsupported) {
                // Vendor-specific window policies may disable cross-window blur.
            }
        }

        static void clear() {
            for (Api31 state : windows.values()) {
                if (state.raw != null) state.raw.discardDisplayList();
            }
            windows.clear();
            active = null;
        }

        static void end() {
            if (active != null && !active.hasArt && active.raw.hasDisplayList()) {
                active.raw.discardDisplayList();
                active.filters.clear();
            }
            active = null;
        }

        static void begin(View root, Canvas canvas) {
            active = null;
            if (!canvas.isHardwareAccelerated() || root.getWidth() < 1 || root.getHeight() < 1) return;
            View window = root.getRootView();
            Api31 state = windows.get(window);
            if (state == null) {
                state = new Api31(root.getContext());
                windows.put(window, state);
            }
            if (state.raw == null) return;
            if (root.getWidth() != state.width || root.getHeight() != state.height) {
                state.width = root.getWidth();
                state.height = root.getHeight();
                state.raw.setPosition(0, 0, state.width, state.height);
                state.filters.clear();
            }
            root.getLocationInWindow(location);
            state.rootX = location[0];
            state.rootY = location[1];
            state.hasArt = false;
            active = state;
        }

        static boolean render(ArtRenderer renderer, Canvas canvas, Scene scene, Design design,
                              float time, Pulse pulse, Frame frame) {
            Api31 state = active;
            if (state == null || !canvas.isHardwareAccelerated()) return false;
            if (frame != null) frame.direct = null;
            Api29.record(state.raw, frame, renderer, scene, design, time, pulse);
            state.hasArt = true;
            state.paint(canvas, state.radii[0]);
            return true;
        }

        private void paint(Canvas canvas, int radius) {
            if (radius == 0) {
                canvas.drawRenderNode(raw);
                return;
            }
            // Each strength has a small reusable layer referencing the same live display list.
            // No full-size bitmap, pixel readback or second traversal of the art renderer.
            int edge = Math.max(width, height);
            float scale = Math.min(1f, Math.max(384, 780 - 16 * radius) / (float) edge);
            RenderNode filtered = filters.get(radius);
            if (filtered == null || !filtered.hasDisplayList()) {
                filtered = new RenderNode("Studio Gaussian");
                filtered.setPosition(0, 0, (int) Math.ceil(width * scale), (int) Math.ceil(height * scale));
                Canvas small = filtered.beginRecording();
                try {
                    small.scale(scale, scale);
                    small.drawRenderNode(raw);
                } finally {
                    filtered.endRecording();
                }
                float r = Math.max(0.75f, scale * edge * radius / 760f);
                filtered.setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP));
                filters.put(radius, filtered);
            }
            int save = canvas.save();
            canvas.scale(1f / scale, 1f / scale);
            canvas.drawRenderNode(filtered);
            canvas.restoreToCount(save);
        }

        static void overlay(View window, View view, Canvas canvas, String area, Path clip, boolean popup) {
            Api31 state = windows.get(window);
            if (state == null || !state.hasArt) return;
            for (int i = 1; i < ZONES.length; ++i) {
                if (state.radii[i] == 0 || !ZONES[i].equals(area)) continue;
                if (popup) {
                    // Express the popup's position in launcher-window coordinates,
                    // including any offsets from split screen or system insets.
                    window.getLocationOnScreen(location);
                    int x = location[0], y = location[1];
                    window.getLocationInWindow(location);
                    x -= location[0];
                    y -= location[1];
                    view.getLocationOnScreen(location);
                    location[0] -= x;
                    location[1] -= y;
                } else {
                    DockSample.wallpaperOffset(view, window, location);
                }
                int save = canvas.save();
                if (clip != null) canvas.clipPath(clip);
                canvas.translate(state.rootX - location[0], state.rootY - location[1]);
                state.paint(canvas, state.radii[i]);
                canvas.restoreToCount(save);
                return;
            }
        }
    }
}
