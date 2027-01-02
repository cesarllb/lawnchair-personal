package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.appwidget.AppWidgetHostView;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Map;
import java.util.Set;

/** Draw the existing widget hosts as cards without attaching, copying or resizing RemoteViews. */
public final class StackDeck {
    /** Protected ViewGroup operations are exposed only by LauncherAppWidgetHostView. */
    public interface Host {
        void stackVisible(Canvas canvas);
        void stackHidden(Canvas canvas, View view, long time);
        boolean stackTouch(MotionEvent event);
    }

    private final AppWidgetHostView anchor;
    private final Host host;
    private final int[] ids;
    private final View[] pages;
    private final Set<View> hidden;
    private final boolean outline;
    private final int surface;
    private final float density;
    private final StackMotion motion = new StackMotion();
    private final Path outlinePath = new Path();
    private final Matrix inverse = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
    private int width, height, active, start;
    private float progress, from, to, radius;
    private boolean dragging, reverse, rtl, animate;

    public StackDeck(AppWidgetHostView root, int base, int selected, Map<Integer, View> extra, Set<View> hiddenRoots) {
        anchor = root;
        host = (Host) root;
        hidden = hiddenRoots;
        density = root.getResources().getDisplayMetrics().density;
        surface = FolderTheme.isDark(root.getContext()) ? 0xff252631 : 0xfff6f4fb;
        ids = new int[extra.size() + 1];
        pages = new View[ids.length];
        ids[0] = base;
        int i = 0;
        for (Map.Entry<Integer, View> entry : extra.entrySet()) {
            ids[++i] = entry.getKey();
            pages[i] = entry.getValue();
            if (ids[i] == selected) active = i;
        }
        start = active;
        outline = root.getClipToOutline();
        // A provider may declare an outline much smaller than the widget cell.
        // Clip each card separately and restore the provider outline when unstacking.
        root.setClipToOutline(false);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> {
            float f = value.getAnimatedFraction();
            progress = f >= 1f ? to : from + (to - from) * (f * (1.6f - .6f * f));
            anchor.invalidate();
        });
        layout();
    }

    public void layout() {
        int w = anchor.getWidth(), h = anchor.getHeight();
        boolean rightToLeft = anchor.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        if (width == w && height == h && rtl == rightToLeft) return;
        stop();
        width = w;
        height = h;
        rtl = rightToLeft;
        motion.size(w, h);
        radius = Math.min(25f * density, Math.min(w, h) * .25f);
        outlinePath.rewind();
        outlinePath.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
        inverse.setScale(1f / StackMotion.FRONT, 1f / StackMotion.FRONT, w * .5f, h * .5f);
    }

    public void stop() {
        if (animator.isStarted()) animator.cancel();
        dragging = false;
        start = active;
        progress = 0;
        anchor.invalidate();
    }

    public void dispose() {
        stop();
        anchor.setClipToOutline(outline);
    }

    // Selection may also change from the stack editor or an accessibility action.
    public void selected(int id) {
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] != id) continue;
            if (active != i) {
                active = i;
                stop();
            }
            return;
        }
    }

    private boolean enabled() {
        return width > 0 && height > 0 && anchor.isShown() && anchor.getWindowVisibility() == View.VISIBLE
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    /** The native pager still arbitrates horizontal vs vertical gestures and sends one CANCEL. */
    public void track(MotionEvent event, float downX, boolean swiping, boolean tracking) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            stop();
            animate = enabled();
        } else if (!tracking || event.getPointerCount() != 1) {
            release();
        } else if (swiping && animate && width > 0 && event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = event.getX() - downX;
            reverse = (dx > 0) != rtl;
            dragging = true;
            start = reverse ? (active + ids.length - 1) % ids.length : active;
            float distance = Math.min(1f, Math.abs(dx) / (width * .90f));
            progress = reverse ? 1f - distance : distance;
            anchor.invalidate();
        }
    }

    /** Called before the synchronous preference notification changes the visible page. */
    public void turn(boolean forward) {
        if (animator.isStarted()) stop();
        boolean back = !forward;
        int target = (active + (forward ? 1 : ids.length - 1)) % ids.length;
        start = back ? target : active;
        if (!dragging || reverse != back) progress = back ? 1f : 0f;
        dragging = false;
        active = target;
        settle(back ? 0f : 1f, 330);
    }

    public void release() {
        if (!dragging) return;
        dragging = false;
        settle(reverse ? 1f : 0f, 220);
    }

    private void settle(float target, int duration) {
        if (!enabled() || progress == target) {
            stop();
            return;
        }
        from = progress;
        to = target;
        animator.setDuration(Math.max(110, Math.round(duration * Math.abs(target - progress))));
        animator.start();
    }

    /** Map taps and vertical provider scrolls to the centered card. Leave pager coordinates intact. */
    public boolean touch(MotionEvent event) {
        MotionEvent mapped = MotionEvent.obtain(event);
        try {
            mapped.transform(inverse);
            return host.stackTouch(mapped);
        } finally {
            mapped.recycle();
        }
    }

    // An update can replace the base provider's RemoteViews root even while it is hidden.
    private View baseRoot() {
        for (int i = anchor.getChildCount() - 1; i >= 0; i--) {
            View child = anchor.getChildAt(i);
            if (child.getVisibility() == View.INVISIBLE && hidden.contains(child)) return child;
        }
        return null;
    }

    public void draw(Canvas canvas) {
        if (width <= 0 || height <= 0) return;
        int count = Math.min(3, ids.length);
        motion.frame(ids.length, start, progress, rtl);
        long time = anchor.getDrawingTime();
        int outer = canvas.save();
        try {
            canvas.clipRect(0, 0, width, height);
            for (int i = 0; i < count; i++) {
                int saved = canvas.save();
                try {
                    // The opaque front covers most of the two lower cards at rest.
                    if (i < count - 1 && (progress == 0 || progress == 1)) {
                        float margin = (1 - StackMotion.FRONT) * .5f;
                        float dx = width * margin + radius + 1;
                        float dy = height * margin + 1;
                        if (2 * dx < width) canvas.clipOutRect(dx, dy, width - dx, height - dy);
                    }
                    drawCard(canvas, motion.cards[i], time);
                } finally {
                    canvas.restoreToCount(saved);
                }
            }
            dots(canvas);
        } finally {
            canvas.restoreToCount(outer);
        }
    }

    private void drawCard(Canvas canvas, StackMotion.Card card, long time) {
        float cx = width * .5f, cy = height * .5f;
        canvas.translate(card.x, 0);
        if (card.angle != 0) canvas.rotate(card.angle, cx, cy);
        canvas.scale(card.scale, card.scale, cx, cy);
        canvas.clipPath(outlinePath);
        canvas.drawColor(surface);
        if (card.index == active) {
            host.stackVisible(canvas);
        } else {
            View page = card.index == 0 ? baseRoot() : pages[card.index];
            if (page != null && page.getParent() == anchor && page.getVisibility() != View.GONE
                    && page.getWidth() > 0 && page.getHeight() > 0) host.stackHidden(canvas, page, time);
        }
        if (card.shade > 0) canvas.drawColor((Math.round(40 * card.shade) << 24) | 0x131524);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * density);
        paint.setColor(0x36ffffff);
        canvas.drawRoundRect(0, 0, width, height, radius, radius, paint);
    }

    // Use the cached index instead of looking up the selected ID in a map on every frame.
    private void dots(Canvas canvas) {
        float gap = Math.min(8 * density, (width - 12 * density) / ids.length);
        if (gap < density) return;
        float x = (width - (ids.length - 1) * gap) * .5f;
        float y = height - 8 * density;
        float r = gap * .68f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x82000000);
        canvas.drawRoundRect(x - r, y - r, width - x + r, y + r, r, r, paint);
        for (int i = 0; i < ids.length; i++) {
            boolean current = i == active;
            paint.setColor(current ? 0xffffffff : 0x88ffffff);
            canvas.drawCircle(x + (rtl ? ids.length - 1 - i : i) * gap, y, gap * (current ? .30f : .24f), paint);
        }
    }
}
