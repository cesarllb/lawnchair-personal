package app.lawnchair.personal;

import static app.lawnchair.personal.StudioTuning.*;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;
import java.util.Locale;
import java.util.function.IntConsumer;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

/** Studio owns the preview, scrolling and history. Update controls in place so
 * recomposition during a drag never replaces the thumb or the focused field. */
public final class StudioAdjust extends LinearLayout {
    private static final int MATCH = LayoutParams.MATCH_PARENT, WRAP = LayoutParams.WRAP_CONTENT;
    private static final int PALETTE = 0, SLIDERS = 1, WAVE = 2, SPARK = 3;
    private final FolderTheme theme;
    private final boolean es, narrow;
    private final Button[] base = new Button[2], motion = new Button[3];
    private final Swatch[] swatches = new Swatch[COLORS.length + 2];
    private final Control[] controls = new Control[4];
    private final Runnable deliver = this::flush;
    private final LinearLayout inactive, paint, geometry, custom;
    private final TextView tint, hint;
    private final EditText hex;
    private final SeekBar hue;
    private Design design;
    private Function1<Design, Unit> update;
    private Function0<Unit> styles, clear;
    private SeekBar tracking;
    private boolean pending;
    private Dialog prompt;
    private final StudioHistory history;

    public static Function1<Context, View> factory() { return StudioAdjust::new; }

    public static Function1<View, Unit> bind(Design current, Function0<Unit> onStyles,
            Function0<Unit> onClear, Function1<Design, Unit> update) {
        return view -> {
            StudioAdjust panel = (StudioAdjust) view;
            panel.styles = onStyles;
            panel.clear = onClear;
            panel.update = update;
            if (panel.tracking == null && !panel.pending && !current.equals(panel.design)) {
                boolean newStyle = panel.design == null || panel.design.getArt() != current.getArt()
                        || panel.design.getSeed() != current.getSeed();
                if (newStyle) panel.custom.setVisibility(GONE);
                panel.design = current;
                panel.render();
            }
            return Unit.INSTANCE;
        };
    }

    private void change(Design next) {
        if (next.equals(design)) return;
        design = next;
        if (tracking != null) {
            if (!pending) postOnAnimation(deliver);
            pending = true;
        } else {
            render();
            update.invoke(next);
        }
    }

    private void flush() {
        if (!pending) return;
        pending = false;
        removeCallbacks(deliver);
        update.invoke(design);
    }

    @Override protected void onDetachedFromWindow() {
        if (tracking != null) flush();
        if (history != null) history.endDrag();
        removeCallbacks(deliver);
        tracking = null;
        pending = false;
        if (prompt != null) prompt.dismiss();
        super.onDetachedFromWindow();
    }

    private void color(int value) {
        change(style(design, value, design.getGradient(), design.getMotion()));
    }

