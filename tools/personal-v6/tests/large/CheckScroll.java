package app.lawnchair.personal;

import static app.lawnchair.personal.FolderPattern.*;
import static android.view.MotionEvent.*;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.*;
import java.util.HashSet;

public class CheckScroll implements FolderScroll.Pages {
    final FolderIcon icon = new FolderIcon();
    final RectF cells = new RectF(), plate;
    final LargeFolderPanel panel;
    final FolderScroll scroll;
    final Path outline = new Path();
    final HashSet<Integer> seen = new HashSet<>();
    int blocks;

    CheckScroll(int kind, int width, int height, int count, boolean on) {
        FolderInfo info = icon.mInfo = new FolderInfo();
        info.options = kind | (on ? FolderPresentation.CONTINUOUS : 0);
        info.spanX = width;
        info.spanY = height;
        for (int i = 0; i < count; i++) info.getContents().add(new WorkspaceItemInfo());
        plate = new RectF(width * 180, height * 180);
        cells.set(plate);
        panel = new LargeFolderPanel(count, 2, true);
        if (FolderLook.large(icon) || LargeFolderPanel.continuousClassic(icon)) {
            panel.configure(icon);
            panel.clip(outline, plate, panel.layout(plate, cells));
        }
        scroll = panel.scroll;
    }

    boolean event(int action, float x, float y) {
        return scroll.intercept(new MotionEvent(action, x, y), false);
    }

    void down() {
        assert !event(ACTION_DOWN, cells.centerX(), cells.centerY());
        assert icon.parent.disallow;
    }

    void drag(float blocks) {
        down();
        float y = cells.centerY() - blocks * cells.height() * scroll.viewport.step - Math.copySign(8f, blocks);
        assert event(ACTION_MOVE, cells.centerX(), y);
        assert event(ACTION_UP, cells.centerX(), y);
        assert !icon.parent.disallow;
    }

    public void drawBlock(Canvas canvas, int block, boolean rtl, int ink) {
        assert ++blocks <= 2;
        LargeFolderGrid grid = panel.page(block);
        assert grid.pageCount() == 1;
        assert grid.slotCount() == grid.visibleCount();
        grid.iconSize(cells.width(), cells.height());
        assert Math.abs(canvas.shift / cells.height() - scroll.viewport.shift(block)) < .00001;
        for (int i = 0; i < grid.visibleCount(); ++i) {
            int index = grid.start() + i;
            float x = cells.left + grid.centerX(i, rtl) * cells.width();
            float y = cells.top + grid.centerY(i) * cells.height() + canvas.shift;
            float size = grid.sizeAt(i);
            if (size <= 0) continue;
            assert y - size / 2 >= cells.top - .001 && y + size / 2 <= cells.bottom + .001;
            Object item = scroll.itemAt(x, y);
            if (item != null) {
                assert item == icon.mInfo.getContents().get(index) : icon.mInfo.options + " at " + index;
                seen.add(index);
            }
        }
    }

    void render() {
        blocks = 0;
        Canvas canvas = new Canvas();
        scroll.draw(canvas, this, -1);
        assert blocks > 0 && canvas.shift == 0 && canvas.rects == 2;
    }

    static void walk(int kind, int w, int h, int capacity) {
        int n = capacity * 3 + 1;
        assert new CheckScroll(kind, w, h, capacity, true).scroll == null;
        assert new CheckScroll(kind, w, h, n, false).scroll == null;
        CheckScroll check = new CheckScroll(kind, w, h, n, true);
        if (kind == RADIAL) {
            assert check.scroll == null && check.panel.wheel != null;
            return;
        }
        assert check.scroll != null && check.panel.wheel == null;
        for (int direction : new int[]{0, 1}) {
            check.seen.clear();
            check.icon.direction = direction;
            check.render();
            for (int step = 0; step < 60; step++) {
                check.drag(.0625f);
                check.render();
            }
            assert check.seen.size() == n : kind + " " + w + "x" + h + " " + check.seen;
            float last = check.scroll.viewport.offset;
            assert last > 2 && last <= 3;
            check.drag(100);
            assert check.scroll.viewport.offset == last;
            check.drag(-100);
            assert check.scroll.viewport.offset == 0;
        }
        check.scroll.dispose();
        assert check.icon.listener == null;
    }

