package app.lawnchair.personal;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.TextView;

/** Shared colors, typography and touch feedback for the folder sheet. */
final class FolderTheme {
    final int surface, card, segment, ink, quiet, accent, onAccent, selected, line, ripple, muted;
    final Context context;
    final float density;
    final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    FolderTheme(Context c) {
        context = c;
        density = c.getResources().getDisplayMetrics().density;
        boolean dark = isDark(c);
        surface = dark ? 0xff19191f : 0xfffaf8ff;
        card = dark ? 0xff28282f : 0xffefedf5;
        segment = dark ? 0xff303038 : 0xffe8e5f0;
        ink = dark ? 0xfff7f5ff : 0xff201d29;
        quiet = dark ? 0xffc2bfce : 0xff595466;
        accent = dark ? 0xffc6baff : 0xff6343a6;
        onAccent = dark ? 0xff2d2055 : 0xffffffff;
        selected = dark ? 0xff433960 : 0xffe6ddff;
        line = dark ? 0xff393841 : 0xffded9e7;
        muted = dark ? 0xffa7a3b2 : 0xff665f70;
        ripple = dark ? 0x16f2edff : 0x1d47297f;
    }

    static boolean isDark(Context c) {
        TypedValue color = new TypedValue();
        boolean dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (c.getTheme().resolveAttribute(android.R.attr.colorBackground, color, true)
                && color.type >= TypedValue.TYPE_FIRST_COLOR_INT && color.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            dark = android.graphics.Color.luminance(color.data) < .35f;
        }
        return dark;
    }

    int dp(float n) { return Math.round(density * n); }

    GradientDrawable box(int color, int radius) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(dp(radius));
        return fill;
    }

    RippleDrawable touch(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(ripple), box(color, radius),
                box(0xffffffff, radius));
    }

    TextView text(String title, int sp, int color, boolean strong) {
        TextView view = new TextView(context);
        view.setText(title);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(strong ? medium : Typeface.DEFAULT);
        view.setIncludeFontPadding(false);
        return view;
    }

    Button button(String label, Runnable onClick) {
        Button b = new Button(context, null, android.R.attr.borderlessButtonStyle);
        b.setAllCaps(false);
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setTextSize(14);
        b.setLetterSpacing(0);
        b.setIncludeFontPadding(false);
        b.setTypeface(medium);
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    ColorStateList state(int on, int off) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{on, off});
    }

    /** Icons are strokes in a 24-unit square. Keep them independent of OEM resources. */
    static final int CLOSE = 0, EDIT = 1, NEXT = 2, WIDE = 3, TALL = 4, CHECK = 5, SPIN = 6;
    Drawable symbol(int kind, int color, int size) {
        return new Symbol(kind, color, dp(size));
    }

    private static final class Symbol extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int size;

        Symbol(int kind, int color, int px) {
            size = px;
            setBounds(0,0,px,px);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(1.9f);
            if (kind == CLOSE) {
                path.moveTo(6,6); path.lineTo(18,18);
                path.moveTo(18,6); path.lineTo(6,18);
            } else if (kind == CHECK) {
                paint.setStrokeWidth(2.7f);
                path.moveTo(5,12); path.lineTo(9.5f,16.5f); path.lineTo(19,7);
            } else if (kind == SPIN) {
                path.arcTo(3, 4, 21, 20, -56, 308, false);
                path.moveTo(7,4); path.lineTo(11,4); path.lineTo(9,8);
            } else if (kind == EDIT) {
                path.moveTo(4,20); path.lineTo(5,15); path.lineTo(16,4);
                path.lineTo(20,8); path.lineTo(9,19); path.close();
                path.moveTo(13,7); path.lineTo(17,11);
            } else if (kind == NEXT) {
                path.moveTo(9,6); path.lineTo(15,12); path.lineTo(9,18);
                setAutoMirrored(true);
            } else {
                path.moveTo(3,6); path.lineTo(3,18);
                path.moveTo(21,6); path.lineTo(21,18);
                path.moveTo(7,12); path.lineTo(17,12);
                path.moveTo(10,9); path.lineTo(7,12); path.lineTo(10,15);
                path.moveTo(14,9); path.lineTo(17,12); path.lineTo(14,15);
                if (kind == TALL) {
                    android.graphics.Matrix rotation = new android.graphics.Matrix();
                    rotation.setRotate(90, 12, 12);
                    path.transform(rotation);
                }
            }
        }

        @Override public void draw(Canvas canvas) {
            Rect r = getBounds();
            int save = canvas.save();
            canvas.translate(r.left, r.top);
            canvas.scale(r.width()/24f, r.height()/24f);
            canvas.drawPath(path, paint);
            canvas.restoreToCount(save);
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