    private StudioAdjust(Context c) {
        super(c);
        theme = new FolderTheme(c);
        history = StudioToolbar.find(c);
        android.content.res.Configuration config = getResources().getConfiguration();
        es = "es".equals(config.getLocales().get(0).getLanguage());
        narrow = config.screenWidthDp < 355 || config.fontScale > 1.15f;
        setOrientation(VERTICAL);
        setFocusableInTouchMode(true);
        inactive = card();
        heading(inactive, PALETTE, str("Sin diseño", "No style"));
        inactive.addView(note(str("Elige un estilo para ajustar su color, tamaño y movimiento.",
                "Choose a style to adjust its color, size and motion.")), MATCH, WRAP);
        inactive.addView(button(str("Elegir estilo", "Choose style"), true, () -> styles.invoke()), MATCH, WRAP);

        paint = card();
        LinearLayout title = heading(paint, PALETTE, str("Fondo y color", "Base and color"));
        title.addView(button(str("Restablecer", "Reset"), false, this::reset));
        choices(paint, base, new String[]{str("Degradado", "Gradient"), str("Mi fondo", "My wallpaper")},
                i -> change(style(design, design.getColor(), i == 0, design.getMotion())));
        LinearLayout colors = line();
        tint = note("");
        tint.setTextSize(14);
        colors.addView(tint, weight());
        Button pick = button(str("Personalizar", "Custom color"), false, this::toggleCustom);
        pick.setCompoundDrawablesRelative(theme.symbol(FolderTheme.EDIT, theme.accent, 17), null, null, null);
        pick.setCompoundDrawablePadding(dp(6));
        colors.addView(pick);
        paint.addView(colors, MATCH, WRAP);

        HorizontalScrollView strip = new HorizontalScrollView(c);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout palette = line();
        for (int i = 0; i < swatches.length; i++) {
            Swatch swatch = new Swatch(i);
            palette.addView(swatches[i] = swatch, dp(48), dp(48));
        }
        strip.addView(palette, WRAP, WRAP);
        paint.addView(strip, MATCH, WRAP);

        custom = column();
        custom.setVisibility(GONE);
        hue = slider(359, value -> {
            int rgb = Color.HSVToColor(new float[]{value, .64f, .96f});
            writeColor(rgb);
            color(rgb);
            selectSwatches(rgb);
        });
        hue.setContentDescription(str("Tono del color", "Color hue"));
        int[] stops = new int[7];
        for (int i = 0; i < 7; i++) stops[i] = Color.HSVToColor(new float[]{i * 60 % 360, .64f, .96f});
        GradientDrawable rainbow = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, stops);
        rainbow.setCornerRadius(dp(8));
        rainbow.setSize(dp(160), dp(10));
        hue.setProgressTintList(null);
        hue.setProgressBackgroundTintList(null);
        hue.setProgressDrawable(rainbow);
        hue.setSplitTrack(false);
        custom.addView(hue, MATCH, dp(48));
        LinearLayout input = line();
        hex = new EditText(c);
        hex.setSingleLine(true);
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setImeOptions(EditorInfo.IME_ACTION_DONE);
        hex.setHint("#RRGGBB");
        hex.setContentDescription(str("Código hexadecimal", "Hex color code"));
        hex.setTextColor(theme.ink);
        hex.setHintTextColor(theme.quiet);
        hex.setTextSize(16);
        hex.setBackgroundTintList(null);
        hex.setBackground(new InsetDrawable(theme.box(theme.surface, 16), 0, dp(2), dp(8), dp(2)));
        hex.setPadding(dp(12), dp(8), dp(12), dp(8));
        hex.setMinHeight(dp(48));
        hex.setOnEditorActionListener((v, action, key) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            useColor();
            return true;
        });
        input.addView(hex, weight());
        input.addView(button(str("Usar color", "Use color"), true, this::useColor));
        custom.addView(input, MATCH, WRAP);
        paint.addView(custom, MATCH, WRAP);

        geometry = card();
        heading(geometry, SLIDERS, str("Composición", "Composition"));
        for (int i = 0; i <= OPACITY; i++) controls[i] = new Control(geometry, i);

        LinearLayout animation = card();
        heading(animation, WAVE, str("Movimiento", "Motion"));
        choices(animation, motion, new String[]{str("Fijo", "Still"), str("Al tocar", "On touch"),
                str("Dinámico", "Dynamic")}, i -> change(style(design, design.getColor(), design.getGradient(),
                i == 0 ? Motion.STATIC : i == 1 ? Motion.INTERACTIVE : Motion.DYNAMIC)));
        hint = note("");
        animation.addView(hint, MATCH, WRAP);
        controls[MOVEMENT] = new Control(animation, MOVEMENT);

        LinearLayout decor = card();
        heading(decor, SPARK, str("Adornos", "Decorations"));
        decor.addView(note(str("Mantén pulsado un icono, una carpeta o un widget para editar su adorno.",
                "Long-press an icon, folder or widget to edit its decoration.")), MATCH, WRAP);
        decor.addView(button(str("Quitar todos los adornos", "Remove all decorations"), false, () ->
                prompt = PersonalPopup.confirm(c, str("¿Quitar todos los adornos?", "Remove all decorations?"),
                        str("Se quitarán de inmediato de los iconos, las carpetas y los widgets. No se puede deshacer.",
                                "Decorations will be removed from icons, folders and widgets immediately. This can’t be undone."),
                        str("Quitar", "Remove"), () -> clear.invoke())), MATCH, WRAP);
    }

    private void render() {
        Art art = design.getArt();
        boolean off = art == Art.OFF;
        inactive.setVisibility(off ? VISIBLE : GONE);
        paint.setVisibility(off ? GONE : VISIBLE);
        geometry.setVisibility(off ? GONE : VISIBLE);
        Motion mode = design.getMotion();
        select(motion, mode == Motion.STATIC ? 0 : mode == Motion.INTERACTIVE ? 1 : 2);
        boolean tilt = depth(art);
        if (mode == Motion.STATIC) hint.setText(str("Sin animaciones.", "Animations are off."));
        else if (mode == Motion.INTERACTIVE) hint.setText(str("Un efecto por toque. Pruébalo en la vista previa.",
                "One effect per touch. Try it on the preview."));
        else if (tilt) hint.setText(art == Art.SPLATS
                ? str("Inclina el móvil para explorar el relieve de la foto.", "Tilt your phone to explore the photo’s depth.")
                : str("Inclina el móvil para observar el planeta en 3D.", "Tilt your phone to view the planet in 3D."));
        else hint.setText(str("Se anima mientras ves el escritorio.", "Animates while the home screen is visible."));
        controls[MOVEMENT].set(tilt ? str("Recorrido", "Travel") : str("Intensidad", "Amount"), design.getMovement());
        controls[MOVEMENT].row.setVisibility(off || mode == Motion.STATIC ? GONE : VISIBLE);
        if (off) return;
        select(base, design.getGradient() ? 0 : 1);
        selectSwatches(design.getColor());
        if (custom.getVisibility() == VISIBLE && !hex.hasFocus()) syncColor();
        String density = art == Art.BOTANICAL ? str("Follaje", "Foliage")
                : art == Art.CONSTELLATION ? str("Estrellas", "Stars")
                : art == Art.FLOW ? str("Capas", "Layers")
                : art == Art.DOODLE ? str("Trazos", "Strokes")
                : tilt ? str("Detalle", "Detail") : str("Densidad", "Density");
        controls[DENSITY].set(density, design.getDensity());
        controls[SIZE].set(tilt ? "Zoom" : art == Art.FLOW ? str("Amplitud", "Width") : str("Tamaño", "Size"),
                design.getShape());
        controls[OPACITY].set(str("Opacidad", "Opacity"), design.getOpacity());
    }

    private void reset() {
        hideEditor();
        change(defaults(design));
    }

    private void useColor() {
        int value = parse(hex.getText().toString());
        if (value == 0) {
            hex.setError(str("Usa seis dígitos, por ejemplo #42ABD7", "Enter six digits, for example #42ABD7"));
            return;
        }
        hideEditor();
        color(value);
    }

    private void hideEditor() {
        if (hex.hasFocus()) {
            requestFocus();
            InputMethodManager ime = getContext().getSystemService(InputMethodManager.class);
            if (ime != null) ime.hideSoftInputFromWindow(hex.getWindowToken(), 0);
        }
        custom.setVisibility(GONE);
    }

    private void toggleCustom() {
        if (custom.getVisibility() == VISIBLE) hideEditor();
        else {
            custom.setVisibility(VISIBLE);
            syncColor();
        }
    }

    private void writeColor(int rgb) {
        hex.setError(null);
        hex.setText(String.format(Locale.ROOT, "#%06X", rgb & 0xffffff));
        hex.setSelection(hex.length());
    }

    private void syncColor() {
        int rgb = design.getColor() == 0 ? theme.accent : design.getColor();
        float[] hsv = new float[3];
        Color.colorToHSV(rgb, hsv);
        hue.setProgress(Math.round(hsv[0]));
        writeColor(rgb);
    }

    private void selectSwatches(int rgb) {
        tint.setText(rgb == 0 ? str("Automático", "Automatic") : String.format(Locale.ROOT, "#%06X", rgb & 0xffffff));
        boolean customColor = rgb != 0;
        for (int i = 0; i < COLORS.length; i++) {
            boolean on = rgb == COLORS[i];
            swatches[i + 2].setSelected(on);
            if (on) customColor = false;
        }
        swatches[0].setSelected(rgb == 0);
        swatches[1].setVisibility(customColor ? VISIBLE : GONE);
        swatches[1].setSelected(customColor);
        swatches[1].invalidate();
    }

    private final class Swatch extends View {
        private final int index;
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        Swatch(int index) {
            super(StudioAdjust.this.getContext());
            this.index = index;
            setContentDescription(index == 0 ? str("Color automático", "Automatic color")
                    : index == 1 ? str("Personalizar", "Custom color")
                    : String.format(Locale.ROOT, "#%06X", COLORS[index - 2] & 0xffffff));
            setFocusable(true);
            setBackground(theme.touch(Color.TRANSPARENT, 24));
            setOnClickListener(v -> {
                if (index == 1) toggleCustom();
                else {
                    hideEditor();
                    color(index == 0 ? 0 : COLORS[index - 2]);
                }
            });
        }

        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() * .5f, y = getHeight() * .5f;
            ink.setStyle(Paint.Style.FILL);
            if (index == 0) {
                for (int i = 0; i < COLORS.length; i++) {
                    ink.setColor(COLORS[i]);
                    canvas.drawArc(x-dp(16), y-dp(16), x+dp(16), y+dp(16),
                            i * 360f / COLORS.length, 360f / COLORS.length + .6f, true, ink);
                }
            } else {
                ink.setColor(index == 1 ? design.getColor() : COLORS[index - 2]);
                canvas.drawCircle(x, y, dp(16), ink);
            }
            if (isSelected()) {
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(dp(2));
                ink.setColor(theme.accent);
                canvas.drawCircle(x, y, dp(20), ink);
            }
        }
    }

    private SeekBar slider(int max, IntConsumer edit) {
        SeekBar bar = new SeekBar(getContext());
        bar.setMax(max);
        bar.setThumbTintList(ColorStateList.valueOf(theme.accent));
        bar.setProgressTintList(ColorStateList.valueOf(theme.accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(theme.muted));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar slider) {
                if (history != null) history.beginDrag();
                tracking = slider;
                slider.getParent().requestDisallowInterceptTouchEvent(true);
            }
            @Override public void onProgressChanged(SeekBar slider, int value, boolean user) {
                if (user) edit.accept(value);
            }
            @Override public void onStopTrackingTouch(SeekBar slider) {
                slider.getParent().requestDisallowInterceptTouchEvent(false);
                tracking = null;
                flush();
                if (history != null) history.endDrag();
            }
        });
        return bar;
    }

    private final class Control {
        final TextView title, value;
        final LinearLayout row;
        final SeekBar bar;

        Control(LinearLayout parent, int id) {
            row = narrow ? column() : line();
            LinearLayout caption = narrow ? line() : row;
            title = theme.text("", 14, theme.ink, true);
            caption.addView(title, narrow ? weight() : new LayoutParams(dp(83), WRAP));
            value = theme.text("", 14, theme.quiet, true);
            value.setGravity(Gravity.END);
            bar = slider(100, n -> {
                value.setText(n + "%");
                change(amount(design, id, n));
            });
            if (narrow) {
                caption.addView(value);
                row.addView(caption, MATCH, WRAP);
                row.addView(bar, MATCH, dp(48));
            } else {
                row.addView(bar, new LayoutParams(0, dp(48), 1));
                row.addView(value, dp(49), WRAP);
            }
            parent.addView(row, MATCH, WRAP);
        }

        void set(String label, int n) {
            title.setText(label);
            bar.setContentDescription(label);
            bar.setProgress(n);
            value.setText(n + "%");
        }
    }

    private void choices(LinearLayout parent, Button[] group, String[] labels, IntConsumer change) {
        LinearLayout row = line();
        row.setBackground(theme.box(theme.segment, 17));
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            Button item = button(labels[i], false, () -> change.accept(index));
            item.setPadding(dp(2), dp(6), dp(2), dp(6));
            row.addView(group[i] = item, new LayoutParams(0, MATCH, 1));
        }
        parent.addView(row, MATCH, WRAP);
    }

    private void select(Button[] group, int index) {
        for (int i = 0; i < group.length; i++) {
            boolean on = index == i;
            Button button = group[i];
            if (button.isSelected() == on && button.getTag() != null) continue;
            button.setSelected(on);
            button.setTag(Boolean.TRUE);
            button.setTextColor(on ? theme.onAccent : theme.ink);
            button.setBackground(theme.touch(on ? theme.accent : Color.TRANSPARENT, 14));
        }
    }

    private LinearLayout card() {
        LinearLayout card = column();
        card.setBackground(theme.box(theme.card, 22));
        card.setPadding(dp(14), dp(10), dp(14), dp(12));
        LayoutParams lp = new LayoutParams(MATCH, WRAP);
        lp.bottomMargin = dp(12);
        addView(card, lp);
        return card;
    }

    private LinearLayout heading(LinearLayout card, int icon, String label) {
        LinearLayout line = line();
        line.setMinimumHeight(dp(44));
        line.addView(new Mark(icon), dp(23), dp(23));
        TextView title = theme.text(label, 17, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        title.setPaddingRelative(dp(9), dp(5), 0, dp(5));
        line.addView(title, weight());
        card.addView(line, MATCH, WRAP);
        return line;
    }

    private TextView note(String label) {
        TextView view = theme.text(label, 14, theme.quiet, false);
        view.setPadding(0, dp(7), 0, dp(7));
        return view;
    }

    private Button button(String label, boolean primary, Runnable run) {
        Button button = theme.button(label, run);
        button.setTextColor(primary ? theme.onAccent : theme.accent);
        button.setBackground(theme.touch(primary ? theme.accent : Color.TRANSPARENT, 18));
        button.setPadding(dp(10), dp(8), dp(10), dp(8));
        return button;
    }

    private LayoutParams weight() { return new LayoutParams(0, WRAP, 1); }
    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        return column;
    }
    private LinearLayout line() {
        LinearLayout line = new LinearLayout(getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        return line;
    }
    private String str(String a, String b) { return es ? a : b; }
    private int dp(int value) { return theme.dp(value); }

    /** Fixed paths avoid font-dependent pictographs or theme-dependent tint. */
    private final class Mark extends View {
        private final Path path = new Path();
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);

        Mark(int type) {
            super(StudioAdjust.this.getContext());
            ink.setColor(theme.accent);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(1.8f);
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
            if (type == PALETTE) {
                path.addCircle(12, 8, 6, Path.Direction.CW);
                path.addCircle(8, 15, 6, Path.Direction.CW);
                path.addCircle(16, 15, 6, Path.Direction.CW);
            } else if (type == SLIDERS) {
                for (int i = 0; i < 3; i++) {
                    float y = 5 + i * 7, x = i == 1 ? 8 : 16;
                    path.moveTo(3, y); path.lineTo(x - 2.5f, y);
                    path.addCircle(x, y, 2.5f, Path.Direction.CW);
                    path.moveTo(x + 2.5f, y); path.lineTo(21, y);
                }
            } else if (type == WAVE) {
                path.moveTo(2, 12);
                path.cubicTo(6, -10, 11, 34, 16, 12);
                path.quadTo(19, 1, 22, 12);
            } else {
                path.moveTo(10, 4);
                path.quadTo(11, 12, 19, 13); path.quadTo(11, 14, 10, 22);
                path.quadTo(9, 14, 1, 13); path.quadTo(9, 12, 10, 4);
                path.moveTo(19, 2); path.lineTo(19, 8);
                path.moveTo(16, 5); path.lineTo(22, 5);
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.scale(getWidth() / 24f, getHeight() / 24f);
            canvas.drawPath(path, ink);
        }
    }
}
