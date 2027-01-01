package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import app.lawnchair.studio.Decor;
import app.lawnchair.studio.DecorRenderer;
import app.lawnchair.studio.Kind;
import app.lawnchair.studio.Target;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;

/** Lightweight preview. Never borrow a drawable or a view from the live folder. */
final class FolderSample extends View {
    private final FolderSession session;
    private final ArrayList<Drawable> icons = new ArrayList<>(9);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final Target target;
    private final int accent;
    private Decor decor;
    private long started;
    private boolean opening;

    FolderSample(Context context, FolderSession session, int accent) {
        super(context);
        this.session = session;
        this.accent = accent;
        target = new Target(session.id, Kind.FOLDER, bounds, accent, !session.desktop);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (ItemInfo item : session.info.getContents()) {
            if (item instanceof WorkspaceItemInfo) {
                icons.add(((WorkspaceItemInfo) item).newIcon(session.launcher));
                if (icons.size() == 9) break;
            }
        }
    }

    void showTab(int tab) {
        opening = tab == FolderSession.OPEN;
        decor = session.decoration();
        started = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        int cx = getWidth() / 2, cy = getHeight() / 2;
        float side = Math.min(getHeight(), getWidth() * .58f);
        float unit = side * .225f;
        boolean circle = opening && session.circular && session.desktop;
        boolean cover = !circle && session.canCover() && session.cover;
        float w = circle ? side * .83f : unit * (session.width + .48f);
        float h = circle ? w : unit * (session.height + .48f);
        bounds.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        float radius = Math.min(w, h) * (circle ? .5f : .22f);
        if (!cover) {
            paint.setColor(accent);
            paint.setAlpha(session.mode == 0 ? (session.large() ? 88 : 120) : session.opacity * 255 / 100);
            canvas.drawRoundRect(bounds, radius, radius, paint);
        }
        long elapsed = SystemClock.uptimeMillis() - started;
        if (!circle && decor != null) {
            DecorRenderer.INSTANCE.draw(canvas, target, decor, Math.min(elapsed, 2200) / 1000f);
            if (decor.getAnimate() && elapsed < 2200 && ValueAnimator.areAnimatorsEnabled()) {
                postInvalidateOnAnimation();
            }
        }
        int columns = session.large() ? 3 : Math.min(session.width + 1, 3);
        int rows = session.large() ? 3 : Math.min(session.height + 1, 3);
        int count = Math.min(icons.size(), circle ? 8 : cover ? 1 : columns * rows);
        if (circle) {
            paint.setColor(accent);
            canvas.drawCircle(cx, cy, w * .12f, paint);
        }
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            float x = cover ? cx : circle ? cx + (float) Math.sin(angle) * w * .352f
                    : bounds.left + (i % columns + .5f) * w / columns;
            float y = cover ? cy : circle ? cy - (float) Math.cos(angle) * h * .352f
                    : bounds.top + (i / columns + .5f) * h / rows;
            int half = Math.round(cover ? w * .5f : circle ? w * .10f
                    : Math.min(w / columns, h / rows) * .39f);
            Drawable app = icons.get(i);
            app.setBounds(Math.round(x) - half, Math.round(y) - half, Math.round(x) + half, Math.round(y) + half);
            app.draw(canvas);
        }
    }
}
