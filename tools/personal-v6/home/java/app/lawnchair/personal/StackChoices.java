package app.lawnchair.personal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** A package, not its localized display name, identifies a widget group. */
final class StackChoices<T> {
    static final class Row<T> {
        final String pkg, app, label;
        final T widget;

        Row(String pkg, String app, String label, T widget) {
            this.pkg = pkg;
            this.app = app;
            this.label = label;
            this.widget = widget;
        }
    }

    private final List<Row<T>> all;
    private final Set<String> expanded = new HashSet<>();

    StackChoices(List<Row<T>> entries) {
        all = new ArrayList<>(entries);
        all.sort((a, b) -> {
            int order = a.app.compareToIgnoreCase(b.app);
            if (order == 0) order = a.pkg.compareTo(b.pkg);
            if (order == 0) order = a.label.compareToIgnoreCase(b.label);
            return order;
        });
    }

    void toggle(String pkg) {
        if (!expanded.add(pkg)) expanded.remove(pkg);
    }

    List<Row<T>> rows(String search) {
        String term = search.trim().toLowerCase(Locale.ROOT);
        List<Row<T>> rows = new ArrayList<>();
        int first = 0;
        while (first < all.size()) {
            Row<T> group = all.get(first);
            boolean match = term.isEmpty() || group.app.toLowerCase(Locale.ROOT).contains(term)
                    || group.pkg.toLowerCase(Locale.ROOT).contains(term);
            boolean open = !term.isEmpty() || expanded.contains(group.pkg);
            int header = rows.size(), count = 0;
            do {
                Row<T> row = all.get(first++);
                if (match || row.label.toLowerCase(Locale.ROOT).contains(term)) {
                    count++;
                    if (open) rows.add(row);
                }
            } while (first < all.size() && all.get(first).pkg.equals(group.pkg));
            if (count > 0) {
                String mark = !term.isEmpty() ? "" : open ? "−  " : "+  ";
                rows.add(header, new Row<>(group.pkg, group.app, mark + group.app + "  ·  " + count, null));
            }
        }
        return rows;
    }
}
