package app.lawnchair.personal;

import static app.lawnchair.personal.QuickAction.SLOTS;
import app.lawnchair.personal.QuickAction.Icon;

import java.util.Objects;
import java.util.function.Function;

/** Only the visible prefix changes length. Actions, profile IDs and widget
 * groups always belong to the same logical slots, even while hidden. */
final class QuickDraft {
    static final String ORDER = "slot_order", COUNT = "slot_count";
    private static final int LEGACY_SLOTS = 4;
    private static final String DEFAULT_ORDER = "40123567";
    private final int[] order = new int[SLOTS];
    private final QuickAction[] values = new QuickAction[SLOTS];
    private final String[] initial = new String[SLOTS];
    private final Icon[] icons = new Icon[SLOTS];
    private final String[] initialIcons = new String[SLOTS];
    private final String initialOrder, initialCount;
    private int count, selected;

    QuickDraft(Function<String, String> read, int position) {
        initialOrder = read.apply(ORDER);
        initialCount = read.apply(COUNT);
        count = visibleCount(initialCount);
        for (int i = 0; i < SLOTS; i++) {
            order[i] = logical(initialOrder, i);
            initial[i] = read.apply(key(i));
            values[i] = QuickAction.decode(i, initial[i]);
            initialIcons[i] = read.apply(iconKey(i));
            icons[i] = values[i].kind == QuickAction.Kind.ADD ? Icon.AUTO : Icon.decode(initialIcons[i]);
        }
        selected = Math.max(0, Math.min(position, count - 1));
    }

    static String key(int id) { return "slot_" + id; }
    static String iconKey(int id) { return "icon_" + id; }

    static int visibleCount(String value) {
        int n = value != null && value.length() == 1 ? value.charAt(0) - '0' : 0;
        return n >= 1 && n <= SLOTS ? n : LEGACY_SLOTS + 1;
    }

    /** Read v7.7 orders without writing until Save. Splice the four old IDs
     * between Google and the three new slots. Reject any partial permutation. */
    static int logical(String order, int position) {
        if (position < 0 || position >= SLOTS) throw new IndexOutOfBoundsException();
        int fallback = DEFAULT_ORDER.charAt(position) - '0';
        int length = order == null ? 0 : order.length();
        if (length != LEGACY_SLOTS && length != SLOTS) return fallback;
        int seen = 0;
        for (int i = 0; i < length; i++) {
            int n = order.charAt(i) - '0';
            if (n < 0 || n >= length || (seen & (1 << n)) != 0) return fallback;
            seen |= 1 << n;
        }
        if (length == LEGACY_SLOTS) {
            if (position == 0 || position > LEGACY_SLOTS) return fallback;
            position--;
        }
        return order.charAt(position) - '0';
    }

    int count() { return count; }
    int selected() { return selected; }
    int group(int position) { return order[position]; }
    QuickAction at(int position) { return values[group(position)]; }
    Icon icon(int position) { return icons[group(position)]; }
    void icon(Icon next) {
        if (next != null && at(selected).kind != QuickAction.Kind.ADD) icons[group(selected)] = next;
    }

    void resize(int total) {
        count = Math.max(1, Math.min(total, SLOTS));
        selected = Math.min(selected, count - 1);
    }

    void select(int position) {
        if (position >= 0 && position < count) selected = position;
    }

    void assign(QuickAction value) {
        if (value == null) return;
        values[group(selected)] = value;
        if (value.kind == QuickAction.Kind.ADD) icons[group(selected)] = Icon.AUTO;
    }

    boolean canMove(int direction) {
        return (direction == -1 && selected > 0) || (direction == 1 && selected < count - 1);
    }

    void move(int direction) {
        if (canMove(direction)) moveTo(selected + direction);
    }

    void moveTo(int destination) {
        if (destination < 0 || destination >= count || destination == selected) return;
        int id = order[selected];
        if (destination < selected) {
            System.arraycopy(order, destination, order, destination + 1, selected - destination);
        } else {
            System.arraycopy(order, selected + 1, order, selected, destination - selected);
        }
        order[destination] = id;
        selected = destination;
    }

    String order() {
        StringBuilder result = new StringBuilder(SLOTS);
        for (int index : order) result.append(index);
        return result.toString();
    }

    boolean unchangedSinceOpen(Function<String, String> read) {
        if (!Objects.equals(initialOrder, read.apply(ORDER))
                || !Objects.equals(initialCount, read.apply(COUNT))) return false;
        for (int i = 0; i < SLOTS; i++) {
            if (!Objects.equals(initial[i], read.apply(key(i)))
                    || !Objects.equals(initialIcons[i], read.apply(iconKey(i)))) return false;
        }
        return true;
    }
}
