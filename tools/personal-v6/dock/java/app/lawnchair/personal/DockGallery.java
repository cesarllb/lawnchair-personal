package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.lawnchair.personal.DockLayout.Preset;
import app.lawnchair.personal.DockLayout.Settings;
import app.lawnchair.preferences.PreferenceAdapter;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Native Layout content under the real Compose hotseat preview. */
public final class DockGallery extends LinearLayout {
    private final FolderTheme theme;
    private final boolean es;
    private final LinearLayout[] tiles = new LinearLayout[Preset.values().length];
    private final TextView[] names = new TextView[tiles.length];
    private final TextView hint;
    private final Button edit;
    private Settings settings;
    private DockSpacing popup;

    public static Function1<Context, View> factory() { return DockGallery::new; }

    public static Function1<DockGallery, Unit> bind(
            PreferenceAdapter<Boolean> enabled, PreferenceAdapter<Boolean> floating,
            PreferenceAdapter<Float> radius, PreferenceAdapter<Integer> left,
            PreferenceAdapter<Integer> top, PreferenceAdapter<Integer> right,
            PreferenceAdapter<Integer> bottom, PreferenceAdapter<Float> space,
            PreferenceAdapter<Float> indicator) {
        Settings settings = new Settings(enabled, floating, radius, left, top, right, bottom, space, indicator);
        // Read Compose state before AndroidView runs its update lambda. Rebinding
        // is read-only, even on the first visit with a completely custom dock.
        boolean visible = enabled.getState().getValue();
        DockLayout current = settings.read();
        return view -> {
            view.settings = settings;
            view.update(visible, current);
            return Unit.INSTANCE;
        };
    }

