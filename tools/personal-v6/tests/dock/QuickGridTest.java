package app.lawnchair.personal;

/** Validate the same geometry used during hit testing and neighbour animations. */
public final class QuickGridTest {
    public static void main(String[] args) {
        int layouts = 0, moves = 0;
        for (int n = 1; n <= 8; n++) {
            for (float density : new float[]{1f, 1.375f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f}) {
                int cell = Math.round(48 * density), pad = Math.round(4 * density);
                for (int dp = 228; dp <= 480; dp++) {
                    int width = Math.round(dp * density);
                    for (boolean rtl : new boolean[]{true, false}) {
                        QuickGrid grid = new QuickGrid(n, width, cell, pad, rtl);
                        assert grid.rows == (width >= n * cell + 2 * pad ? 1 : 2);
                        assert grid.height == 2 * pad + grid.rows * cell;
                        assert grid.hit(0, -1) == -1 && grid.hit(width, 0) == -1;
                        assert grid.hit(-1, 0) == -1 && grid.hit(0, grid.height) == -1;
                        for (int i = 0; i < n; i++) {
                            int start = grid.left(i), end = grid.right(i), top = grid.top(i);
                            assert end - start >= cell && start >= pad && end <= width - pad;
                            assert top >= pad && top + cell <= grid.height - pad;
                            assert grid.hit((start + end) / 2f, top + cell / 2f) == i;
                            assert grid.hit(start + 1, top + 1) == i;
                            assert grid.hit(end - 1, top + cell - 1) == i;
                            if (i > 0 && grid.top(i - 1) == top)
                                assert rtl ? end == grid.left(i - 1) : start == grid.right(i - 1);
                        }
                        layouts++;
                    }
                }
            }
            for (int source = 0; source < n; source++) {
                for (int dest = 0; dest < n; dest++) {
                    QuickDraft draft = new QuickDraft(key -> null, 0);
                    draft.resize(n);
                    String before = draft.order();
                    draft.select(source);
                    draft.moveTo(dest);
                    for (int i = 0; i < n; i++)
                        assert draft.order().charAt(QuickGrid.shifted(i, source, dest)) == before.charAt(i);
                    moves++;
                }
            }
        }
        System.out.println("QuickGrid: " + layouts + " LTR/RTL layouts, " + moves + " insertion previews OK");
    }
}
