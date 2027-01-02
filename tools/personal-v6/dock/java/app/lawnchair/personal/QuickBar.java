package app.lawnchair.personal;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.lawnchair.personal.QuickAction.Kind;
import app.lawnchair.personal.QuickAction.Icon;
import app.lawnchair.qsb.providers.Google;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import kotlin.jvm.functions.Function1;

/** Every visible position is editable. Narrow taskbars scroll instead of shrinking touch targets. */
public final class QuickBar extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path capsule = new Path();
    private final boolean settings;

    private static int dp(Context c, float value) {
        return Math.round(c.getResources().getDisplayMetrics().density * value);
    }

    public QuickBar(Context c, boolean interactive) {
        this(c, interactive, false);
    }

    private QuickBar(Context c, boolean interactive, boolean settings) {
        super(c);
        this.settings = settings;
        setGravity(Gravity.CENTER_VERTICAL);
        setWillNotDraw(false);
        setPaddingRelative(dp(c, 3), 0, dp(c, 3), 0);
        if (!interactive && !settings) {
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        HorizontalScrollView viewport = new HorizontalScrollView(c);
        viewport.setFillViewport(true);
        viewport.setHorizontalScrollBarEnabled(false);
        viewport.setOverScrollMode(OVER_SCROLL_NEVER);
        viewport.setFocusable(false);
        if (!interactive && !settings) viewport.setEnabled(false);
        LinearLayout strip = new LinearLayout(c);
        for (int slot = 0; slot < QuickAction.SLOTS; slot++) {
            strip.addView(new Shortcut(c, slot, settings, interactive),
                    new LayoutParams(dp(c, 48), LayoutParams.MATCH_PARENT, 1f));
        }
        viewport.addView(strip, LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
        addView(viewport, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float radius = Math.min(h * .5f, dp(getContext(), 24));
        capsule.rewind();
        capsule.addRoundRect(0, h * .5f - radius, w, h * .5f + radius,
                radius, radius, Path.Direction.CW);
    }

    @Override protected void onDraw(Canvas canvas) {
        Context c = getContext();
        // A transparent dock can sit over white settings. Keep the configuration
        // preview legible without requesting a copy of a different window.
        int tint = settings ? 255 : SurfaceEffects.alpha(c, "search", 165);
        if (tint < 255) SurfaceEffects.backdrop(this, canvas, "search", capsule);
        paint.setColor(0xff161824);
        paint.setAlpha(tint);
        canvas.drawPath(capsule, paint);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipPath(capsule);
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }

    private static void touch(View view) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x50ffffff), null, mask));
        view.setFocusable(true);
    }

    /** Compose's AndroidView factory. No second activity or duplicated mode preference. */
    public static Function1<Context, View> settings() {
        return c -> {
            LinearLayout box = new LinearLayout(c);
            box.setOrientation(VERTICAL);
            FolderTheme theme = new FolderTheme(c);
            box.setBackgroundColor(theme.surface);
            int side = dp(c, 16);
            box.setPadding(side, dp(c, 6), side, dp(c, 4));
            boolean spanish = QuickShortcuts.es(c);
            TextView help = theme.text(spanish
                    ? "Toca un icono para editar la barra. También puedes cambiar Google."
                    : "Tap any icon to edit the bar, including Google.", 14, theme.quiet, false);
            help.setPadding(0, dp(c, 6), 0, dp(c, 10));
            box.addView(help);
            box.addView(new QuickBar(c, false, true), LayoutParams.MATCH_PARENT, dp(c, 48));
            TextView edit = theme.button(spanish ? "Editar accesos" : "Edit shortcuts",
                    () -> QuickShortcuts.edit(box, false, 0));
            edit.setTextColor(theme.accent);
            edit.setBackground(theme.touch(theme.selected, 20));
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(c, 10);
            box.addView(edit, lp);
            return box;
        };
    }

    /** Each slot owns its current binding, including work-profile icon and accessibility text. */
    private static final class Shortcut extends LinearLayout
            implements SharedPreferences.OnSharedPreferenceChangeListener {
        final int slot;
        final Glyph glyph;
        final SharedPreferences preferences;
        QuickAction bound;

        Shortcut(Context c, int slot, boolean settings, boolean interactive) {
            super(c);
            this.slot = slot;
            preferences = QuickShortcuts.prefs(c);
            setGravity(Gravity.CENTER);
            glyph = new Glyph(c);
            addView(glyph, dp(c, 32), dp(c, 32));
            if (settings || interactive) {
                touch(this);
                if (settings) {
                    setOnClickListener(v -> QuickShortcuts.edit(v, false, slot));
                } else {
                    setOnClickListener(v -> QuickShortcuts.open(v, slot));
                    setOnLongClickListener(v -> {
                        QuickShortcuts.edit(v, true, slot);
                        return true;
                    });
                }
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            preferences.registerOnSharedPreferenceChangeListener(this);
            bind();
        }

        @Override protected void onDetachedFromWindow() {
            preferences.unregisterOnSharedPreferenceChangeListener(this);
            bound = null;
            super.onDetachedFromWindow();
        }

        @Override public void onWindowFocusChanged(boolean hasFocus) {
            super.onWindowFocusChanged(hasFocus);
            if (hasFocus && bound != null && (bound.kind == Kind.APP || bound.kind == Kind.SHORTCUT
                    || bound.kind == Kind.WIDGETS)) bind();
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
            if (!isAttachedToWindow()) return;
            int id = QuickShortcuts.logical(getContext(), slot);
            if (key == null || QuickDraft.ORDER.equals(key) || QuickDraft.COUNT.equals(key)
                    || key.equals(QuickDraft.key(id)) || key.equals(QuickDraft.iconKey(id))) bind();
        }

        private void describe(CharSequence name) {
            String summary = QuickShortcuts.slotTitle(getContext(), slot) + " · " + name;
            setContentDescription(summary);
        }

        private void bind() {
            Context c = getContext();
            if (slot >= QuickShortcuts.count(c)) {
                setVisibility(GONE);
                bound = null;
                glyph.reset(null);
                setContentDescription(null);
                return;
            }
            setVisibility(VISIBLE);
            boolean spanish = QuickShortcuts.es(c);
            int group = QuickShortcuts.logical(c, slot);
            QuickAction action = QuickShortcuts.read(c, group);
            bound = action;
            glyph.display(action.kind, QuickShortcuts.icon(c, group));
            int count = action.kind == Kind.WIDGETS ? QuickWidgets.count(c, group) : 0;
            glyph.count = count > 0 ? Integer.toString(count) : null;
            String label = action.kind.label(spanish) + (count == 0 ? "" : " (" + count + ")");
            describe(label);
            if (action.kind == Kind.APP || action.kind == Kind.SHORTCUT || count > 0) {
                QuickShortcuts.AppReceiver receiver = (name, icon) -> {
                    if (bound != action || !isAttachedToWindow()) return;
                    describe(count > 0 ? name + " · " + label : name);
                    glyph.resolved(icon);
                };
                if (count > 0) QuickShortcuts.resolveGroup(this, group, receiver);
                else QuickShortcuts.resolve(this, action, receiver);
            }
        }
    }

    /** Stroke coordinates are in a 24-unit icon viewport. App icons retain their native badges. */
    static final class Glyph extends ImageView {
        final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
        String count;
        Kind kind;
        private Path custom;

        Glyph(Context c) {
            super(c);
            setScaleType(ScaleType.FIT_CENTER);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            ink.setColor(Color.WHITE);
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
            ink.setStrokeWidth(1.9f);
            badge.setTextAlign(Paint.Align.CENTER);
            badge.setFakeBoldText(true);
            badge.setTextSize(9f);
        }

        void reset(Kind next) {
            kind = next;
            custom = null;
            count = null;
            setImageDrawable(null);
            if (next == Kind.GOOGLE) {
                GradientDrawable disc = new GradientDrawable();
                disc.setShape(GradientDrawable.OVAL);
                disc.setColor(Color.WHITE);
                setBackground(disc);
                int inset = dp(getContext(), 4);
                setPadding(inset, inset, inset, inset);
                setImageResource(Google.INSTANCE.getIcon());
            } else {
                setBackground(null);
                setPadding(0, 0, 0, 0);
            }
            invalidate();
        }

        void display(Kind next, Icon choice) {
            if (choice == Icon.AUTO || next == Kind.ADD) reset(next);
            else mark(choice.name());
        }

        void mark(String name) {
            reset(null);
            custom = QuickMark.path(name);
            invalidate();
        }

        void resolved(Drawable image) {
            if (custom == null) setImageDrawable(image);
        }

        @Override protected void onDraw(Canvas canvas) {
            Drawable icon = getDrawable();
            if (icon != null || kind == null) super.onDraw(canvas);
            int save = canvas.save();
            float scale = Math.min(getWidth(), getHeight()) / 32f;
            canvas.translate(getWidth() * .5f, getHeight() * .5f);
            canvas.scale(scale, scale);
            canvas.translate(-12, -12);
            if (custom != null) {
                ink.setStyle(Paint.Style.STROKE);
                canvas.drawPath(custom, ink);
            } else if (icon == null && kind != null) drawSymbol(canvas);
            if (count != null) {
                float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 3 : 21;
                badge.setColor(0xff191c2c);
                canvas.drawCircle(x, 21, 7, badge);
                badge.setColor(0xffdedfff);
                canvas.drawCircle(x, 21, 5.8f, badge);
                badge.setColor(0xff191c2c);
                canvas.drawText(count, x, 24.2f, badge);
            }
            canvas.restoreToCount(save);
        }

        private void drawSymbol(Canvas canvas) {
            ink.setStyle(Paint.Style.STROKE);
            switch (kind) {
                case APPS:
                    ink.setStyle(Paint.Style.FILL);
                    for (int x = 5; x <= 19; x += 7) {
                        for (int y = 5; y <= 19; y += 7) canvas.drawCircle(x, y, 1.85f, ink);
                    }
                    break;
                case CAMERA:
                    canvas.drawRoundRect(2, 6, 22, 21, 3, 3, ink);
                    canvas.drawCircle(12, 13.5f, 4, ink);
                    canvas.drawLine(9, 3, 15, 3, ink);
                    break;
                case WIDGETS:
                    canvas.drawRoundRect(2, 3, 10, 10, 2, 2, ink);
                    canvas.drawRoundRect(14, 3, 22, 10, 2, 2, ink);
                    canvas.drawRoundRect(2, 14, 22, 21, 2, 2, ink);
                    break;
                case VOICE:
                    canvas.drawRoundRect(8.5f, 2, 15.5f, 14, 3.5f, 3.5f, ink);
                    canvas.drawArc(5, 4, 19, 18, 0, 180, false, ink);
                    canvas.drawLine(12, 18, 12, 22, ink);
                    break;
                case CLOCK:
                    canvas.drawCircle(12, 13, 8, ink);
                    canvas.drawLine(2, 6, 6, 2, ink);
                    canvas.drawLine(18, 2, 22, 6, ink);
                    canvas.drawLine(6, 19, 4, 22, ink);
                    canvas.drawLine(18, 19, 20, 22, ink);
                    canvas.drawLine(12, 9, 12, 13, ink);
                    canvas.drawLine(12, 13, 15, 15, ink);
                    break;
                case CALENDAR:
                    canvas.drawRoundRect(2.5f, 4, 21.5f, 21, 3, 3, ink);
                    canvas.drawLine(3, 10, 21, 10, ink);
                    canvas.drawLine(8, 2, 8, 6, ink);
                    canvas.drawLine(16, 2, 16, 6, ink);
                    break;
                case SETTINGS:
                    canvas.drawCircle(12, 12, 7.4f, ink);
                    canvas.drawCircle(12, 12, 3f, ink);
                    for (int n = 0; n < 8; n++) {
                        canvas.drawLine(12, 2, 12, 4, ink);
                        canvas.rotate(45, 12, 12);
                    }
                    break;
                case CONTROLS:
                    for (int i = 0; i < 3; i++) {
                        int x = i == 1 ? 15 : 9, y = 5 + i * 7;
                        canvas.drawLine(2, y, x - 3, y, ink);
                        canvas.drawCircle(x, y, 2.5f, ink);
                        canvas.drawLine(x + 3, y, 22, y, ink);
                    }
                    break;
                case SHORTCUT:
                    canvas.drawRoundRect(2, 7, 17, 22, 4, 4, ink);
                    canvas.drawLine(10, 14, 22, 2, ink);
                    canvas.drawLine(14, 2, 22, 2, ink);
                    canvas.drawLine(22, 2, 22, 10, ink);
                    break;
                case APP: canvas.drawRoundRect(2, 2, 22, 22, 6, 6, ink); break;
                case ADD:
                    canvas.drawLine(4, 12, 20, 12, ink);
                    canvas.drawLine(12, 4, 12, 20, ink);
                    break;
            }
        }
    }
}
