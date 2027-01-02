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
        info.options = kind | 0x10;
        for (int i = 0; i < count; ++i) info.getContents().add(new WorkspaceItemInfo());
        return icon;
    }

    private static void compatibility() {
        assert !FolderLook.large(null);
        assert java.util.Arrays.equals(CHOICES, new int[]{ONE_UI,RADIAL,HONEYCOMB,HEART,ARC,
                DIAMOND,FEATURE,STACK,HERO,CIRCLE,TRIANGLE,CAPSULE,CLASSIC});
        FolderIcon old = folder(HERO,2,2,6);
        old.mInfo.options |= RADIAL;
        assert FolderLook.format(old.mInfo)==HERO;
        old.mInfo.options = RADIAL;
        assert FolderLook.format(old.mInfo)==RADIAL;
        for (int w = 1; w <= 3; ++w) for (int h = 1; h <= 3; ++h) {
            for (int kind : CHOICES) for (int count = 1; count <= 4; ++count) {
                FolderIcon icon = folder(kind, w, h, count);
                boolean expected = kind == ONE_UI ? w == h && (w == 2 || w == 3)
                        : kind == CAPSULE ? count >= 2 && (w == 1 ^ h == 1)
                        : kind == HERO ? count >= 2 && w >= 2 && h >= 2
                        : kind == TRIANGLE || kind == CIRCLE ? count >= 3 && w == h && w > 1
                        : kind != CLASSIC && count>=2 && w>=2 &&
                          (w==h || ((kind==ARC || kind==STACK) && h==1));
                assert FolderLook.large(icon) == expected : kind + " " + w + "x" + h + " " + count;
                assert FolderLook.format(icon.mInfo) == (expected ? kind : CLASSIC);
                icon.mInfo.container = -101;
                assert !FolderLook.large(icon);
                icon.mInfo.container = -100;
                icon.mInfo.getContents().set(0, new FolderInfo());
                assert FolderLook.large(icon) == expected;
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
        if (trio(kind) || kind == RADIAL) {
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
            if (kind == STACK || kind == RADIAL) close(x,grid.centerX(i,!rtl));
            else close(x + grid.centerX(i, !rtl), 1);
            boolean layered = kind==STACK || kind==FEATURE;
            assert grid.drawSlot(i)==(layered?n-i-1:i);
            assert r > 0 && r <= Math.min(x, 1 - x) * w && r <= Math.min(y, 1 - y) * h;
            float f = layered ? .12f : .85f;
            float dx = kind == ONE_UI ? .16f : f * r / w;
            float dy = kind == ONE_UI ? .16f : f * r / h;
            assert grid.indexAt(x - dx, y + dy, rtl) == expected : kind+" "+i+" "+grid.start()+" "+w+" "+h;
            assert grid.indexAt(x + dx, y - dy, rtl) == expected : kind+" "+i+" "+grid.start()+" "+w+" "+h;
            for (int j = 0; j < i; ++j) {
                float gapX = Math.abs(x - grid.centerX(j, rtl)) * w;
                float gapY = Math.abs(y - grid.centerY(j)) * h;
                if (!layered) assert Math.hypot(gapX, gapY) >= r + grid.sizeAt(j) * .5f
                        : "Overlap " + kind + " " + i + "/" + j;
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
        for (int order = 0; order < grid.slotCount(); ++order) {
            int i = grid.drawSlot(order);
            int first = grid.start() + i;
            int expected = first + 1;
            if (i == grid.visibleCount()) {
                for (int j = first + 1; j < count; ++j) expected += j + 1;
            }
            assert renderer.values.get(order) == expected;
            assert renderer.rtl.get(order) == rtl;
            int side = Math.round(grid.sizeAt(i));
            // Keep badges on the inside of custom outlines.
            int inset = kind == CAPSULE || kind == RADIAL || FolderSilhouette.custom(kind) ? Math.round(side * .16f) : 0;
            assert renderer.sides.get(order) == side - 2 * inset;
            float x = cells.left + shift + grid.centerX(i, rtl) * cells.width();
            float y = cells.top + grid.centerY(i) * cells.height();
            assert Math.abs(renderer.x.get(order) - x) <= 1 && Math.abs(renderer.y.get(order) - y) <= 1;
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
        close(radius, Math.min(w, h) * (kind == CAPSULE || kind == CIRCLE || kind == RADIAL ? .5f : .215f));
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
        } else if (FolderSilhouette.custom(kind)) {
            assert clip.closed && !clip.geometry.getBounds2D().isEmpty() && canvas.outline == clip;
            assert canvas.paths == 2 && canvas.rects == 0;
        } else {
            assert clip.rects == 1 && canvas.rects == 2 && canvas.paths == 0;
            close(clip.radius, canvas.radius);
        }
        if (trio(kind) || kind==RADIAL) {
            assert canvas.circles == (kind==RADIAL?6:3);
            close(canvas.x, cells.centerX());
            close(canvas.y, cells.top + cells.height() * LargeFolderGrid.hubY(kind));
        } else assert canvas.circles == 0;
        return cells;
    }

    private static void pages(int kind, int w, int h, int count) {
        LargeFolderPanel panel = new LargeFolderPanel(count, 3, true);
        panel.configure(folder(kind, w, h, count));
        int capacity = FolderPattern.capacity(kind,w,h);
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
        assert next == (kind==RADIAL?Math.min(7,count):count);
    }

    private static void radial() {
        for (int count=2; count<=14; ++count) {
            LargeFolderGrid grid = new LargeFolderGrid(RADIAL,2,2,count,3);
            int n = Math.min(count,7);
            assert grid.pageCount()==1 && grid.start()==0 && grid.visibleCount()==n;
            grid.iconSize(256,256);
            for (int tick=-360; tick<=360; tick+=3) {
                float rotation = (float) Math.toRadians(tick);
                grid.setRotation(rotation);
                for (int i=0; i<n; ++i) {
                    double a=rotation+2*Math.PI*i/n;
                    float x=(float)Math.sin(a), y=-(float)Math.cos(a);
                    close(grid.centerX(i,false),.5f+OrbitLayout.ORBIT*x);
                    close(grid.centerY(i),.5f+OrbitLayout.ORBIT*y);
                    for (boolean rtl : new boolean[]{false,true}) {
                        assert grid.indexAt(grid.centerX(i,rtl),grid.centerY(i),rtl)==i;
                        assert grid.indexAt(.5f+x*.179f,.5f+y*.179f,rtl)==-1;
                    }
                }
            }
        }
    }

    private static void silhouette(int kind,int w,int h,boolean dots) {
        int count=FolderPattern.capacity(kind,w,h)+(dots?1:0);
        LargeFolderPanel panel=new LargeFolderPanel(count,3,true);
        panel.configure(folder(kind,w,h,count));
        RectF plate=new RectF(w*180,h*212-30);
        RectF cells=new RectF(plate.width(),plate.height()-(dots?24:0));
        float radius=panel.layout(plate,cells);
        Path clip=new Path();
        panel.clip(clip,plate,radius);
        LargeFolderGrid grid=panel.page(0);
        grid.iconSize(cells.width(),cells.height());
        for (int i=0;i<grid.visibleCount();++i) {
            float size=grid.sizeAt(i);
            double x=cells.left+grid.centerX(i,false)*cells.width();
            double y=cells.top+grid.centerY(i)*cells.height();
            // Sample the rounded launcher icon, including the side nearest each cutout.
            for (int tick=0;tick<64;tick++) {
                double a=tick*Math.PI/32, u=Math.cos(a), v=Math.sin(a);
                double px=x+size*(Math.copySign(.25,u)+u*.25);
                double py=y+size*(Math.copySign(.25,v)+v*.25);
                assert clip.geometry.contains(px,py) : kind+" "+w+"x"+h+" "+i+" "+tick+" "+px+","+py;
            }
        }
        if (kind==FEATURE || kind==STACK) {
            // Shared pixels belong to the topmost layer, a visible edge to the card beneath.
            float x=kind==FEATURE?.5f:grid.centerX(0,false)-.38f*grid.sizeAt(0)/cells.width();
            float y=kind==FEATURE?.61f:(w==h?.64f:.60f);
            assert grid.indexAt(x,y,false)==0 : kind+" "+w+"x"+h;
            assert grid.indexAt(.13f,kind==FEATURE?.59f:.26f,false)==(kind==FEATURE?1:2);
        }
        float[] point=new float[2];
        if (dots) {
            plate.bottom -= 24;
            if (w==h) plate.inset(12,0);
        }
        RectF actual=panel.visualBounds(plate);
        assert actual.width()==plate.width() && actual.height()==plate.height();
        for (int i=-32;i<=512;i++) {
            FolderSilhouette.at(kind,i/512f,plate.width()/2,plate.height()/2,point);
            double px=plate.centerX()+point[0], py=plate.centerY()+point[1];
            assert clip.geometry.intersects(px-1,py-1,2,2) : kind+" "+w+"x"+h+" "+i;
            assert !clip.geometry.contains(px-1,py-1,2,2);
        }
    }

    private static void arch() {
        Path clip = new Path();
        float[] point = new float[2];
        for (int count = 1; count <= 5; count++) {
            // Reuse a page across changes of aspect, including popup and editor previews.
            LargeFolderGrid grid = new LargeFolderGrid(ARC, 3, 1, count, 0);
            for (float aspect : new float[]{1, 1.2f, 1.45f, 1.5f, 1.6f, 2, 2.5f, 3, 3.6f, 4, 1}) {
                float h = 200, w = aspect * h;
                RectF plate = new RectF();
                plate.set(17, 29, 17 + w, 29 + h);
                FolderSilhouette.path(clip, plate, ARC);
                float radius = archRadius(w, h), feet = plate.centerY() + archRise(w, h) / 2;
                // The caps are semicircles in pixels, even on a landscape plate.
                for (int i = 1; i < 32; i++) {
                    double a = i * Math.PI / 32;
                    double x = plate.left + radius + radius * Math.cos(a);
                    double y = feet + radius * Math.sin(a);
                    assert clip.geometry.intersects(x - .2, y - .2, .4, .4);
                    assert !clip.geometry.contains(x - .2, y - .2, .4, .4);
                }
                assert !clip.geometry.contains(plate.centerX(), feet);
                for (int i = 0; i < 256; i++) {
                    FolderSilhouette.at(ARC, i / 256f, w / 2, h / 2, point);
                    double x = plate.centerX() + point[0], y = plate.centerY() + point[1];
                    assert clip.geometry.intersects(x - 1, y - 1, 2, 2);
                    assert !clip.geometry.contains(x - 1, y - 1, 2, 2);
                }
                for (float padding : new float[]{.052f, .06f}) {
                    RectF cells = new RectF();
                    cells.set(plate);
                    cells.inset(h * padding, h * padding);
                    slots(ARC, grid, cells, false);
                    slots(ARC, grid, cells, true);
                    float center = 0;
                    for (int i = 0; i < count; i++) {
                        float size = grid.sizeAt(i);
                        float x = cells.left + cells.width() * grid.centerX(i, false);
                        float y = cells.top + cells.height() * grid.centerY(i);
                        center += x;
                        // Even an unmasked square icon must clear the inner cutout and outer rim.
                        assert clip.geometry.contains(x - size/2 - 1, y - size/2 - 1, size + 2, size + 2)
                                : aspect + " slot " + i + "/" + count + " inset " + padding;
                        for (int j = 0; j < i; j++) {
                            float dx = Math.abs(grid.centerX(i, false) - grid.centerX(j, false)) * cells.width();
                            float dy = Math.abs(grid.centerY(i) - grid.centerY(j)) * cells.height();
                            assert Math.max(dx, dy) >= size + 1 : "Arch icons overlap " + aspect + " " + count;
                        }
                    }
                    close(center / count, plate.centerX());
                }
            }
        }
    }

    public static void main(String[] args) {
        arch();
        compatibility();
        radial();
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
                if (FolderSilhouette.custom(kind) && compatible(kind,w,h,6)) {
                    silhouette(kind,w,h,false);
                    silhouette(kind,w,h,true);
                }
                for (int count = 0; count <= 250; ++count) {
                    if (compatible(kind, w, h, count)) pages(kind, w, h, count);
                }
            }
        }
        System.out.println("Large folder layouts, clipping, paging, RTL, direct taps, overflow and badges OK");
    }
}
