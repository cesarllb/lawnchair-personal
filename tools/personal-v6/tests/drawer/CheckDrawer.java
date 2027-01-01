package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.view.View;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;

/** Drive the production drawer through its public API with no wallpaper service. */
public final class CheckDrawer {
    private static final int TINT = 0x80334455;
    private final Context context = new Context();
    private final View scrim = new View(context);
    private int checks;

    private void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        System.out.println(++checks + " OK " + message);
    }

    private void setMode(int mode) {
        context.prefs.values.put("drawer", mode);
        DrawerScene.refresh();
    }

    private Canvas draw(Path path) {
        return draw(path, TINT);
    }

    private Canvas draw(Path path, int color) {
        Canvas canvas = new Canvas();
        DrawerScene.draw(scrim, canvas, path, color);
        if (!canvas.restored()) throw new AssertionError("Drawer leaked a canvas layer or clip");
        return canvas;
    }

    private void transparentDrawer() {
        int before = SurfaceEffects.draws;
        int splats = SplatRenderer.draws;
        context.prefs.values.put("drawer_3d", false);
        context.prefs.values.put("drawer_tint", 0);
        DrawerScene.transition(context, 1f);
        setMode(0);
        draw(null, 0);
        setMode(1);
        draw(null, 0);
        setMode(2);
        draw(new Path(), 0);
        draw(null, TINT);
        DrawerScene.transition(context, 0f);
        draw(null, 0);
        check(SurfaceEffects.draws == before, "No extra blur for default, solid, sheet, tinted scrim or closed drawer");
        DrawerScene.transition(context, .5f);
        Canvas half = draw(null, 0x00334455);
        DrawerScene.transition(context, 1f);
        Canvas full = draw(null, 0);
        check(SurfaceEffects.draws == before + 2 && half.layerAlpha == 128 && full.layerAlpha == 255
                && full.tintCount == 0 && SplatRenderer.draws == splats && !Tilt.open && scrim.pending() == 0,
                "Zero-tint Gaussian blur follows the swipe without starting 3D animation");
        context.prefs.values.put("drawer_tint", 40);
        DrawerScene.refresh();
        draw(null, 0);
        check(SurfaceEffects.draws == before + 2, "No fallback during the first transparent frame of a tinted drawer");
        context.prefs.values.put("drawer_tint", 0);
        context.prefs.values.put("drawer_3d", true);
        DrawerScene.refresh();
        Canvas scene = draw(null, 0);
        check(SurfaceEffects.draws == before + 2 && SplatRenderer.output == scene && scene.tintCount == 0,
                "Zero-tint 3D still paints only its own scene");
        DrawerScene.transition(context, 0f);
    }

    private void inactive(String description) {
        int before = SplatRenderer.draws;
        DrawerScene.transition(context, 1f);
        draw(null);
        check(!DrawerScene.enabled(scrim) && SplatRenderer.draws == before
                && scrim.pending() == 0 && !Tilt.open, description);
        DrawerScene.transition(context, 0f);
    }

    private void settings() {
        inactive("No effects by default");
        setMode(1);
        inactive("Tint-only mode");
        context.prefs.values.put("drawer_3d", true);
        inactive("Explicit 3D cannot override tint-only mode");
        context.prefs.values.put("drawer_3d", false);
        setMode(2);
        inactive("Gaussian mode honors an explicit 3D opt-out");
        context.prefs.values.remove("drawer_3d");
        setMode(2);
        inactive("Gaussian blur alone never opts into a 3D scene");
        context.prefs.values.put("drawer_3d", true);
        setMode(2);
        check(DrawerScene.enabled(scrim), "Explicit 3D works without wallpaper access");
    }

    private void rendering() {
        context.prefs.values.put("drawer_tint", 100);
        DrawerScene.refresh();
        DrawerScene.transition(context, 1f);
        draw(null);
        check(scrim.pending() == 0 && !Tilt.open, "No hidden animation behind a fully opaque tint");
        context.prefs.values.put("drawer_tint", 40);
        context.prefs.values.put("drawer_radius", 25);
        DrawerScene.refresh();
        DrawerScene.transition(context, .57f);
        Path path = new Path();
        Canvas canvas = draw(path);
        check(SplatRenderer.output == canvas && SplatRenderer.drawnClip == path,
                "Sheet clipped to the exact path while rendering");
        check(canvas.tintClip == path && canvas.tintCount == 1 && canvas.tint == 0x66334455,
                "Tint applied once inside the clip at the selected opacity");
        Canvas partial = draw(null);
        check(partial.layerAlpha == Math.round(.57f * 255) && SplatRenderer.amount == .57f
                && SplatRenderer.normalizedDepth == .5f, "Swipe controls alpha and radius controls depth");
        DrawerScene.transition(context, 1f);
        Canvas full = draw(null);
        check(SplatRenderer.output == full && SplatRenderer.drawnClip == null,
                "Full-screen branch discards the old sheet clip");
        check(SplatRenderer.animated && scrim.pending() == 1 && Tilt.open,
                "Open drawer animates with a single queued frame");
        int before = scrim.invalidations;
        scrim.tick();
        check(scrim.invalidations > before, "A scheduled frame redraws the scrim");
        draw(null);
        DrawerScene.transition(context, 0f);
        before = scrim.invalidations;
        int draws = SplatRenderer.draws;
        draw(null);
        scrim.tick();
        check(scrim.pending() == 0 && !Tilt.open && scrim.invalidations == before && draws == SplatRenderer.draws,
                "Closing cancels pending frames and motion tracking");
    }

    private void preview() {
        Bitmap thumbnail = DrawerScene.preview(context, 30);
        check(thumbnail != null && SplatRenderer.output.bitmap == thumbnail
                && SplatRenderer.preview && !SplatRenderer.animated && SplatRenderer.normalizedDepth == .6f
                && !Tilt.open && scrim.pending() == 0, "Static preview renders offscreen");
        int draws = SplatRenderer.draws;
        check(DrawerScene.preview(context, 30) == thumbnail && draws == SplatRenderer.draws,
                "Reuse unchanged preview");
        check(DrawerScene.preview(context, 25) != thumbnail && SplatRenderer.normalizedDepth == .5f,
                "Radius change refreshes preview");
    }

    private void lifecycle() {
        DrawerScene.transition(context, 1f);
        draw(null);
        scrim.focus(false);
        check(!Tilt.open && scrim.pending() == 0, "Focus loss pauses motion");
        int before = scrim.invalidations;
        scrim.focus(true);
        check(scrim.invalidations > before, "Focus return requests a fresh draw");
        draw(null);
        android.os.SystemClock.now += 500;
        scrim.tick();
        check(!Tilt.open && scrim.pending() == 0, "Occluded scrim stops idle callbacks");
        draw(null);
        setMode(0);
        check(!DrawerScene.enabled(scrim) && !Tilt.open && scrim.pending() == 0,
                "Disabling the effect while open cancels animation");
        setMode(2);
        draw(null);
        scrim.detach();
        check(!Tilt.open && scrim.pending() == 0, "Detach releases frame callback and tilt");
    }

    private void power() {
        context.power.saving = true;
        DrawerScene.transition(context, 1f);
        int before = scrim.invalidations;
        Canvas staticFrame = draw(null);
        scrim.tick();
        check(SplatRenderer.output == staticFrame && !SplatRenderer.animated && scrim.pending() == 0 && !Tilt.open
                && scrim.invalidations == before, "Power saving leaves the background static");
        DrawerScene.transition(context, 0f);
        context.power.saving = false;
        ValueAnimator.animations = false;
        DrawerScene.transition(context, 1f);
        staticFrame = draw(null);
        check(SplatRenderer.output == staticFrame && !SplatRenderer.animated && scrim.pending() == 0 && !Tilt.open,
                "System-wide animation opt-out");
        DrawerScene.transition(context, 0f);
        ValueAnimator.animations = true;
    }

    public static void main(String[] args) {
        CheckDrawer test = new CheckDrawer();
        test.settings();
        test.transparentDrawer();
        test.rendering();
        test.power();
        test.preview();
        test.lifecycle();
    }
}
