package app.lawnchair.personal;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import com.android.launcher3.CellLayout;
import com.android.launcher3.MultipageCellLayout;
import com.android.launcher3.celllayout.CellLayoutLayoutParams;
import java.lang.ref.WeakReference;

/** Layout of the synthetic, first-page At a Glance view. All view access is on the UI thread. */
public final class GlanceLayout {
    private static final String HALF = "glance_half";
    static final String TRANSPARENT = "glance_transparent";
    private static WeakReference<CellLayout> firstPage = new WeakReference<>(null);
    private static WeakReference<View> pinned = new WeakReference<>(null);
    private static WeakReference<View> preview = new WeakReference<>(null);

    private GlanceLayout() {}

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("home_effects_v5", Context.MODE_PRIVATE);
    }

    public static boolean half(Context context) {
        return preferences(context).getBoolean(HALF, false);
    }

    public static boolean transparent(View view) {
        return preferences(view.getContext()).getBoolean(TRANSPARENT, true);
    }

    private static int compact(int columns) {
        return (columns + 1) / 2;
    }

    // A single MultipageCellLayout combines the two logical pages of a foldable.
    private static int columns(CellLayout page) {
        return page instanceof MultipageCellLayout ? page.getCountX() / 2 : page.getCountX();
    }

    public static int span(Context context, int columns) {
        return half(context) ? compact(columns) : columns;
    }

    public static int bind(View view, CellLayout page) {
        firstPage = new WeakReference<>(page);
        pinned = new WeakReference<>(view);
        return span(view.getContext(), columns(page));
    }

    /** The mini desktop binds apps before adding its synthetic widget. */
    public static int previewSpan(View view, CellLayout page) {
        int columns = columns(page);
        int width = span(view.getContext(), columns);
        if (vacant(page, 0, width)) return width;
        int smaller = compact(columns);
        return vacant(page, 0, smaller) ? smaller : 0;
    }

    private static boolean vacant(CellLayout page, int start, int end) {
        // isRegionVacant alone always returns true when widget overlap is enabled.
        for (int x = start; x < end; x++) {
            if (page.getChildAt(x, 0) != null) return false;
        }
        return page.isRegionVacant(start, 0, end - start, 1);
    }

    /** Use real cell occupancy so that shortcuts can be dropped beside the widget. */
    private static boolean resize(CellLayout page, View view, int width) {
        CellLayoutLayoutParams lp = (CellLayoutLayoutParams) view.getLayoutParams();
        int old = lp.cellHSpan;
        if (old == width) return true;
        if (width > old && !vacant(page, old, width)) return false;
        page.markCellsAsUnoccupiedForView(view);
        lp.cellHSpan = width;
        page.markCellsAsOccupiedForView(view);
        view.requestLayout();
        return true;
    }

    public static boolean setHalf(Context context, boolean half) {
        CellLayout page = firstPage.get();
        View view = pinned.get();
        if (page != null && view != null && page.getChildAt(0, 0) == view) {
            int columns = columns(page);
            if (!resize(page, view, half ? compact(columns) : columns)) return false;
        }
        preferences(context).edit().putBoolean(HALF, half).apply();
        View sample = preview.get();
        if (sample != null) fitPreview(sample);
        return true;
    }

    /**
     * Restoring a layout and its preferences can happen in either order. Real
     * items always win. Shrink a stale full-width pin, or omit just the pin for
     * this bind if an item needs the start of the first row.
     */
    public static View beforeBind(View pin, CellLayout page, int x, int y) {
        if (pin == null || y != 0 || x < 0 || page.getChildAt(x, y) != pin) return pin;
        int smaller = compact(columns(page));
        if (x >= smaller) {
            resize(page, pin, smaller);
            preferences(pin.getContext()).edit().putBoolean(HALF, true).apply();
            return pin;
        }
        page.removeView(pin);
        return null;
    }

    public static void preview(View sample) {
        preview = new WeakReference<>(sample);
        sample.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitPreview(v));
        fitPreview(sample);
    }

    private static void fitPreview(View view) {
        int end = half(view.getContext()) ? view.getWidth() / 2 : 0;
        if (view.getPaddingEnd() != end) {
            view.setPaddingRelative(view.getPaddingStart(), view.getPaddingTop(), end,
                    view.getPaddingBottom());
        }
    }
}