    private DockGallery(Context c) {
        super(c);
        es = "es".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        theme = new FolderTheme(c);
        setOrientation(VERTICAL);
        int edge = theme.dp(16);
        setPadding(edge, edge, edge, 0);
        TextView title = theme.text(es ? "Forma y espacio" : "Shape and spacing", 17, theme.ink, true);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        addView(title, MATCH_PARENT, WRAP_CONTENT);
        hint = theme.text("", 13, theme.quiet, false);
        hint.setPadding(0, theme.dp(3), 0, theme.dp(4));
        addView(hint, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout row = null;
        for (Preset preset : Preset.values()) {
            int i = preset.ordinal();
            if (i % 2 == 0) {
                row = new LinearLayout(c);
                row.setBaselineAligned(false);
                addView(row, MATCH_PARENT, WRAP_CONTENT);
            }
            LinearLayout tile = tiles[i] = new LinearLayout(c);
            tile.setOrientation(VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setFocusable(true);
            String label = es ? preset.spanish : preset.english;
            tile.setContentDescription(label);
            tile.setPadding(theme.dp(8), theme.dp(6), theme.dp(8), theme.dp(10));
            tile.setOnClickListener(v -> settings.apply(preset, theme.density));
            tile.addView(new Sketch(theme, preset.layout(theme.density), false), MATCH_PARENT, theme.dp(52));
            TextView name = names[i] = theme.text(label, 14, theme.ink, true);
            name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            name.setGravity(Gravity.CENTER);
            name.setCompoundDrawablePadding(theme.dp(5));
            tile.addView(name, WRAP_CONTENT, WRAP_CONTENT);
            LayoutParams cell = new LayoutParams(0, MATCH_PARENT, 1);
            cell.topMargin = theme.dp(8);
            if (i % 2 == 1) cell.setMarginStart(theme.dp(8));
            row.addView(tile, cell);
        }
        edit = theme.button(es ? "Personalizar" : "Customize", this::customize);
        edit.setTextColor(theme.accent);
        edit.setPadding(edge, theme.dp(8), edge, theme.dp(8));
        edit.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        edit.setCompoundDrawablePadding(theme.dp(10));
        edit.setCompoundDrawablesRelative(theme.symbol(FolderTheme.EDIT, theme.accent, 20), null,
                theme.symbol(FolderTheme.NEXT, theme.accent, 20), null);
        edit.setBackground(theme.touch(theme.card, 18));
        LayoutParams footer = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        footer.topMargin = theme.dp(8);
        addView(edit, footer);
    }

    private void update(boolean visible, DockLayout current) {
        DockStyle style = new DockStyle(getContext());
        if (!style.blur() && style.tint() == 0) {
            hint.setText(es ? "Sube la opacidad en Fondo para ver la forma."
                    : "Increase opacity in Style to see the shape.");
        } else if (!visible) {
            hint.setText(es ? "Al elegir un diseño se mostrará el fondo del dock."
                    : "Choosing a layout also turns on the dock background.");
        } else {
            hint.setText(es ? "Toca para aplicar. Se mantienen tus iconos y colores."
                    : "Tap to apply. Your icons and colors stay the same.");
        }
        boolean matched = false;
        for (Preset preset : Preset.values()) {
            int i = preset.ordinal();
            boolean active = visible && current.matches(preset.layout(theme.density));
            matched |= active;
            if (tiles[i].getBackground() != null && tiles[i].isSelected() == active) continue;
            tiles[i].setSelected(active);
            tiles[i].setBackground(theme.touch(active ? theme.selected : theme.card, 20));
            GradientDrawable outline = theme.box(Color.TRANSPARENT, 20);
            if (active) outline.setStroke(theme.dp(2), theme.accent);
            tiles[i].setForeground(outline);
            names[i].setTextColor(active ? theme.accent : theme.ink);
            names[i].setCompoundDrawablesRelative(active ? theme.symbol(FolderTheme.CHECK,
                    theme.accent, 16) : null, null, null, null);
        }
        edit.setSelected(!matched && visible);
        edit.setText(!matched && visible ? (es ? "Editar diseño personalizado" : "Edit custom layout")
                : (es ? "Personalizar" : "Customize"));
    }

    private void customize() {
        if (popup != null || !isAttachedToWindow()) return;
        popup = new DockSpacing(theme, settings, es);
        popup.setOnDismissListener(dialog -> {
            if (popup == dialog) popup = null;
        });
        popup.present();
    }

    @Override protected void onDetachedFromWindow() {
        if (popup != null) {
            popup.dismiss();
            popup = null;
        }
        super.onDetachedFromWindow();
    }

    /** One sample row. Use the launcher's clipping and inset rules, including
     * its physical pixel limits. A small gesture handle marks the screen edge. */
    static final class Sketch extends View {
        private final FolderTheme theme;
        private final DockLayout layout;
        private final boolean detail;
        private final DockShape plate = new DockShape();
        private final Path path = new Path();
        private final float[] corners = new float[8];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors = {0xfface8cd, 0xff99d3ff, 0xffffb3c5, 0xffffda9e};

        Sketch(FolderTheme theme, DockLayout layout, boolean detail) {
            super(theme.context);
            this.theme = theme;
            this.layout = layout;
            this.detail = detail;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float scale = Math.min(getWidth() / 304f, getHeight() / (detail ? 176f : 146f));
            if (scale <= 0) return;
            float d = theme.density;
            int height = Math.round(98 + 22 * layout.space);
            int saved = canvas.save();
            canvas.translate((getWidth() - 288 * scale) / 2, getHeight() - (height + 8) * scale);
            canvas.scale(scale, scale);
            plate.update(288, height, 1, layout.floating, layout.radius, 24, 8, 264, 82,
                    0, 0, 0, 14, Math.round(layout.left / d), Math.round(layout.top / d),
                    Math.round(layout.right / d), Math.round(layout.bottom / d));
            corners[0] = corners[1] = corners[2] = corners[3] = plate.topRadius;
            corners[4] = corners[5] = corners[6] = corners[7] = plate.bottomRadius;
            path.rewind();
            path.addRoundRect(plate.left, plate.top, plate.right, plate.bottom, corners, Path.Direction.CW);
            paint.setColor(0xff554379);
            canvas.drawPath(path, paint);
            for (int i = 0; i < 4; i++) {
                paint.setColor(colors[i]);
                canvas.drawCircle(48 + i * 64, 32, 20, paint);
            }
            paint.setColor(0xffd7ccee);
            canvas.drawRoundRect(48, 60, 240, 78, 9, 9, paint);
            paint.setColor(layout.floating || plate.bottom < height - 5 ? theme.quiet : 0xfff5eeff);
            canvas.drawRoundRect(108, height - 9, 180, height - 5, 2, 2, paint);
            if (detail && layout.indicator > 0) {
                paint.setColor(theme.accent);
                // Workspace page dots occupy their own strip above the dock.
                float y = -4 - 10 * layout.indicator;
                canvas.drawRoundRect(132, y - 2, 145, y + 2, 2, 2, paint);
                canvas.drawCircle(152, y, 2, paint);
            }
            canvas.restoreToCount(saved);
        }
    }
}
