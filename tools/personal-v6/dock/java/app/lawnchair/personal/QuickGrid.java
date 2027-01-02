package app.lawnchair.personal;

/** Immutable geometry shared by layout, hit testing and the insertion animation. */
final class QuickGrid {
    final int count, columns, rows, width, height;
    private final int cell, gap;
    private final boolean rtl;

    QuickGrid(int count, int width, int cell, int gap, boolean rtl) {
        if (count <= 0 || cell <= 0 || gap < 0) throw new IllegalArgumentException();
        this.count = count;
        this.width = width;
        this.cell = cell;
        this.gap = gap;
        this.rtl = rtl;
        int perRow = Math.max(1, (width - 2 * gap) / cell);
        rows = (count + perRow - 1) / perRow;
        columns = (count + rows - 1) / rows;
        height = 2 * gap + rows * cell;
    }

    private int rowCount(int row) { return Math.min(columns, count - row * columns); }
    private float step() { return Math.max(1, width - 2 * gap) / (float) columns; }
    private float start(int row) { return (width - rowCount(row) * step()) / 2; }

    int left(int i) {
        int row = i / columns, col = i % columns;
        return Math.round(start(row) + (rtl ? rowCount(row) - 1 - col : col) * step());
    }
    int top(int i) { return gap + (i / columns) * cell; }
    int right(int i) {
        int row = i / columns, col = i % columns;
        return Math.round(start(row) + (rtl ? rowCount(row) - col : col + 1) * step());
    }

    int hit(float x, float y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return -1;
        int row = Math.min(rows - 1, Math.max(0, ((int)y - gap) / cell));
        int items = rowCount(row);
        int col = Math.max(0, Math.min(items - 1, (int)((x - start(row)) / step())));
        return row * columns + (rtl ? items - 1 - col : col);
    }

    /** Destination of each item if from is removed and inserted at to. */
    static int shifted(int item, int from, int to) {
        if (item == from) return to;
        if (from < item && item <= to) return item - 1;
        if (to <= item && item < from) return item + 1;
        return item;
    }
}
