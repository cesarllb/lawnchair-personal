package app.lawnchair.personal;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.lawnchair.personal.QuickAction.Kind;
import app.lawnchair.personal.QuickBar.Glyph;

import java.util.EnumMap;
import java.util.Map;

/** One resizable draft for Dock settings and long-press on the home screen. */
final class QuickEditor extends Dialog implements View.OnAttachStateChangeListener {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private final View source;
    private final boolean home, spanish;
    private final Context c;
    private final FolderTheme theme;
    private final QuickDraft draft;
    private final FrameLayout[] slots = new FrameLayout[QuickAction.SLOTS];
    private final Glyph[] glyphs = new Glyph[QuickAction.SLOTS];
    private final CharSequence[] names = new CharSequence[QuickAction.SLOTS];
    private final Map<Kind, Tile> tiles = new EnumMap<>(Kind.class);
    private final TextView number, title, alarmText, quantity;
    private final Drawable[] icons = new Drawable[QuickAction.SLOTS];
    private final CharSequence[] resolvedNames = new CharSequence[QuickAction.SLOTS];
    private final QuickAction[] cachedActions = new QuickAction[QuickAction.SLOTS];
    private final LinearLayout alarm;
    private final QuickReorder preview;
    private final TextView fewer, more;
    private final Button clear, iconChoice;
    private int generation;
    private boolean resumed;

