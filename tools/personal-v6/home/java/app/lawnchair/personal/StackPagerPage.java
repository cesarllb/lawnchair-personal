package app.lawnchair.personal;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Page-local state for the existing workspace widget host. */
public final class StackPagerPage {
    private StackPagerPage() {}

    // Widgets that use android.R.id.background must not clip another provider.
    // Pager pages are direct siblings of the base widget's RemoteViews root.
    public static View visibleRoot(ViewGroup anchor) {
        for (int i = 0; i < anchor.getChildCount(); i++) {
            View child = anchor.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE) return child;
        }
        return null;
    }

    public static List<Integer> missing(List<Integer> ids, Map<Integer, ?> pages) {
        if (pages.size() == ids.size()) return null; // Fresh pages built from these unique IDs.
        List<Integer> result = new ArrayList<>(ids);
        result.removeAll(pages.keySet());
        return result;
    }

    /** Only retry incomplete stacks, after the editor or provider has yielded to Home. */
    public static boolean ready(AppWidgetHostView anchor, int base, List<Integer> missing) {
        if (missing == null || !anchor.isAttachedToWindow() || anchor.getAppWidgetId() != base
                || anchor.getWindowVisibility() != View.VISIBLE) return false;
        AppWidgetManager manager = AppWidgetManager.getInstance(anchor.getContext());
        for (int id : missing) {
            try {
                if (manager.getAppWidgetInfo(id) != null) return true;
            } catch (RuntimeException ignored) {
                // A provider can still be unavailable. Do not remove its binding or switch pages.
            }
        }
        return false;
    }
}
