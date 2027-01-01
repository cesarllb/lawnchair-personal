package app.lawnchair.personal;

import static android.view.View.MeasureSpec.AT_MOST;
import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.getSize;
import static android.view.View.MeasureSpec.makeMeasureSpec;

import android.graphics.Rect;
import android.view.View;

/** Centers the search pill without changing the size of the hotseat or any icon row. */
public final class PillSlot {
    private static final int TOUCH_HEIGHT_DP = 48;
    private static final int MIN_GAP_DP = 4;

    private int slotWidth;
    private boolean inline;
    private int insetLeft, insetRight, insetBottom;
    private int upperTop, upperHeight;

    public static void insets(SearchPill pill, Rect insets, Rect padding, int offset, int qsbHeight) {
        PillSlot slot = pill.slot;
        slot.insetLeft = insets.left;
        slot.insetRight = insets.right;
        slot.insetBottom = insets.bottom;
        slot.upperHeight = 0;
        if (offset < 0) return;

        // Swap the two slots on portrait phones. Moving the host padding as a
        // unit also moves labels, extra rows, paging dots and gesture bounds.
        int bottom = Math.max(offset, insets.bottom);
        int available = padding.bottom - bottom;
        float density = pill.getResources().getDisplayMetrics().density;
        int height = Math.min(qsbHeight, available - Math.round(MIN_GAP_DP * density));
        if (height < Math.round(TOUCH_HEIGHT_DP * density)) return;
        slot.upperTop = padding.top;
        slot.upperHeight = height;
        padding.top += available;
        padding.bottom = bottom;
    }

    /** True only when we swapped the original bottom search slot with the icons. */
    public static boolean above(View search) {
        return search instanceof SearchPill && ((SearchPill) search).slot.upperHeight > 0;
    }

    public static void measure(View qsb, int widthSpec, int heightSpec, boolean inline) {
        if (!(qsb instanceof SearchPill)) {
            qsb.measure(widthSpec, heightSpec);
            return;
        }
        PillSlot slot = ((SearchPill) qsb).slot;
        slot.inline = inline;
        slot.slotWidth = getSize(widthSpec);
        float density = qsb.getResources().getDisplayMetrics().density;
        int height = Math.min(getSize(heightSpec), Math.round(TOUCH_HEIGHT_DP * density));
        qsb.measure(makeMeasureSpec(slot.slotWidth, AT_MOST), makeMeasureSpec(height, EXACTLY));
    }

    public static int width(View qsb) {
        return qsb instanceof SearchPill
                ? ((SearchPill) qsb).slot.slotWidth : qsb.getMeasuredWidth();
    }

    public static void layout(View qsb, int left, int top, int right, int bottom) {
        if (!(qsb instanceof SearchPill)) {
            qsb.layout(left, top, right, bottom);
            return;
        }
        PillSlot slot = ((SearchPill) qsb).slot;
        View host = (View) qsb.getParent();
        // The inline formula in Hotseat includes its parent-relative X offset.
        int offset = slot.inline ? host.getLeft() : 0;
        int xMin = Math.max(left - offset, slot.insetLeft);
        int xMax = Math.min(right - offset, host.getWidth() - slot.insetRight);
        int yMin = 0;
        int yMax = host.getHeight() - slot.insetBottom;
        if (!slot.inline) {
            if (slot.upperHeight > 0) {
                top = slot.upperTop;
                bottom = top + slot.upperHeight;
            }
            // Hotseat padding encloses all icon rows and the optional paging dots.
            int iconsTop = host.getPaddingTop();
            int iconsBottom = host.getHeight() - host.getPaddingBottom();
            if (top + bottom <= iconsTop + iconsBottom) {
                yMax = Math.min(yMax, iconsTop);
            } else {
                yMin = Math.max(yMin, iconsBottom);
            }
        }

        int measuredWidth = qsb.getMeasuredWidth();
        int measuredHeight = qsb.getMeasuredHeight();
        int width = Math.min(measuredWidth, Math.max(0, xMax - xMin));
        int height = Math.min(measuredHeight, Math.max(0, yMax - yMin));
        int x = center(left - offset, right - offset, width, xMin, xMax);
        int y = center(top, bottom, height, yMin, yMax);
        if (width != measuredWidth || height != measuredHeight) {
            qsb.measure(makeMeasureSpec(width, EXACTLY), makeMeasureSpec(height, EXACTLY));
        }
        qsb.layout(x, y, x + width, y + height);
    }

    private static int center(int start, int end, int size, int min, int max) {
        int centered = start + (end - start - size) / 2;
        return Math.max(min, Math.min(centered, max - size));
    }
}