    QuickEditor(View source, boolean home, int position) {
        super(source.getContext(), FolderTheme.isDark(source.getContext())
                ? android.R.style.Theme_Material_Dialog : android.R.style.Theme_Material_Light_Dialog);
        this.source = source;
        this.home = home;
        c = getContext();
        spanish = QuickShortcuts.es(c);
        theme = new FolderTheme(c);
        SharedPreferences prefs = QuickShortcuts.prefs(c);
        draft = new QuickDraft(key -> prefs.getString(key, null), position);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        String label = t("Editar accesos", "Edit shortcuts");
        setTitle(label);
        setCanceledOnTouchOutside(true);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setDimAmount(.44f);

        LinearLayout root = new LinearLayout(c) {
            @Override protected void onMeasure(int width, int height) {
                int limit = dp(Math.min(780, getResources().getConfiguration().screenHeightDp - 20));
                if (MeasureSpec.getMode(height) != MeasureSpec.UNSPECIFIED)
                    limit = Math.min(limit, MeasureSpec.getSize(height));
                super.onMeasure(width, MeasureSpec.makeMeasureSpec(Math.max(1, limit), MeasureSpec.AT_MOST));
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        if (Build.VERSION.SDK_INT >= 29) root.setForceDarkAllowed(false);
        int pad = dp(16);
        root.setPadding(pad, dp(8), pad, dp(12));
        float r = dp(26);
        GradientDrawable sheet = theme.box(theme.surface, 0);
        sheet.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        root.setBackground(sheet);

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = column();
        scroll.addView(body, MATCH, WRAP);
        // Keep the selection in view on phones. In landscape the complete form scrolls.
        android.content.res.Configuration config = c.getResources().getConfiguration();
        boolean compact = config.screenHeightDp < 535 || config.fontScale > 1.35f;
        LinearLayout top = compact ? body : root;
        LinearLayout header = row();
        TextView heading = theme.text(label, 21, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        header.addView(heading, weight());
        header.addView(icon(FolderTheme.CLOSE, t("Cancelar", "Cancel"), this::cancel), dp(48), dp(48));
        top.addView(header, MATCH, WRAP);
        LinearLayout count = row();
        TextView labelCount = theme.text(t("Iconos en la barra", "Icons in the bar"), 15, theme.ink, true);
        labelCount.setPaddingRelative(0, 0, dp(8), 0);
        count.addView(labelCount, weight());
        LinearLayout controls = row();
        controls.setBackground(theme.box(theme.segment, 28));
        fewer = countButton(false);
        more = countButton(true);
        quantity = theme.text("", 18, theme.ink, true);
        quantity.setGravity(Gravity.CENTER);
        quantity.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        controls.addView(fewer, dp(48), dp(48));
        controls.addView(quantity, dp(34), dp(48));
        controls.addView(more, dp(48), dp(48));
        count.addView(controls);
        top.addView(count, spaced(4));
        top.addView(theme.text(t("Toca para cambiar. Arrastra para mover.",
                "Tap to change. Drag to move."), 14, theme.quiet, false), spaced(8));
        preview = bar();
        top.addView(preview, spaced(8));

        LinearLayout current = row();
        LinearLayout labels = column();
        number = theme.text("", 13, theme.quiet, false);
        title = theme.text("", 18, theme.ink, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        labels.addView(number);
        labels.addView(title);
        current.addView(labels, weight());
        iconChoice = theme.button(t("Icono", "Icon"), this::chooseIcon);
        iconChoice.setBackground(theme.touch(theme.selected, 24));
        iconChoice.setTextColor(theme.accent);
        iconChoice.setCompoundDrawablesRelative(theme.symbol(FolderTheme.EDIT, theme.accent, 18),
                null, null, null);
        iconChoice.setCompoundDrawablePadding(dp(6));
        iconChoice.setPaddingRelative(dp(12), 0, dp(14), 0);
        current.addView(iconChoice);
        top.addView(current, spaced(10));

        alarm = row();
        alarm.setBackground(theme.box(theme.card, 17));
        alarm.setPaddingRelative(dp(12), 0, dp(4), 0);
        Glyph clock = new Glyph(c);
        clock.kind = Kind.CLOCK;
        clock.ink.setColor(theme.accent);
        alarm.addView(clock, dp(25), dp(25));
        alarmText = theme.text("", 14, theme.ink, false);
        alarmText.setPaddingRelative(dp(8), dp(7), dp(4), dp(7));
        alarm.addView(alarmText, weight());
        Button test = theme.button(t("Probar", "Test"), this::testAlarm);
        test.setBackground(theme.touch(Color.TRANSPARENT, 18));
        test.setTextColor(theme.accent);
        alarm.addView(test);
        body.addView(alarm, spaced(8));

        heading(body, t("Asignar", "Assign"));
        int available = (int) ((Math.min(480, config.screenWidthDp) - 32) / config.fontScale);
        choices(body, true, available < 326 ? 2 : 4, Kind.GOOGLE, Kind.APP, Kind.SHORTCUT, Kind.WIDGETS);
        heading(body, t("Acciones rápidas", "Quick actions"));
        choices(body, false, 1, Kind.CONTROLS);
        choices(body, false, available < 260 ? 1 : 2,
                Kind.CLOCK, Kind.CALENDAR, Kind.CAMERA, Kind.VOICE, Kind.APPS, Kind.SETTINGS);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP, 1f));

        LinearLayout footer = row();
        clear = theme.button(t("Vaciar", "Clear"), () -> assign(QuickAction.of(Kind.ADD)));
        clear.setBackground(theme.touch(theme.card, 24));
        clear.setTextColor(theme.ink);
        footer.addView(clear, weight());
        Button done = theme.button(t("Guardar", "Save"), () -> {
            if (QuickShortcuts.save(source, home, draft)) dismiss();
        });
        done.setTextColor(theme.onAccent);
        done.setBackground(theme.touch(theme.accent, 24));
        LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(0, WRAP, 1.45f);
        action.setMarginStart(dp(10));
        footer.addView(done, action);
        root.addView(footer, spaced(14));
        setContentView(root, new ViewGroup.LayoutParams(MATCH, WRAP));
    }

    void present() {
        show();
        int width = c.getResources().getConfiguration().screenWidthDp;
        getWindow().setLayout(dp(Math.min(480, width)), WRAP);
    }

    private String t(String es, String en) { return spanish ? es : en; }
    private int dp(int n) { return theme.dp(n); }
    private LinearLayout row() {
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        return line;
    }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(c);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, WRAP, 1f); }
    private LinearLayout.LayoutParams spaced(int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(margin);
        return lp;
    }
    private void heading(LinearLayout parent, String text) {
        TextView header = theme.text(text, 15, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) header.setAccessibilityHeading(true);
        parent.addView(header, spaced(14));
    }
    private ImageButton icon(int type, String label, Runnable click) {
        ImageButton button = new ImageButton(c);
        button.setImageTintList(null);
        button.setBackgroundTintList(null);
        button.setBackground(new InsetDrawable(theme.touch(theme.segment, 20), dp(4)));
        button.setPadding(0, 0, 0, 0);
        button.setImageDrawable(theme.symbol(type, theme.ink, 22));
        button.setContentDescription(label);
        button.setTooltipText(label);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    private TextView countButton(boolean add) {
        TextView control = theme.text(add ? "+" : "−", 24, theme.accent, true);
        control.setGravity(Gravity.CENTER);
        control.setFocusable(true);
        control.setBackground(new InsetDrawable(theme.touch(theme.surface, 22), dp(4)));
        control.setContentDescription(add ? t("Añadir posición", "Add position")
                : t("Ocultar última posición", "Hide last position"));
        control.setOnClickListener(v -> {
            int old = draft.count();
            draft.resize(old + (add ? 1 : -1));
            if (draft.count() > old) draft.select(old);
            refresh();
        });
        return control;
    }

    private QuickReorder bar() {
        QuickReorder line = new QuickReorder(c, theme, this::move);
        for (int i = 0; i < slots.length; i++) {
            final int position = i;
            FrameLayout slot = slots[i] = new FrameLayout(c);
            slot.setFocusable(true);
            slot.setOnClickListener(v -> {
                draft.select(position);
                select();
            });
            Glyph glyph = glyphs[i] = new Glyph(c);
            slot.addView(glyph, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
            line.addSlot(slot);
        }
        return line;
    }

    private void move(int from, int to) {
        draft.select(from);
        draft.moveTo(to);
        refresh();
        preview.announceForAccessibility(slots[draft.selected()].getContentDescription());
    }

    private void assign(QuickAction action) {
        if (!isShowing()) return;
        draft.assign(action);
        refresh();
    }

    private void chooseIcon() {
        int pos = draft.selected();
        int id = draft.group(pos);
        QuickPanels.icons(preview, draft.icon(pos), choice -> {
            if (isShowing() && draft.group(draft.selected()) == id) {
                draft.icon(choice);
                refresh();
            }
        });
    }
    private void pick(Kind kind) {
        int pos = draft.selected();
        if (kind == Kind.APP || kind == Kind.SHORTCUT) {
            QuickPicker.show(preview, draft.at(pos), kind == Kind.SHORTCUT, this::assign);
        } else if (kind == Kind.WIDGETS) {
            if (!QuickShortcuts.editable(source, home)) return;
            int group = draft.group(pos);
            QuickWidgets.configure(source.getContext(), group, pos, () -> {
                if (!isShowing() || draft.group(draft.selected()) != group) return;
                // Cancelling the first Android widget permission keeps the old shortcut.
                if (QuickWidgets.count(c, group) > 0) assign(QuickAction.of(Kind.WIDGETS));
                else refresh();
            });
        } else assign(QuickAction.of(kind));
    }

    private void testAlarm() {
        try {
            if (QuickIntents.open(c, Kind.CLOCK)) return;
        } catch (RuntimeException unavailable) {
            // The clock could be disabled while its activities are being queried.
        }
        Toast.makeText(c, t("No se encontró Reloj. Elige una aplicación.",
                "Clock unavailable. Choose an app."), Toast.LENGTH_LONG).show();
    }

    /** Connected buttons. Round the outside corners, keep the inner seams narrow. */
    private void choices(LinearLayout body, boolean stacked, int columns, Kind... kinds) {
        boolean rtl = c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        LinearLayout group = null;
        for (int i = 0; i < kinds.length; i++) {
            int col = i % columns;
            if (col == 0) {
                group = row();
                body.addView(group, spaced(i == 0 ? 8 : 4));
            }
            boolean left = rtl ? col == columns - 1 : col == 0;
            boolean right = rtl ? col == 0 : col == columns - 1;
            boolean top = i < columns, bottom = i >= kinds.length - columns;
            Tile item = new Tile(kinds[i], stacked);
            item.corners = new boolean[]{top && left, top && right, bottom && right, bottom && left};
            tiles.put(kinds[i], item);
            LinearLayout.LayoutParams lp = weight();
            if (col > 0) lp.setMarginStart(dp(4));
            group.addView(item, lp);
        }
    }

    private String label(Kind kind) {
        switch (kind) {
            case SHORTCUT: return t("Sistema", "System");
            case WIDGETS: return t("Widgets", "Widgets");
            case VOICE: return t("Voz", "Voice");
            case SETTINGS: return t("Ajustes", "Settings");
            default: return kind.label(spanish);
        }
    }

    private final class Tile extends LinearLayout {
        final Glyph glyph;
        final TextView text, check;
        boolean[] corners;
        Tile(Kind kind, boolean stacked) {
            super(QuickEditor.this.c);
            setOrientation(stacked ? VERTICAL : HORIZONTAL);
            setGravity(stacked ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            setPaddingRelative(dp(stacked ? 4 : 10), dp(8), dp(4), dp(8));
            setMinimumHeight(dp(stacked ? 75 : 52));
            setFocusable(true);
            glyph = new Glyph(c);
            glyph.reset(kind);
            addView(glyph, dp(28), dp(28));
            text = theme.text(label(kind), 14, theme.ink, true);
            text.setGravity(stacked ? Gravity.CENTER : Gravity.START);
            text.setPaddingRelative(stacked ? 0 : dp(7), stacked ? dp(4) : 0, 0, 0);
            if (stacked) {
                addView(text, MATCH, WRAP);
                check = null;
            } else {
                addView(text, weight());
                check = theme.text("✓", 16, theme.accent, true);
                check.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                check.setGravity(Gravity.CENTER);
                addView(check, dp(23), WRAP);
            }
            setContentDescription(kind == Kind.SHORTCUT ? t("Accesos del sistema", "System shortcuts")
                    : kind.label(spanish));
            setOnClickListener(v -> pick(kind));
        }

        void highlight(boolean on) {
            setSelected(on);
            GradientDrawable shape = theme.box(on ? theme.selected : theme.card, 0);
            float[] radii = new float[8];
            for (int i = 0; i < 4; i++) {
                radii[i * 2] = radii[i * 2 + 1] = dp(on ? 28 : corners[i] ? 22 : 6);
            }
            shape.setCornerRadii(radii);
            setBackground(new RippleDrawable(ColorStateList.valueOf(theme.ripple), shape, null));
            text.setTextColor(on ? theme.accent : theme.ink);
            if (check != null) check.setVisibility(on ? VISIBLE : GONE);
            glyph.ink.setColor(on || check == null ? theme.accent : theme.quiet);
            glyph.invalidate();
        }
    }

    private void refresh() {
        int version = ++generation;
        preview.display(draft.count());
        quantity.setText(Integer.toString(draft.count()));
        enable(fewer, draft.count() > 1);
        enable(more, draft.count() < QuickAction.SLOTS);
        for (int i = 0; i < draft.count(); i++) {
            int pos = i;
            QuickAction action = draft.at(pos);
            Glyph glyph = glyphs[pos];
            glyph.display(action.kind, draft.icon(pos));
            int id = draft.group(pos);
            int count = action.kind == Kind.WIDGETS ? QuickWidgets.count(c, id) : 0;
            glyph.count = count > 0 ? String.valueOf(count) : null;
            String fallback = action.kind == Kind.ADD ? t("Vacío", "Empty") : action.kind.label(spanish);
            if (count > 0) fallback += " (" + count + ")";
            if (cachedActions[id] == action && resolvedNames[id] != null) {
                describe(pos, resolvedNames[id]);
                glyph.resolved(icons[id]);
                continue;
            }
            describe(pos, fallback);
            QuickShortcuts.AppReceiver resolved = (name, image) -> {
                if (version != generation || !isShowing() || draft.at(pos) != action) return;
                cachedActions[id] = action;
                resolvedNames[id] = count > 0 ? name + " · " + count : name;
                icons[id] = image;
                describe(pos, resolvedNames[id]);
                glyph.resolved(image);
            };
            if (count > 0) QuickShortcuts.resolveGroup(glyph, id, resolved);
            else if (action.kind == Kind.APP || action.kind == Kind.SHORTCUT)
                QuickShortcuts.resolve(glyph, action, resolved);
        }
        select();
    }

    private void describe(int pos, CharSequence label) {
        names[pos] = label;
        slots[pos].setContentDescription(QuickShortcuts.slotTitle(c, pos) + " · " + label);
        if (draft.selected() == pos) title.setText(label);
    }

    private void enable(View button, boolean on) {
        button.setEnabled(on);
        button.setAlpha(on ? 1f : .42f);
    }

    private void select() {
        int pos = draft.selected();
        for (int i = 0; i < draft.count(); i++) {
            boolean on = i == pos;
            slots[i].setSelected(on);
            // The preview strip remains dark in both themes.
            slots[i].setBackground(new InsetDrawable(
                    theme.touch(on ? 0xffc6baff : Color.TRANSPARENT, 22), dp(2)));
            glyphs[i].ink.setColor(on ? 0xff2d2055 : Color.WHITE);
            glyphs[i].invalidate();
        }
        Kind active = draft.at(pos).kind;
        iconChoice.setVisibility(active == Kind.ADD ? View.GONE : View.VISIBLE);
        iconChoice.setContentDescription(t("Cambiar icono", "Change icon") + " · "
                + draft.icon(pos).label(spanish));
        number.setText(QuickShortcuts.slotTitle(c, pos));
        title.setText(names[pos]);
        enable(clear, active != Kind.ADD);
        for (Map.Entry<Kind, Tile> item : tiles.entrySet()) item.getValue().highlight(item.getKey() == active);
        alarm.setVisibility(active == Kind.CLOCK ? View.VISIBLE : View.GONE);
        if (active == Kind.CLOCK) {
            int version = generation;
            String fallback = t("Abrir alarmas o Reloj", "Open alarms or Clock");
            alarmText.setText(fallback);
            QuickShortcuts.nextAlarm(preview, time -> {
                if (version == generation && isShowing() && draft.at(draft.selected()).kind == Kind.CLOCK) {
                    alarmText.setText(time == null ? fallback : t("Próxima alarma · ", "Next alarm · ") + time);
                }
            });
        }
    }

    @Override protected void onStart() {
        super.onStart();
        source.addOnAttachStateChangeListener(this);
        refresh();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (!focus) resumed = true;
        else if (resumed && isShowing()) {
            resumed = false;
            // Recheck work-profile visibility and widget group contents after any child dialog.
            java.util.Arrays.fill(cachedActions, null);
            java.util.Arrays.fill(icons, null);
            java.util.Arrays.fill(resolvedNames, null);
            refresh();
        }
    }
    @Override protected void onStop() {
        generation++;
        source.removeOnAttachStateChangeListener(this);
        super.onStop();
    }
    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) { dismiss(); }
}
