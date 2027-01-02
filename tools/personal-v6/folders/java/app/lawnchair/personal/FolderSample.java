package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
import app.lawnchair.util.LawnchairUtilsKt;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;

/** The preview shares Studio's outer contour and the actual folder's automatic color. */
final class FolderSample extends View {
    private final FolderSession session;
    private final ArrayList<Drawable> icons = new ArrayList<>(16);
    private final ArrayList<FolderIcons> loaders = new ArrayList<>(16);
    private final WheelBand band = new WheelBand();
    private final FolderTriangle triangle = new FolderTriangle();
    private final Path path = new Path();
    private final RectF cells = new RectF();
    private LargeFolderGrid grid;
    private int pattern;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final FolderScene scene = new FolderScene(this);
    private final int tint, defaultTint, labelHeight;
    private final boolean custom;
    private final int autoColor;
    private final boolean roundFolder, roundCover, motion;
    private Decor decor;
    private long started;
    private boolean animate, opening;
    boolean showWheel;

    FolderSample(Context context, FolderSession session) {
        super(context);
        this.session = session;
        tint = LawnchairUtilsKt.resolveFolderPreviewColor(session.launcher);
        defaultTint = (tint & 0xffffff) | (LawnchairUtilsKt.originalFolderAlpha(session.launcher) << 24);
        custom = LawnchairUtilsKt.getCustomFolderColor(session.launcher) != 0;
        labelHeight = Math.round(46 * getResources().getDisplayMetrics().density);
        Target target = StudioRuntime.INSTANCE.target(session.icon);
        autoColor = target == null ? 0 : target.getColor();
        roundFolder = Target.round(context, false);
        roundCover = Target.round(context, true);
        PowerManager power = context.getSystemService(PowerManager.class);
        motion = ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode())
                && StudioStore.INSTANCE.design(context).getMotion() != Motion.STATIC;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scene.attach();
        for (ItemInfo item : session.info.getContents()) {
            if (item instanceof FolderInfo) {
                icons.add(NestedFolders.badge(session.launcher, (FolderInfo) item, 96));
                if (icons.size() == 16) break;
                continue;
            }
            if (!(item instanceof WorkspaceItemInfo)) continue;
            int index = icons.size();
            FolderIcons loader = new FolderIcons();
            loaders.add(loader);
            icons.add(null);
            loader.bind(session.launcher, (WorkspaceItemInfo) item, drawable -> {
                icons.set(index, drawable);
                invalidate();
            });
            if (icons.size() == 16) break;
        }
    }

    @Override protected void onDetachedFromWindow() {
        scene.detach();
        for (FolderIcons loader : loaders) loader.clear();
        loaders.clear();
        icons.clear();
        super.onDetachedFromWindow();
    }

    int color() { return autoColor == 0 ? 0xff9684ff : autoColor; }

    void showTab(int tab) {
        opening = tab == FolderSession.OPEN || (tab == FolderSession.DECOR && showWheel);
        pattern = session.format();
        int count = session.info.getContents().size();
        grid = pattern == FolderPattern.CLASSIC ? null
                : new LargeFolderGrid(pattern, session.width, session.height, count, 0);
        scene.request(session.mode == 2 ? session.blur : 0);
        decor = session.decoration();
        animate = decor != null && motion && decor.getAnimate() && decor.getIntensity() > 0;
        started = SystemClock.uptimeMillis();
        invalidate();
    }

    int shape() {
        if (opening && session.circular && session.desktop) return FolderArt.WHEEL;
        if (session.desktop && (session.width > 1 || session.height > 1))
            return FolderArt.expandedShape(pattern);
        if (session.cover && session.canCover()) {
            return (session.desktop ? FolderArt.COVER : FolderArt.DOCK_COVER) | (roundCover ? 16 : 0);
        }
        return (session.desktop ? FolderArt.CLASSIC : FolderArt.DOCK) | (roundFolder ? 16 : 0);
    }

    @Override protected void onDraw(Canvas canvas) {
        int usable = Math.max(1, getHeight() - labelHeight);
        int cx = getWidth() / 2, cy = usable / 2;
        scene.background(canvas, getWidth(), getHeight());
        scene.scrim(canvas);
        int shape = shape();
        boolean circle = shape == FolderArt.WHEEL;
        boolean cover = !circle && session.canCover() && session.cover;
        float side = Math.min(usable, getWidth() * .68f);
        float scale = side * .78f / Math.max(session.width, session.height);
        float w = circle ? side * .91f : scale * session.width;
        float h = circle ? w : scale * session.height;
        if (!circle && session.width == 1 && session.height == 1) w = h = side * .62f;
        bounds.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        float radius = Math.min(w, h) * FolderArt.rounding(shape);
        if (!cover) {
            int base = circle ? 0xb52b233d : defaultTint;
            if (!circle && grid != null && (base >>> 24) == 255
                    && !custom)
                base = (base & 0xffffff) | 0x72000000;
            paint.setColor(session.mode == 0 ? base : FolderGlass.tint(tint, session.opacity));
            path.rewind();
            if (shape == FolderArt.TRIANGLE) triangle.path(path, cx, cy, w);
            else path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
            if (session.mode == 2) scene.inside(canvas, path);
            canvas.drawPath(path, paint);
        }
        long elapsed = animate ? Math.min(2800, SystemClock.uptimeMillis() - started) : 0;
        if (decor != null) {
            FolderArt.draw(canvas, bounds, shape, autoColor, decor, elapsed / 1000f, 0);
            if (animate && elapsed < 2800 && isShown()) postInvalidateDelayed(34);
        }
        if (!circle && grid != null) {
            drawPage(canvas);
            return;
        }
        int columns = session.width == 1 ? (session.height == 1 ? 2 : 1) : session.width + 1;
        int rows = session.height == 1 ? (session.width == 1 ? 2 : 1) : session.height + 1;
        int count = Math.min(icons.size(), circle ? 8 : cover ? 1 : columns * rows);
        if (circle) {
            band.draw(canvas, cx, cy, w * .107f, w * .237f);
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
            app(canvas, i, x, y, half);
        }
    }

    private void app(Canvas canvas, int index, float x, float y, int half) {
        if (index >= icons.size()) return;
        Drawable drawable = icons.get(index);
        if (drawable == null) return;
        drawable.setBounds(Math.round(x) - half, Math.round(y) - half, Math.round(x) + half, Math.round(y) + half);
        drawable.draw(canvas);
    }

    private void drawPage(Canvas canvas) {
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float side = Math.min(bounds.width(), bounds.height());
        float inset = side * (FolderPattern.trio(pattern) ? .025f : .052f);
        float strip = grid.pageCount() > 1 ? side * .075f : 0;
        cells.set(bounds);
        cells.bottom -= strip;
        if (FolderPattern.trio(pattern)) cells.inset(strip / 2, 0);
        cells.inset(inset, inset);
        grid.iconSize(cells.width(), cells.height());
        if (FolderPattern.trio(pattern)) LargeFolderPanel.hub(canvas, cells, pattern, paint);
        for (int i = 0; i < grid.slotCount(); ++i) {
            float x = cells.left + grid.centerX(i, rtl) * cells.width();
            float y = cells.top + grid.centerY(i) * cells.height();
            float size = grid.sizeAt(i);
            if (i < grid.visibleCount()) {
                app(canvas, i, x, y, Math.round(size * .5f));
            } else {
                paint.setColor(0x44ffffff);
                canvas.drawRoundRect(x-size/2, y-size/2, x+size/2, y+size/2, size*.25f, size*.25f, paint);
                for (int j=0; j<4; ++j) app(canvas, i+j, x+(j%2-.5f)*size*.45f,
                        y+(j/2-.5f)*size*.45f, Math.round(size*.2f));
            }
        }
        if (strip > 0) {
            int pages = Math.min(5, grid.pageCount());
            for (int i=0; i<pages; ++i) {
                paint.setColor(i == 0 ? 0xffffffff : 0x72ffffff);
                float dx = (i - (pages - 1) * .5f) * side * .052f;
                canvas.drawCircle(bounds.centerX() + (rtl ? -dx : dx), bounds.bottom - strip * .55f,
                        Math.max(1, side * .013f), paint);
            }
        }
    }
}
