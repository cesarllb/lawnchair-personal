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
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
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

/** The editor uses the same item order, artwork, geometry and rotation as the desktop. */
final class FolderSample extends View {
    private final FolderSession session;
    private final ArrayList<ItemInfo> contents = new ArrayList<>();
    private final ArrayList<FolderIcons> loaders = new ArrayList<>();
    private final Drawable[] icons;
    private final FolderTriangle triangle = new FolderTriangle();
    private final Path path = new Path();
    private final RectF cells = new RectF();
    private final RectF contour = new RectF();
    private LargeFolderGrid grid;
    private OrbitWheel wheel;
    private ValueAnimator coast;
    private boolean tracking;
    private final int slop;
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
    private boolean animate;

    FolderSample(Context context, FolderSession session) {
        super(context);
        this.session = session;
        for (ItemInfo item : session.info.getContents())
            if (item instanceof WorkspaceItemInfo || item instanceof FolderInfo) contents.add(item);
        icons = new Drawable[contents.size()];
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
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
        for (int i = 0; i < Math.min(16, icons.length); ++i) load(i);
        rotateGrid();
    }

    private void load(int index) {
        if (icons[index] != null) return;
        ItemInfo item = contents.get(index);
        if (item instanceof FolderInfo) {
            icons[index] = NestedFolders.badge(session.launcher, (FolderInfo) item, 96);
        } else {
            FolderIcons loader = new FolderIcons();
            loaders.add(loader);
            loader.bind(session.launcher, (WorkspaceItemInfo) item, drawable -> {
                icons[index] = drawable;
                invalidate();
            });
        }
    }

    @Override protected void onDetachedFromWindow() {
        stopRotation();
        scene.detach();
        for (FolderIcons loader : loaders) loader.clear();
        loaders.clear();
        java.util.Arrays.fill(icons, null);
        super.onDetachedFromWindow();
    }

    int color() { return autoColor == 0 ? 0xff9684ff : autoColor; }

    private boolean popup;

    void showTab(int tab) {
        boolean wasPopup = popup;
        popup = tab == FolderSession.POPUP;
        int next = popup ? session.popup : session.format();
        if (pattern != next || wasPopup != popup) {
            stopRotation();
            wheel = !popup && next == FolderPattern.RADIAL && icons.length > 1 ? new OrbitWheel(icons.length) : null;
        }
        pattern = next;
        grid = pattern == FolderPattern.CLASSIC ? null
                : new LargeFolderGrid(pattern, popup ? FolderPresentation.width(pattern) : session.width,
                        popup ? FolderPresentation.height(pattern) : session.height, icons.length, 0);
        rotateGrid();
        scene.request(session.mode == 2 ? session.blur : 0);
        decor = session.decoration();
        animate = decor != null && motion && decor.getAnimate() && decor.getIntensity() > 0;
        started = SystemClock.uptimeMillis();
        invalidate();
    }

    private void stopRotation() {
        if (coast != null) coast.cancel();
        coast = null;
        tracking = false;
    }

    private void rotateGrid() {
        if (wheel == null || grid == null) return;
        grid.setRotation((float) wheel.angle(0));
        if (isAttachedToWindow())
            for (int i = 0; i < wheel.slots; ++i) load(wheel.item(i));
        invalidate();
    }

    void advance() {
        if (wheel == null) return;
        stopRotation();
        snap(Math.round(wheel.position()) + 1);
    }

    private void snap(double target) {
        double from = wheel.position();
        if (!motion || !ValueAnimator.areAnimatorsEnabled() || Math.abs(target - from) < .001) {
            wheel.setPosition(target);
            rotateGrid();
            return;
        }
        coast = ValueAnimator.ofFloat(0, 1);
        coast.setDuration(wheel.duration(target));
        coast.setInterpolator(new DecelerateInterpolator(1.5f));
        coast.addUpdateListener(a -> {
            wheel.setPosition(from + (target - from) * a.getAnimatedFraction());
            rotateGrid();
        });
        coast.start();
    }

