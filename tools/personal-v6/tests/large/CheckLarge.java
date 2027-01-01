package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.icons.DotRenderer;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;

import static app.lawnchair.personal.FolderPattern.*;

public final class CheckLarge {
    private static void close(float x, float y) {
        assert Math.abs(x - y) < .001f : x + " != " + y;
    }

    private static FolderIcon folder(int kind, int w, int h, int count) {
        FolderIcon icon = new FolderIcon();
        FolderInfo info = icon.mInfo = new FolderInfo();
        info.spanX = w;
        info.spanY = h;
        info.options = kind | FolderLook.CIRCULAR | 0x10;
        for (int i = 0; i < count; ++i) info.getContents().add(new WorkspaceItemInfo());
        return icon;
    }

    private static void compatibility() {
        assert !FolderLook.large(null);
        for (int w = 1; w <= 3; ++w) for (int h = 1; h <= 3; ++h) {
            for (int kind : CHOICES) for (int count = 1; count <= 4; ++count) {
                FolderIcon icon = folder(kind, w, h, count);
                boolean expected = kind == ONE_UI ? w == 2 && h == 2
                        : kind == CAPSULE ? count >= 2 && (w == 1 ^ h == 1)
                        : kind == HERO ? count >= 2 && w >= 2 && h >= 2
                        : kind == TRIANGLE || kind == CIRCLE ? count >= 3 && w == h && w > 1
                        : false;
                assert FolderLook.large(icon) == expected;
                assert FolderLook.format(icon.mInfo) == (expected ? kind : CLASSIC);
                assert FolderLook.circular(icon.mInfo);
                icon.mInfo.container = -101;
                assert !FolderLook.large(icon) && !FolderLook.circular(icon.mInfo);
                icon.mInfo.container = -100;
                icon.mInfo.getContents().set(0, new Object());
                if (kind != ONE_UI) assert !FolderLook.large(icon);
            }
        }
    }

    private static void slots(int kind, LargeFolderGrid grid, RectF cells, boolean rtl) {
        float w = cells.width(), h = cells.height();
        assert grid.indexAt(-.01f, .2f, rtl) == -1;
        assert grid.indexAt(.5f, 1, rtl) == -1;
        assert grid.indexAt(Float.NaN, .1f, rtl) == -1;
        if (trio(kind)) {
            float y = LargeFolderGrid.hubY(kind);
            for (float dx : new float[]{-.075f, 0, .075f}) assert grid.indexAt(.5f + dx, y, rtl) == -1;
        }
        // The native pager may receive DOWN before its first draw.
        for (int i = 0; i < grid.slotCount(); ++i) {
            int expected = i < grid.visibleCount() ? i : -1;
            assert grid.indexAt(grid.centerX(i, rtl), grid.centerY(i), rtl) == expected;
        }
        float base = grid.iconSize(w, h);
        assert base > 0;
        if (kind == HERO && grid.visibleCount() > 1) assert grid.sizeAt(0) > grid.sizeAt(1);
        int n = kind == ONE_UI ? 9 : grid.slotCount();
        for (int i = 0; i < n; ++i) {
            int expected = i < grid.visibleCount() ? i : -1;
            float x = grid.centerX(i, rtl), y = grid.centerY(i), r = grid.sizeAt(i) * .5f;
            close(x + grid.centerX(i, !rtl), 1);
            assert r > 0 && r <= Math.min(x, 1 - x) * w && r <= Math.min(y, 1 - y) * h;
            float dx = kind == ONE_UI ? .16f : .85f * r / w;
            float dy = kind == ONE_UI ? .16f : .85f * r / h;
            assert grid.indexAt(x - dx, y + dy, rtl) == expected;
            assert grid.indexAt(x + dx, y - dy, rtl) == expected;
            for (int j = 0; j < i; ++j) {
                float gapX = Math.abs(x - grid.centerX(j, rtl)) * w;
                float gapY = Math.abs(y - grid.centerY(j)) * h;
                assert Math.max(gapX, gapY) >= r + grid.sizeAt(j) * .5f : "Overlap " + i + "/" + j;
            }
        }
    }

