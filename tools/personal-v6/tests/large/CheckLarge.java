package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.RectF;
import com.android.launcher3.icons.DotRenderer;
import java.util.Arrays;

public final class CheckLarge {
    public static void main(String[] args) {
        for (int count = 0; count <= 250; count++) {
            int start = 0;
            do {
                int remaining = count - start;
                LargeFolderGrid grid = new LargeFolderGrid(remaining);
                int direct = remaining > 9 ? 8 : remaining;
                assert grid.slotCount() == (remaining > 9 ? 9 : direct);
                for (boolean rtl : new boolean[]{false, true}) {
                    for (int i = 0; i < 9; i++) {
                        int expected = i < direct ? i : -1;
                        float x = grid.centerX(i, rtl), y = grid.centerY(i);
                        assert grid.indexAt(x, y, rtl) == expected;
                        assert grid.indexAt(x - .16f, y + .16f, rtl) == expected;
                        assert grid.indexAt(x + .16f, y - .16f, rtl) == expected;
                        assert Math.abs(x - grid.centerX(i, !rtl)) > .6f || i % 3 == 1;
                    }
                    assert grid.indexAt(-.01f, .2f, rtl) == -1;
                    assert grid.indexAt(.5f, 1, rtl) == -1;
                    assert grid.indexAt(Float.NaN, .1f, rtl) == -1;
                }
                start += direct;
            } while (start < count);
            assert start == count;
        }

        LargeFolderPanel panel = new LargeFolderPanel(12, 3, true);
        assert panel.color(0xff123456) == 0x72123456;
        assert panel.color(0x00123456) == 0x00123456;
        assert panel.color(0x9e123456) == 0x9e123456;
        assert new LargeFolderPanel(2, 3, false).color(0xff123456) == 0xff123456;
        Canvas canvas = new Canvas();
        for (float w : new float[]{80, 240, 480, 720}) {
            for (float h : new float[]{100, 270, 490, 700}) {
                RectF plate = new RectF(w, h);
                float dots = Math.min(h * .13f, 27);
                RectF cells = new RectF(w, h - dots);
                float r = panel.layout(plate, cells);
                assert r > 0 && r < Math.min(plate.width(), plate.height()) / 2;
                assert cells.left > plate.left && cells.top > plate.top;
                assert cells.bottom + dots < plate.bottom && cells.right < plate.right;
                float size = new LargeFolderGrid(12).iconSize(cells.width(), cells.height());
                assert size > 0 && size * 3 < Math.min(cells.width(), cells.height());
                panel.rim(canvas, plate, r, 0x00123456);
                assert canvas.strokes == 0;
            }
        }

        DotRenderer renderer = new DotRenderer();
        panel.reset(renderer, 144);
        for (int n : new int[]{0, 2, 0, 0, 3, 0, 0, 1, 2, 3, 0, 6}) panel.record(n);
        LargeFolderGrid grid = new LargeFolderGrid(12);
        panel.scale = 0;
        panel.badges(canvas, grid, 0, 0, false);
        assert renderer.values.isEmpty();
        panel.scale = 1;
        panel.badges(canvas, grid, 0, 0, false);
        assert renderer.values.equals(Arrays.asList(2, 3, 1, 11));
        int lastX = renderer.x.get(3);
        panel.badges(canvas, grid, 0, -44, false);
        assert renderer.x.get(7) == lastX - 44;
        panel.badges(canvas, grid, 0, 0, true);
        assert renderer.x.get(11) < lastX;
        renderer.values.clear();
        panel.badges(canvas, new LargeFolderGrid(4), 8, 0, false);
        assert renderer.values.equals(Arrays.asList(2, 3, 6));
        renderer.values.clear();
        panel.reset(renderer, 144);
        for (int i = 0; i < 12; i++) panel.record(0);
        panel.badges(canvas, grid, 0, 0, false);
        assert renderer.values.isEmpty();
        System.out.println("Large folder geometry, paging and badges OK");
    }
}