    // Only reserve a drag that starts on the actual dial. Horizontal gestures
    // on the surrounding wallpaper continue to navigate the editor tabs.
    boolean rotate(MotionEvent event) {
        if (wheel == null) return false;
        float x = event.getX() - cells.centerX(), y = event.getY() - cells.centerY();
        float side = Math.min(cells.width(), cells.height());
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!OrbitLayout.onRing(x, y, side)) return false;
            stopRotation();
            tracking = true;
            wheel.begin(x, y, event.getEventTime());
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (!tracking) return false;
        boolean cancel = action == MotionEvent.ACTION_CANCEL || event.getPointerCount() > 1;
        if (!cancel && action == MotionEvent.ACTION_MOVE) {
            wheel.move(x, y, event.getEventTime(), slop, Math.round(OrbitLayout.ORBIT * side));
            if (wheel.dragged()) rotateGrid();
        } else if (cancel || action == MotionEvent.ACTION_UP) {
            tracking = false;
            getParent().requestDisallowInterceptTouchEvent(false);
            snap(wheel.release(!cancel && motion));
        }
        return true;
    }

    int shape() {
        if (popup) return FolderArt.expandedShape(pattern);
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
        boolean cover = !popup && session.canCover() && session.cover;
        float side = Math.min(usable, getWidth() * .6f);
        float scale = side * .9f / Math.max(session.width, session.height);
        float w = scale * session.width, h = scale * session.height;
        if (session.width == 1 && session.height == 1) w = h = side * .65f;
        if (popup) {
            w = Math.min(getWidth() * .64f, side * .9f * FolderPresentation.aspect(pattern));
            h = w / FolderPresentation.aspect(pattern);
        }
        bounds.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        float shortSide = Math.min(w, h);
        float radius = shortSide * FolderArt.rounding(shape);
        float strip = grid != null && grid.pageCount() > 1 ? shortSide * .075f : 0;
        boolean shaped = FolderSilhouette.custom(pattern);
        contour.set(bounds);
        contour.bottom -= strip;
        if (FolderPattern.trio(pattern) || (shaped && session.width == session.height))
            contour.inset(strip * .5f, 0);
        cells.set(contour);
        float padding = shortSide * (FolderPattern.trio(pattern) ? .025f : .052f);
        cells.inset(padding, padding);
        if (!cover) {
            int base = defaultTint;
            if (grid != null && (base >>> 24) == 255 && !custom)
                base = (base & 0xffffff) | 0x72000000;
            paint.setColor(session.mode == 0 ? base : FolderGlass.tint(tint, session.opacity));
            path.rewind();
            if (shape == FolderArt.TRIANGLE) triangle.path(path, cx, cy, w);
            else if (shaped) FolderSilhouette.path(path, contour, pattern);
            else path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
            if (session.mode == 2) scene.inside(canvas, path);
            canvas.drawPath(path, paint);
        }
        long elapsed = animate ? Math.min(2800, SystemClock.uptimeMillis() - started) : 0;
        if (!popup && decor != null) {
            float rotation = wheel == null ? 0 : (float) wheel.angle(0);
            FolderArt.draw(canvas, shaped ? contour : bounds, shape, autoColor, decor, elapsed / 1000f, rotation);
            if (animate && elapsed < 2800 && isShown()) postInvalidateDelayed(34);
        }
        if (grid != null) drawPage(canvas, strip);
        else drawClassic(canvas, cover, w, h, shape);
    }

    private void drawClassic(Canvas canvas, boolean cover, float w, float h, int shape) {
        int columns = session.width == 1 ? (session.height == 1 ? 2 : 1) : session.width + 1;
        int rows = session.height == 1 ? (session.width == 1 ? 2 : 1) : session.height + 1;
        if (popup) columns = rows = 2;
        int count = Math.min(icons.length, cover ? 1 : columns * rows);
        float inset = !cover && FolderArt.rounding(shape) > .32f ? .125f : .045f;
        float stepX = w * (1 - 2 * inset) / columns, stepY = h * (1 - 2 * inset) / rows;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < count; i++) {
            int col = rtl ? columns - 1 - i % columns : i % columns;
            float x = cover ? bounds.centerX() : bounds.left + w * inset + (col + .5f) * stepX;
            float y = cover ? bounds.centerY() : bounds.top + h * inset + (i / columns + .5f) * stepY;
            app(canvas, i, x, y, Math.round(cover ? w * .5f : Math.min(stepX, stepY) * .405f));
        }
    }

    private void app(Canvas canvas, int index, float x, float y, int half) {
        if (index >= icons.length) return;
        Drawable drawable = icons[index];
        if (drawable == null) return;
        drawable.setBounds(Math.round(x) - half, Math.round(y) - half, Math.round(x) + half, Math.round(y) + half);
        drawable.draw(canvas);
    }

    private void drawPage(Canvas canvas, float strip) {
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float side = Math.min(bounds.width(), bounds.height());
        grid.iconSize(cells.width(), cells.height());
        if (FolderPattern.trio(pattern) || pattern == FolderPattern.RADIAL) LargeFolderPanel.hub(canvas, cells, pattern, paint);
        for (int draw = 0; draw < grid.slotCount(); ++draw) {
            int i = grid.drawSlot(draw);
            float x = cells.left + grid.centerX(i, rtl) * cells.width();
            float y = cells.top + grid.centerY(i) * cells.height();
            float size = grid.sizeAt(i);
            if (i < grid.visibleCount()) {
                int index = wheel == null ? i : wheel.item(i);
                int alpha = wheel == null ? 255 : Math.round(255 * wheel.opacity(i));
                if (alpha < 255 && index < icons.length && icons[index] != null) icons[index].setAlpha(alpha);
                app(canvas, index, x, y, Math.round(size * .5f));
                if (alpha < 255 && index < icons.length && icons[index] != null) icons[index].setAlpha(255);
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
