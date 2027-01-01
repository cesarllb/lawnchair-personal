package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import app.lawnchair.studio.Decor;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.StudioRuntime;
import app.lawnchair.studio.StudioStore;
import app.lawnchair.studio.Target;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;

/** The preview shares Studio's outer contour and the actual folder's automatic color. */
final class FolderSample extends View {
    private final FolderSession session;
    private final ArrayList<Drawable> icons = new ArrayList<>(9);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final int accent;
    private final int autoColor;
    private final boolean roundFolder, roundCover, motion;
    private Decor decor;
    private long started;
    private boolean animate, opening;
    boolean showWheel;

    FolderSample(Context context, FolderSession session, int accent) {
        super(context);
        this.session = session;
        this.accent = accent;
        Target target = StudioRuntime.INSTANCE.target(session.icon);
        autoColor = target == null ? 0 : target.getColor();
        roundFolder = Target.round(context, false);
        roundCover = Target.round(context, true);
        PowerManager power = context.getSystemService(PowerManager.class);
        motion = ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode())
                && StudioStore.INSTANCE.design(context).getMotion() != Motion.STATIC;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (ItemInfo item : session.info.getContents()) {
            if (item instanceof WorkspaceItemInfo) {
                icons.add(((WorkspaceItemInfo) item).newIcon(session.launcher));
                if (icons.size() == 9) break;
            }
        }
    }

    int color() { return autoColor == 0 ? 0xff9684ff : autoColor; }

    void showTab(int tab) {
        opening = tab == FolderSession.OPEN || (tab == FolderSession.DECOR && showWheel);
        decor = session.decoration();
        animate = decor != null && motion && decor.getAnimate() && decor.getIntensity() > 0;
        started = SystemClock.uptimeMillis();
        invalidate();
    }

    int shape() {
        if (opening && session.circular && session.desktop) return FolderArt.WHEEL;
        if (session.large()) return FolderArt.ONE_UI;
        if (session.desktop && (session.width > 1 || session.height > 1)) return FolderArt.EXPANDED;
        if (session.cover && session.canCover()) {
            return (session.desktop ? FolderArt.COVER : FolderArt.DOCK_COVER) | (roundCover ? 16 : 0);
        }
        return (session.desktop ? FolderArt.CLASSIC : FolderArt.DOCK) | (roundFolder ? 16 : 0);
    }

    @Override protected void onDraw(Canvas canvas) {
        int cx = getWidth() / 2, cy = getHeight() / 2;
        int shape = shape();
        boolean circle = shape == FolderArt.WHEEL;
        boolean cover = !circle && session.canCover() && session.cover;
        float side = Math.min(getHeight(), getWidth() * .68f);
        float scale = side * .78f / Math.max(session.width, session.height);
        float w = circle ? side * .91f : scale * session.width;
        float h = circle ? w : scale * session.height;
        if (!circle && session.width == 1 && session.height == 1) w = h = side * .62f;
        bounds.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        float radius = Math.min(w, h) * FolderArt.rounding(shape);
        if (!cover) {
            paint.setColor(circle ? 0xb52b233d : accent);
            if (!circle) paint.setAlpha(session.mode == 0 ? (session.large() ? 88 : 120) : session.opacity * 255 / 100);
            canvas.drawRoundRect(bounds, radius, radius, paint);
        }
        long elapsed = animate ? Math.min(2800, SystemClock.uptimeMillis() - started) : 0;
        if (decor != null) {
            FolderArt.draw(canvas, bounds, shape, autoColor, decor, elapsed / 1000f, 0);
            if (animate && elapsed < 2800 && isShown()) postInvalidateDelayed(34);
        }
        int columns = session.large() ? 3 : Math.min(session.width + 1, 3);
        int rows = session.large() ? 3 : Math.min(session.height + 1, 3);
        int count = Math.min(icons.size(), circle ? 8 : cover ? 1 : columns * rows);
        if (circle) {
            paint.setColor(0xffffe6d5);
            canvas.drawCircle(cx, cy, w * .107f, paint);
            paint.setColor(0xffbc6347);
            canvas.drawRoundRect(cx - w * .06f, cy - w * .037f, cx + w * .06f, cy + w * .042f,
                    w * .012f, w * .012f, paint);
        }
        float inset = !circle && !cover && FolderArt.rounding(shape) > .32f ? .125f : .045f;
        float stepX = w * (1 - 2 * inset) / columns, stepY = h * (1 - 2 * inset) / rows;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            float x = cover ? cx : circle ? cx + (float) Math.sin(angle) * w * .36f
                    : bounds.left + w * inset + (i % columns + .5f) * stepX;
            float y = cover ? cy : circle ? cy - (float) Math.cos(angle) * h * .36f
                    : bounds.top + h * inset + (i / columns + .5f) * stepY;
            int half = Math.round(cover ? w * .5f : circle ? w * .087f : Math.min(stepX, stepY) * .405f);
            Drawable app = icons.get(i);
            app.setBounds(Math.round(x) - half, Math.round(y) - half, Math.round(x) + half, Math.round(y) + half);
            app.draw(canvas);
        }
    }
}
