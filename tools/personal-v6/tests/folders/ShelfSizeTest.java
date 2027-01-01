package app.lawnchair.personal;

/** Run with -ea and the shelf sizing helper on the classpath. */
public final class ShelfSizeTest {
    public static void main(String[] args) {
        int count = 0;
        for (float density : new float[]{1f, 1.5f, 2f, 2.625f, 3f, 4f}) {
            int header = Math.round(48 * density);
            for (int screen : new int[]{320, 360, 480, 640, 720, 820, 1024}) {
                for (int rows = 1; rows <= 8; ++rows) {
                    int free = Math.round((screen - rows * 88 - 64 - 80) * density);
                    for (boolean collapsed : new boolean[]{false, true}) {
                        int reservation = ShelfSize.reserve(free, Math.round(280*density), header, collapsed);
                        assert reservation >= 0;
                        assert reservation <= Math.max(0, free);
                        assert free >= header || reservation == 0;
                        assert !collapsed || reservation == 0 || reservation == header;
                        count++;
                    }
                }
            }
        }
        assert ShelfSize.minimum(300, 80, true, 12, 1024) == 92;
        assert ShelfSize.minimum(300, 80, false, 12, 1024) == 312;
        assert ShelfSize.minimum(Integer.MAX_VALUE, 0, false, 16, 1024) == 1024;
        for (int w : new int[]{160, 220, 288, 328, 412}) {
            for (int h : new int[]{80, 120, 220, 324}) {
                for (int x : new int[]{0, 96, 300, 480}) {
                    for (int y : new int[]{0, 64, 200, 390}) {
                        float scale = ShelfSize.scale(w, h, x, y);
                        assert scale > 0 && scale <= 1;
                        assert Math.round(w / scale) >= x && Math.round(h / scale) >= y;
                        assert x > w || y > h || scale == 1;
                        count++;
                    }
                }
            }
        }
        System.out.println("Folder geometry OK, " + count + " cases");
    }
}
