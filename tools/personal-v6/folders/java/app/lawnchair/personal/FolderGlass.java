package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import app.lawnchair.ui.preferences.visual.Finish;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import app.lawnchair.util.LawnchairUtilsKt;

/** Draw the wheel in its popup window using the folder's saved surface. */
final class FolderGlass {
    private final boolean blur;
    private final GradientDrawable fill;
    private final Path clip = new Path();
    private int width, height;

    FolderGlass(Context context) {
        Finish style = SurfaceEffects.style(context, "folders");
        blur = style.getMode() == 2;
        if (style.getMode() == 0) {
            fill = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xa34a3d59, 0xc5201c33});
        } else {
            fill = new GradientDrawable();
            fill.setColor(tint(LawnchairUtilsKt.resolveFolderPreviewColor(context), style.getOpacity()));
        }
        fill.setShape(GradientDrawable.OVAL);
        fill.setStroke(Math.max(1, Math.round(context.getResources().getDisplayMetrics().density * .6f)),
                0x36ffffff);
    }

    static int tint(int base, int opacity) {
        return (base & 0xffffff) | ((Math.max(0, Math.min(100, opacity)) * 255 / 100) << 24);
    }

    void draw(View source, View target, Canvas canvas) {
        if (width != target.getWidth() || height != target.getHeight()) {
            width = target.getWidth();
            height = target.getHeight();
            fill.setBounds(0, 0, width, height);
            clip.rewind();
            clip.addOval(0, 0, width, height, Path.Direction.CW);
        }
        if (blur) {
            SurfaceEffects.backdrop(target, canvas, "folders", clip);
            LiveBackdrop.popup(source, target, canvas, "folders", clip);
        }
        fill.draw(canvas);
    }
}
