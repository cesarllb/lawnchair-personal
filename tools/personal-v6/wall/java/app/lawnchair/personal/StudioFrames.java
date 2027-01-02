package app.lawnchair.personal;

import android.os.PowerManager;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;

/** One clock per launcher. Other invalidations (widgets, drag, the drawer) must not
 * force a fresh full-screen artwork recording at the display's refresh rate. */
public final class StudioFrames {
    public final LiveBackdrop.Frame frame = new LiveBackdrop.Frame();
    private long previousDown = Long.MIN_VALUE;
    private long sample = -1;
    private int delay;

    public boolean press(MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN) return false;
        long down = event.getDownTime();
        if (down == previousDown) return false;
        previousDown = down;
        sample = -1;
        delay = 0;
        return true;
    }

    public static boolean visible(View root, PowerManager power) {
        return root.isAttachedToWindow() && root.isShown() && root.getAlpha() > 0f
                && (power == null || (power.isInteractive() && !power.isPowerSaveMode()));
    }

    public void reset() {
        frame.clear();
        sample = -1;
        delay = 0;
    }

    public long sample(Design design, long start) {
        long now = SystemClock.uptimeMillis();
        boolean dense = design.getArt() == Art.SPLATS || design.getArt() == Art.ORBIT;
        boolean pulse = now - start < 1251L;
        boolean active = pulse || (dense && SplatRenderer.isPanning());
        // Vsync-aligned. Leave a little slack for timer and input delivery.
        // A moving 3D scene contains thousands of translucent, overlapping quads.
        delay = active ? (dense ? 27 : 14) : (dense ? 43 : 36);
        // Always draw the trailing frame, even if another view invalidated the
        // root just before the pulse expired. Interactive mode then stops ticking.
        if (sample < 0 || now - sample >= delay || (!pulse && sample - start < 1251L)) {
            sample = now;
        }
        return sample;
    }

    public void post(View view, Runnable tick) {
        long remaining = sample + delay - SystemClock.uptimeMillis();
        // Dynamic mode schedules in onPreDraw before sampling the current
        // frame. Its expired deadline belongs to this traversal, not the next.
        if (delay == 0) view.postOnAnimation(tick);
        else view.postOnAnimationDelayed(tick, remaining > 0 ? remaining : delay);
    }
}
