package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.View;
import com.android.launcher3.CellLayout;
import com.android.launcher3.folder.FolderIcon;

/** Geometry shared by the workspace's hover, drop validation and final delivery. */
public final class LargeFolderDrop {
    // These callbacks run on the launcher UI thread, including pointer moves.
    private static final Rect bounds = new Rect();
    private static final Matrix inverse = new Matrix();
    private static final float[] point = new float[2];
    private static final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    private LargeFolderDrop() {}

    public static boolean outside(CellLayout layout, int[] cell, float[] center, float distance) {
        View child = layout.getChildAt(cell[0], cell[1]);
        if (!(child instanceof FolderIcon) || !((FolderIcon) child).isExpandedFolder()) {
            return distance > layout.getFolderCreationRadius(cell);
        }

        // All occupied cells point to the same FolderIcon. The drag center is
        // already in CellLayout coordinates, including in spring-loaded mode.
        FolderIcon icon = (FolderIcon) child;
        if (icon.getVisibility() != View.VISIBLE || !(icon.getParent() instanceof View)) return true;
        View container = (View) icon.getParent();
        if (container.getParent() != (Object) layout) return true;
        point[0] = center[0];
        point[1] = center[1];
        if (!local(container) || !local(icon)) return true;
        plate(icon);
        return !(point[0] >= bounds.left && point[0] < bounds.right
                && point[1] >= bounds.top && point[1] < bounds.bottom);
    }

    private static boolean local(View child) {
        point[0] -= child.getLeft();
        point[1] -= child.getTop();
        Matrix transform = child.getMatrix();
        if (!transform.isIdentity()) {
            if (!transform.invert(inverse)) return false;
            inverse.mapPoints(point);
        }
        point[0] += child.getScrollX();
        point[1] += child.getScrollY();
        return true;
    }

    private static void plate(FolderIcon icon) {
        icon.getStudioBounds(bounds);
        if (!bounds.isEmpty()) return;
        // Adding an item can replace the preview before its first measurement.
        View label = icon.getFolderName();
        int caption = label != null && label.getVisibility() == View.VISIBLE ? label.getHeight() : 0;
        bounds.set(0, 0, icon.getWidth(), Math.max(0, icon.getHeight() - caption));
    }

    public static void center(FolderIcon icon, int[] out) {
        plate(icon);
        out[0] = bounds.centerX();
        out[1] = bounds.centerY();
    }

    /** Trace the very path used by the preview, including capsules and custom shapes. */
    public static void highlight(Canvas canvas, Path outline, float density) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(4 * density);
        stroke.setColor(0x70241c35);
        canvas.drawPath(outline, stroke);
        stroke.setStrokeWidth(2 * density);
        stroke.setColor(0xffede2ff);
        canvas.drawPath(outline, stroke);
    }
}
