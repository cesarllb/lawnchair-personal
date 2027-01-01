package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

/** Compact search button with a larger touch target than the painted capsule. */
public class SearchPill extends View {
    final PillSlot slot = new PillSlot();
    private final float density;
    private final String label;
    private final String editLabel;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF capsule = new RectF();
    private final Path outline = new Path();
    private final float labelWidth;
    private final float baseline;
    private final float iconSize;
    private final float gap;
    private boolean showText;

    public SearchPill(Context context, String label, String editLabel) {
        super(context);
        this.label = label;
        this.editLabel = editLabel;
        density = getResources().getDisplayMetrics().density;
        float scaled = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14,
                getResources().getDisplayMetrics());
        float size = Math.min(scaled, 22 * density);
        text.setTextSize(size);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setColor(Color.WHITE);
        text.setShadowLayer(2 * density, 0, density * .5f, 0x70000000);
        labelWidth = text.measureText(label);
        baseline = -(text.ascent() + text.descent()) * .5f;
        iconSize = Math.max(14 * density, size);
        gap = 5 * density;
        glyph.setStyle(Paint.Style.STROKE);
        glyph.setStrokeCap(Paint.Cap.ROUND);
        glyph.setStrokeWidth(iconSize * .118f);
        glyph.setColor(Color.WHITE);
        edge.setStyle(Paint.Style.STROKE);
        surface.setColor(0xff161824);
        setContentDescription(label);
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setDefaultFocusHighlightEnabled(false);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int desired = (int) Math.ceil(Math.max(94 * density, iconSize + gap + labelWidth + 30 * density));
        setMeasuredDimension(resolveSize(desired, widthSpec),
                resolveSize(Math.round(48 * density), heightSpec));
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float h = Math.min(height, Math.max(30 * density, text.getTextSize() + 14 * density));
        showText = width >= iconSize + gap + labelWidth + 16 * density
                && h >= text.getTextSize() + 4 * density;
        float w = showText ? width : Math.min(width, h);
        capsule.set((width - w) * .5f, (height - h) * .5f, (width + w) * .5f, (height + h) * .5f);
        outline.rewind();
        outline.addRoundRect(capsule, h * .5f, h * .5f, Path.Direction.CW);
    }

    /** Allow Personal's search-area wallpaper effect to use this exact outline. */
    protected int drawBackdrop(Canvas canvas, Path path) {
        return 134;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (capsule.isEmpty()) return;
        int alpha = drawBackdrop(canvas, outline);
        surface.setAlpha(alpha);
        canvas.drawPath(outline, surface);
        if (isPressed()) {
            surface.setColor(0x38ffffff);
            canvas.drawPath(outline, surface);
            surface.setColor(0xff161824);
        }
        edge.setStrokeWidth((isFocused() ? 2 : .65f) * density);
        edge.setColor(isFocused() ? Color.WHITE : 0x42ffffff);
        canvas.drawPath(outline, edge);

        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float size = Math.min(iconSize, .75f * Math.min(capsule.width(), capsule.height()));
        float extra = showText ? labelWidth + gap : 0;
        float start = capsule.centerX() - (size + extra) * .5f;
        float x = start + (rtl ? extra : 0);
        float y = capsule.centerY() - size * .5f;
        canvas.drawCircle(x + size * .426f, y + size * .426f, size * .343f, glyph);
        canvas.drawLine(x + size * .67f, y + size * .67f,
                x + size * .914f, y + size * .914f, glyph);
        if (showText) {
            float tx = rtl ? start : start + size + gap;
            canvas.drawText(label, tx, capsule.centerY() + baseline, text);
        }
    }

    @Override public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (isLongClickable()) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    AccessibilityNodeInfo.ACTION_LONG_CLICK, editLabel));
        }
    }
}
