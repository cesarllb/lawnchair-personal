package app.lawnchair.personal;

import java.util.function.Function;

/**
 * Only the display order moves. Widget host ids, sizes and group membership
 * stay associated with the same logical slot through any number of swaps.
 */
final class QuickDraft {
    static final String ORDER = "slot_order";
    private static final int COUNT = QuickAction.SLOTS;
    private final int[] order = new int[COUNT];
    private final QuickAction[] values = new QuickAction[COUNT];
    private final String[] initial = new String[COUNT];
    private final String initialOrder;
    private int selected;

    QuickDraft(Function<String, String> read, int position) {
        initialOrder = read.apply(ORDER);
        for (int i = 0; i < COUNT; i++) {
            order[i] = logical(initialOrder, i);
            initial[i] = read.apply(key(i));
            values[i] = QuickAction.decode(i, initial[i]);
        }
        select(position);
    }

    static String key(int id) { return "slot_" + id; }

    /** Missing, partial, duplicated and out of range orders all use the original order. */
    static int logical(String order, int position) {
        if (position < 0 || position >= COUNT) throw new IndexOutOfBoundsException();
        if (order == null || order.length() != COUNT) return position;
        int seen = 0;
        for (int i = 0; i < COUNT; i++) {
            int n = order.charAt(i) - '0';
            if (n < 0 || n >= COUNT || (seen & (1 << n)) != 0) return position;
            seen |= 1 << n;
        }
        return order.charAt(position) - '0';
    }

    int selected() { return selected; }
    int group(int position) { return order[position]; }
    QuickAction at(int position) { return values[group(position)]; }
    void select(int position) {
        if (position >= 0 && position < COUNT) selected = position;
    }
    void assign(QuickAction value) {
        if (value != null) values[group(selected)] = value;
    }
    boolean canMove(int direction) {
        return (direction == -1 && selected > 0) || (direction == 1 && selected < COUNT - 1);
    }
    void move(int direction) {
        if (!canMove(direction)) return;
        int to = selected + direction, current = order[selected];
        order[selected] = order[to];
        order[to] = current;
        selected = to;
    }

    String order() {
        StringBuilder result = new StringBuilder(COUNT);
        for (int index : order) result.append(index);
        return result.toString();
    }

    // Do not overwrite a concurrent editor in a second window.
    boolean unchangedSinceOpen(Function<String, String> read) {
        if (!java.util.Objects.equals(initialOrder, read.apply(ORDER))) return false;
        for (int i = 0; i < COUNT; i++) {
            if (!java.util.Objects.equals(initial[i], read.apply(key(i)))) return false;
        }
        return true;
    }
}