    static void touch() {
        CheckScroll c = new CheckScroll(ONE_UI, 2, 2, 10, true);
        FolderScroll s = c.scroll;
        float x = c.cells.centerX(), y = c.cells.centerY();
        assert s.itemAt(-1, y) == null;
        assert s.itemAt(x, y) == c.icon.mInfo.getContents().get(4);
        c.down();
        assert !c.event(ACTION_MOVE, x, y + 7) && !c.event(ACTION_UP, x, y);
        assert !c.icon.parent.disallow;
        c.down();
        assert c.event(ACTION_MOVE, x + 40, y + 20) && !c.icon.parent.disallow;
        assert c.event(ACTION_UP, x, y) && s.viewport.offset == 0;
        c.down();
        assert !s.intercept(new MotionEvent(ACTION_MOVE, x, y - 90), true);
        assert !c.icon.parent.disallow && s.viewport.offset == 0;
        c.down();
        MotionEvent two = new MotionEvent(ACTION_MOVE, x, y);
        two.pointers = 2;
        assert s.intercept(two, false) && c.event(ACTION_UP, x, y);
        assert !c.icon.parent.disallow;
        c.down();
        assert c.event(ACTION_MOVE, x, y - 53);
        assert !c.event(ACTION_CANCEL, x, y) && !c.icon.parent.disallow;
        assert Math.abs(s.viewport.offset - 45 / c.cells.height()) < .0001;
        c.drag(1);
        assert Math.abs(s.viewport.offset - 1f/3) < .00001;
        assert s.itemAt(x, y) == c.icon.mInfo.getContents().get(7);
        assert s.itemAt(x, y + c.cells.height()/3) == null;
        c.icon.context.manager.explore = true;
        assert !c.event(ACTION_DOWN, x, y) && !c.icon.parent.disallow;
        assert !c.event(ACTION_UP, x, y);
        c.icon.context.manager.explore = false;
        CheckScroll shape = new CheckScroll(HEART, 2, 2, 20, true);
        assert shape.outline.closed && shape.outline.rects == 0;
        shape.drag(.5f);
        assert shape.outline.rects == 1;
        shape.drag(-.7f);
        assert shape.outline.closed && shape.outline.rects == 0;
        VelocityTracker.speed = -800;
        shape.drag(.2f);
        assert ValueAnimator.last.isRunning();
        shape.down();
        assert !ValueAnimator.last.isRunning() && shape.event(ACTION_UP, x, y);
        shape.drag(.2f);
        float from = shape.scroll.viewport.offset;
        ValueAnimator.last.finish();
        assert shape.scroll.viewport.offset > from;
        shape.drag(.2f);
        assert ValueAnimator.last.isRunning();
        shape.icon.listener.onViewDetachedFromWindow(shape.icon);
        assert !ValueAnimator.last.isRunning();
        shape.scroll.dispose();
        assert VelocityTracker.count == 0;
    }

    public static void main(String[] args) {
        for (int kind : CHOICES) {
            if (kind == CLASSIC) continue;
            for (int w = 1; w <= 3; w++) for (int h = 1; h <= 3; h++) {
                if (compatible(kind, w, h, 20)) walk(kind, w, h, capacity(kind, w, h));
            }
        }
        walk(CLASSIC, 2, 2, 9);
        walk(CLASSIC, 3, 3, 16);
        walk(CLASSIC, 1, 3, 4);
        walk(CLASSIC, 3, 1, 4);
        touch();
        System.out.println("Continuous folder scrolling, edge sizing, RTL, hit tests and gestures OK");
    }
}