    private static void badges(int kind, LargeFolderPanel panel, LargeFolderGrid grid, RectF cells,
                               int count, boolean rtl) {
        Canvas canvas = new Canvas();
        DotRenderer renderer = new DotRenderer();
        panel.reset(renderer, 144);
        for (int n = 0; n < count; ++n) panel.record(n + 1);
        panel.scale = 0;
        panel.badges(canvas, grid, grid.start(), 0, rtl);
        assert renderer.values.isEmpty();
        panel.scale = 1;
        float shift = rtl ? 44 : -44;
        panel.badges(canvas, grid, grid.start(), shift, rtl);
        assert renderer.values.size() == grid.slotCount();
        for (int i = 0; i < grid.slotCount(); ++i) {
            int first = grid.start() + i;
            int expected = first + 1;
            if (i == grid.visibleCount()) {
                for (int j = first + 1; j < count; ++j) expected += j + 1;
            }
            assert renderer.values.get(i) == expected;
            assert renderer.rtl.get(i) == rtl;
            int side = Math.round(grid.sizeAt(i));
            // Shift badge anchors inward on the capsule's curved ends.
            int inset = kind == CAPSULE ? Math.round(side * .16f) : 0;
            assert renderer.sides.get(i) == side - 2 * inset;
            float x = cells.left + shift + grid.centerX(i, rtl) * cells.width();
            float y = cells.top + grid.centerY(i) * cells.height();
            assert Math.abs(renderer.x.get(i) - x) <= 1 && Math.abs(renderer.y.get(i) - y) <= 1;
        }
        panel.reset(renderer, 144);
        for (int i = 0; i < count; ++i) panel.record(0);
        panel.badges(canvas, grid, grid.start(), 0, rtl);
        assert renderer.values.size() == grid.slotCount();
    }

    private static RectF layout(int kind, LargeFolderPanel panel, float w, float h, boolean paged) {
        RectF plate = new RectF(w, h);
        float dots = paged ? Math.min(h * .13f, 27) : 0;
        RectF cells = new RectF(w, h - dots);
        float radius = panel.layout(plate, cells);
        assert cells.left > plate.left && cells.top > plate.top;
        assert cells.bottom + dots < plate.bottom && cells.right < plate.right;
        if (trio(kind)) close(plate.width(), plate.height());
        if (kind == HERO || kind == CAPSULE) {
            close(plate.width(), w);
            close(plate.height(), h);
        }
        close(radius, Math.min(w, h) * (kind == CAPSULE || kind == CIRCLE ? .5f : .215f));
        Path clip = new Path();
        panel.clip(clip, plate, radius);
        Canvas canvas = new Canvas();
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(0xff123456);
        panel.rim(canvas, plate, radius, 0x00123456);
        assert canvas.rects + canvas.paths == 0;
        panel.draw(canvas, plate, radius, fill);
        if (kind == TRIANGLE) {
            assert clip.closed && clip.arcs == 3 && canvas.outline == clip;
            close(clip.sweep, 360);
            assert canvas.paths == 2 && canvas.rects == 0;
        } else {
            assert clip.rects == 1 && canvas.rects == 2 && canvas.paths == 0;
            close(clip.radius, canvas.radius);
        }
        if (trio(kind)) {
            assert canvas.circles == 3;
            close(canvas.x, cells.centerX());
            close(canvas.y, cells.top + cells.height() * LargeFolderGrid.hubY(kind));
        } else assert canvas.circles == 0;
        return cells;
    }

    private static void pages(int kind, int w, int h, int count) {
        LargeFolderPanel panel = new LargeFolderPanel(count, 3, true);
        panel.configure(folder(kind, w, h, count));
        int capacity = kind == ONE_UI ? 9 : kind == HERO ? 5 : kind == CAPSULE ? Math.max(w, h) + 1 : 3;
        int total = panel.page(0).pageCount();
        assert total >= 1 && total <= Math.max(1, count);
        assert panel.page(-1).start() == 0;
        assert panel.page(total).start() == panel.page(total - 1).start();
        RectF cells = layout(kind, panel, w * 176f, h * 213f - 34, total > 1);
        int next = 0;
        for (int page = 0; page < total; ++page) {
            LargeFolderGrid grid = panel.page(page);
            assert grid.pageCount() == total && grid.start() == next;
            assert grid.slotCount() == Math.min(capacity, count - next);
            boolean overflow = kind == ONE_UI && count - next > capacity;
            assert grid.visibleCount() == grid.slotCount() - (overflow ? 1 : 0);
            if (count != 0) assert grid.visibleCount() > 0;
            for (boolean rtl : new boolean[]{false, true}) {
                slots(kind, grid, cells, rtl);
                if (count <= 26) badges(kind, panel, grid, cells, count, rtl);
            }
            next += grid.visibleCount();
        }
        assert next == count;
    }

    public static void main(String[] args) {
        compatibility();
        LargeFolderPanel panel = new LargeFolderPanel(12, 3, true);
        assert panel.color(0xff123456) == 0x72123456;
        assert panel.color(0x00123456) == 0x00123456;
        assert panel.color(0x9e123456) == 0x9e123456;
        assert new LargeFolderPanel(2, 3, false).color(0xff123456) == 0xff123456;
        for (float w : new float[]{80, 240, 480, 720}) {
            for (float h : new float[]{100, 270, 490, 700}) layout(ONE_UI, panel, w, h, true);
        }
        for (int kind : CHOICES) if (kind != CLASSIC) {
            for (int w = 1; w <= 3; ++w) for (int h = 1; h <= 3; ++h) {
                for (int count = 0; count <= 250; ++count) {
                    if (compatible(kind, w, h, count)) pages(kind, w, h, count);
                }
            }
        }
        System.out.println("Large folder layouts, clipping, paging, RTL, direct taps, overflow and badges OK");
    }
}
