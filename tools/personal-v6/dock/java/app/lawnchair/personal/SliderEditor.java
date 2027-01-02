package app.lawnchair.personal;

import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;

import static app.lawnchair.personal.SliderConfig.*;

/** Edits one draft. The live desktop is updated only by Save. */
public final class SliderEditor extends Dialog implements View.OnAttachStateChangeListener {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private final View source;
    private final boolean home, es;
    private final Context c;
    private final FolderTheme theme;
    private final SliderConfig draft;
    private final Preview preview;
    private final Switch active, avoid;
    private final Button[] edges = new Button[4];
    private final Button center, addApp, addShortcut, save;
    private final TextView lengthLabel, positionLabel, count, empty;
    private final SeekBar length, position;
    private final LinearLayout list;
    private boolean watching;
    private final BroadcastReceiver profile = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent event) { dismiss(); }
    };

    public static void show(View source, boolean home) {
        if (!QuickShortcuts.editable(source, home)) return;
        SliderEditor editor = new SliderEditor(source, home);
        editor.show();
        int width = editor.c.getResources().getConfiguration().screenWidthDp;
        editor.getWindow().setLayout(editor.dp(Math.min(520, width)), WRAP);
    }

    private SliderEditor(View source, boolean home) {
        super(source.getContext(), FolderTheme.isDark(source.getContext())
                ? android.R.style.Theme_Material_Dialog : android.R.style.Theme_Material_Light_Dialog);
        this.source = source;
        this.home = home;
        c = getContext();
        theme = new FolderTheme(c);
        es = QuickShortcuts.es(c);
        draft = SliderConfig.load(source.getContext());
        Configuration config = c.getResources().getConfiguration();
        int width = (int) ((Math.min(520, config.screenWidthDp) - 32) / config.fontScale);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        String title = t("Deslizador", "Slider");
        setTitle(title);
        setCanceledOnTouchOutside(true);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setDimAmount(.44f);

        LinearLayout sheet = new LinearLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                int max = dp(Math.min(820, getResources().getConfiguration().screenHeightDp - 20));
                if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) max = Math.min(max, MeasureSpec.getSize(h));
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.max(1, max), MeasureSpec.AT_MOST));
            }
        };
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(16), dp(8), dp(16), dp(12));
        if (Build.VERSION.SDK_INT >= 29) sheet.setForceDarkAllowed(false);
        GradientDrawable surface = theme.box(theme.surface, 0);
        float r = dp(28);
        surface.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        sheet.setBackground(surface);
        ScrollView scroll = new ScrollView(c);
        LinearLayout body = column();
        scroll.addView(body, MATCH, WRAP);
        // Keep the rail visible while fine-tuning it on a portrait phone.
        boolean pin = config.screenHeightDp >= 660 && config.fontScale <= 1.15f && width >= 300;
        LinearLayout top = pin ? sheet : body;
        LinearLayout header = row();
        header.addView(heading(title, 22), weight(1));
        active = toggle(t("Activar", "Enable"), draft.enabled);
        header.addView(active);
        top.addView(header, MATCH, WRAP);

        LinearLayout card = column();
        card.setBackground(theme.box(theme.card, 22));
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        boolean stack = width < 300;
        LinearLayout layout = stack ? column() : row();
        preview = new Preview(c);
        LinearLayout.LayoutParams phone = new LinearLayout.LayoutParams(dp(76), dp(132));
        phone.gravity = Gravity.CENTER;
        if (!stack) phone.setMarginEnd(dp(14));
        layout.addView(preview, phone);
        LinearLayout options = column();
        options.addView(heading(t("Borde", "Edge"), 15), MATCH, WRAP);
        String[] names = es ? new String[]{"Arriba", "Derecha", "Abajo", "Izquierda"}
                : new String[]{"Top", "Right", "Bottom", "Left"};
        for (int i = 0; i < edges.length; i += 2) {
            LinearLayout pair = row();
            for (int j = i; j < i + 2; j++) {
                final int edge = j;
                Button option = theme.button(names[j], () -> {
                    draft.edge = edge;
                    updateEdge();
                });
                option.setPadding(dp(3), dp(4), dp(3), dp(4));
                edges[j] = option;
                LinearLayout.LayoutParams lp = weight(1);
                if (j > i) lp.setMarginStart(dp(6));
                pair.addView(option, lp);
            }
            options.addView(pair, spaced(6));
        }
        if (stack) layout.addView(options, spaced(6));
        else layout.addView(options, weight(1));
        card.addView(layout, MATCH, WRAP);
        avoid = toggle(t("Dejar libre el dock", "Keep dock clear"), draft.avoidDock);
        card.addView(avoid, spaced(4));
        top.addView(card, spaced(6));

        lengthLabel = theme.text("", 15, theme.ink, true);
        positionLabel = theme.text("", 15, theme.ink, true);
        length = slider(t("Longitud", "Length"), 25, draft.length);
        position = slider(t("Posición", "Position"), 0, draft.position);
        Button full = smallButton(t("De esquina a esquina", "Corner to corner"), () -> length.setProgress(100));
        center = smallButton(t("Centrar", "Center"), () -> position.setProgress(50));
        control(body, lengthLabel, full, length, width < 282);
        control(body, positionLabel, center, position, width < 212);
        count = heading("", 17);
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(count, spaced(12));
        empty = theme.text("", 14, theme.quiet, false);
        body.addView(empty, spaced(6));
        addApp = smallButton(t("Añadir app", "Add app"), () -> pick(false));
        addShortcut = smallButton(t("Añadir acceso del sistema", "Add system shortcut"), () -> pick(true));
        if (width < 316) {
            body.addView(addApp, spaced(10));
            body.addView(addShortcut, spaced(6));
        } else {
            LinearLayout add = row();
            add.addView(addApp, weight(1));
            LinearLayout.LayoutParams lp = weight(1.95f);
            lp.setMarginStart(dp(8));
            add.addView(addShortcut, lp);
            body.addView(add, spaced(10));
        }
        list = column();
        body.addView(list, spaced(6));
        sheet.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP, 1f));
        LinearLayout footer = row();
        Button cancel = smallButton(t("Cancelar", "Cancel"), this::cancel);
        cancel.setTextColor(theme.ink);
        cancel.setBackground(theme.touch(theme.card, 24));
        footer.addView(cancel, weight(1));
        save = smallButton(t("Guardar", "Save"), this::commit);
        save.setTextColor(theme.onAccent);
        save.setBackground(theme.touch(theme.accent, 24));
        LinearLayout.LayoutParams primary = weight(1.2f);
        primary.setMarginStart(dp(10));
        footer.addView(save, primary);
        sheet.addView(footer, spaced(12));
        setContentView(sheet, new ViewGroup.LayoutParams(MATCH, WRAP));

        active.setOnCheckedChangeListener((button, value) -> {
            draft.enabled = value;
            updateSave();
        });
        avoid.setOnCheckedChangeListener((button, value) -> {
            draft.avoidDock = value;
            preview.invalidate();
        });
        for (QuickAction action : draft.items) list.addView(new Item(action), spaced(6));
        updateEdge();
        updateList();
    }

    private String t(String spanish, String english) { return es ? spanish : english; }
    private int dp(int value) { return theme.dp(value); }
    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(c);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(c);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private LinearLayout.LayoutParams weight(float value) { return new LinearLayout.LayoutParams(0, WRAP, value); }
    private LinearLayout.LayoutParams spaced(int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(gap);
        return lp;
    }
    private TextView heading(String text, int size) {
        TextView label = theme.text(text, size, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) label.setAccessibilityHeading(true);
        return label;
    }
    private static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : .42f);
    }
    private Button smallButton(String title, Runnable action) {
        Button button = theme.button(title, action);
        button.setTextColor(theme.accent);
        button.setBackground(theme.touch(theme.selected, 24));
        button.setPadding(dp(10), dp(5), dp(10), dp(5));
        return button;
    }
    private Switch toggle(String label, boolean value) {
        Switch toggle = new Switch(c);
        toggle.setText(label);
        toggle.setTextSize(15);
        toggle.setTextColor(theme.ink);
        toggle.setSwitchPadding(dp(10));
        toggle.setMinHeight(dp(48));
        toggle.setThumbTintList(theme.state(theme.accent, theme.muted));
        toggle.setTrackTintList(theme.state(theme.selected, theme.line));
        toggle.setChecked(value);
        return toggle;
    }
    private SeekBar slider(String name, int min, int value) {
        SeekBar bar = new SeekBar(c);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        bar.setContentDescription(name);
        bar.setMin(min);
        bar.setMax(100);
        bar.setProgress(value);
        bar.setKeyProgressIncrement(1);
        bar.setThumbTintList(ColorStateList.valueOf(theme.accent));
        bar.setProgressTintList(ColorStateList.valueOf(theme.accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(theme.line));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar view) {}
            @Override public void onStopTrackingTouch(SeekBar view) {}
            @Override public void onProgressChanged(SeekBar view, int value, boolean user) {
                if (view == length) draft.length = value;
                else draft.position = value;
                updateRange();
            }
        });
        return bar;
    }
    private void control(LinearLayout body, TextView label, Button action, SeekBar bar, boolean stack) {
        LinearLayout line = stack ? column() : row();
        if (stack) line.addView(label, MATCH, WRAP);
        else line.addView(label, weight(1));
        action.setBackground(theme.touch(Color.TRANSPARENT, 22));
        line.addView(action);
        body.addView(line, spaced(stack ? 12 : 4));
        body.addView(bar, MATCH, dp(48));
    }
    private void updateEdge() {
        for (int i = 0; i < edges.length; i++) {
            boolean chosen = i == draft.edge;
            edges[i].setSelected(chosen);
            edges[i].setTextColor(chosen ? theme.onAccent : theme.ink);
            edges[i].setBackground(theme.touch(chosen ? theme.accent : theme.surface, chosen ? 24 : 14));
        }
        avoid.setVisibility(draft.edge == TOP ? View.GONE : View.VISIBLE);
        updateRange();
    }
    private void updateRange() {
        boolean movable = draft.length < 100;
        lengthLabel.setText(t("Longitud", "Length") + " · " + draft.length + " %");
        String text = t("Posición", "Position");
        positionLabel.setText(movable ? text + " · " + draft.position + " %" : text);
        position.setContentDescription(vertical() ? t("Posición desde arriba", "Position from top")
                : t("Posición desde la izquierda", "Position from left"));
        positionLabel.setTextColor(movable ? theme.ink : theme.quiet);
        enable(center, movable);
        enable(position, movable);
        preview.invalidate();
    }
    private boolean vertical() { return draft.edge == LEFT || draft.edge == RIGHT; }

    private void commit() {
        if ((draft.enabled && draft.items.isEmpty()) || !QuickShortcuts.editable(source, home)) return;
        if (draft.save(source.getContext())) dismiss();
        else Toast.makeText(c, t("No se pudo guardar. Vuelve a abrir el editor.",
                "Could not save. Reopen the editor."), Toast.LENGTH_LONG).show();
    }

    private void pick(boolean system) {
        if (!QuickShortcuts.editable(source, home) || draft.items.size() >= LIMIT) return;
        QuickPicker.show(system ? addShortcut : addApp, null, system, action -> {
            if (!isShowing() || !QuickShortcuts.editable(source, home) || draft.items.size() >= LIMIT
                    || action.kind != (system ? QuickAction.Kind.SHORTCUT : QuickAction.Kind.APP)) return;
            String key = action.encode();
            for (QuickAction existing : draft.items) {
                if (existing.encode().equals(key)) {
                    Toast.makeText(c, t("Este acceso ya está en el deslizador.",
                            "This shortcut is already on the slider."), Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            draft.items.add(action);
            if (draft.items.size() == 1) active.setChecked(true);
            list.addView(new Item(action), spaced(6));
            updateList();
        });
    }

    private void updateSave() {
        boolean needsItem = draft.enabled && draft.items.isEmpty();
        enable(save, !needsItem);
        empty.setVisibility(draft.items.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(needsItem ? t("Para guardar, añade una app o un acceso, o desactiva el deslizador.",
                "To save, add an app or shortcut, or turn off the slider.")
                : t("Añade una app o un acceso para usar el deslizador.",
                "Add an app or shortcut to use the slider."));
    }

    private void updateList() {
        int size = draft.items.size();
        count.setText(t("Accesos", "Shortcuts") + " · " + size + "/" + LIMIT);
        updateSave();
        enable(addApp, size < LIMIT);
        enable(addShortcut, size < LIMIT);
        for (int i = 0; i < size; i++) ((Item) list.getChildAt(i)).number(i);
        preview.invalidate();
    }

    /** Keep each resolved icon attached to its action through every reorder. */
    private final class Item extends LinearLayout {
        final QuickAction action;
        final QuickBar.Glyph icon;
        final TextView title, detail;
        final ImageButton up, down, remove;

        Item(QuickAction action) {
            super(c);
            this.action = action;
            setGravity(Gravity.CENTER_VERTICAL);
            setBackground(theme.box(theme.card, 18));
            setPaddingRelative(dp(10), dp(6), dp(2), dp(6));
            Configuration config = getResources().getConfiguration();
            boolean stack = (Math.min(520, config.screenWidthDp) - 32) / config.fontScale < 265;
            LinearLayout info = stack ? row() : this;
            if (stack) setOrientation(VERTICAL);
            icon = new QuickBar.Glyph(c);
            icon.ink.setColor(theme.accent);
            icon.reset(action.kind);
            info.addView(icon, dp(34), dp(34));
            LinearLayout labels = column();
            labels.setPaddingRelative(dp(10), 0, dp(3), 0);
            title = theme.text(t("No disponible", "Unavailable"), 15, theme.ink, true);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            detail = theme.text("", 12, theme.quiet, false);
            detail.setPadding(0, dp(2), 0, 0);
            labels.addView(title, MATCH, WRAP);
            labels.addView(detail, MATCH, WRAP);
            info.addView(labels, weight(1));
            LinearLayout buttons = stack ? row() : this;
            if (stack) {
                buttons.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                addView(info, MATCH, WRAP);
                addView(buttons, MATCH, WRAP);
            }
            up = operation(buttons, -1);
            down = operation(buttons, 1);
            remove = operation(buttons, 0);
            QuickShortcuts.resolve(this, action, (label, drawable) -> {
                if (!isShowing() || getParent() != list) return;
                title.setText(label);
                icon.resolved(drawable);
                number(list.indexOfChild(this));
                preview.invalidate();
            });
        }

        private ImageButton operation(LinearLayout buttons, int step) {
            ImageButton button = new ImageButton(c);
            button.setBackgroundTintList(null);
            button.setImageTintList(null);
            button.setBackground(theme.touch(Color.TRANSPARENT, 24));
            button.setPadding(0,0,0,0);
            button.setLayoutDirection(LAYOUT_DIRECTION_LTR);
            button.setImageDrawable(theme.symbol(step == 0 ? FolderTheme.CLOSE : FolderTheme.NEXT,
                    step == 0 ? theme.quiet : theme.accent, 21));
            button.setRotation(step * 90);
            button.setOnClickListener(v -> change(step));
            buttons.addView(button, dp(48), dp(48));
            return button;
        }

        private void change(int step) {
            int from = list.indexOfChild(this), to = from + step;
            if (from < 0 || to < 0 || to >= draft.items.size() || !QuickShortcuts.editable(source, home)) return;
            list.removeViewAt(from);
            if (step == 0) draft.items.remove(from);
            else {
                Collections.swap(draft.items, from, to);
                list.addView(this, to);
            }
            updateList();
            if (step != 0) {
                announceForAccessibility(title.getText() + " · " + detail.getText());
                post(() -> {
                    if (isAttachedToWindow()) requestRectangleOnScreen(new Rect(0,0,getWidth(),getHeight()));
                });
            }
        }

        void number(int i) {
            detail.setText((i+1) + " · " + action.kind.label(es));
            String suffix = " · " + (i+1) + " · " + title.getText();
            up.setContentDescription(t("Subir", "Move up") + suffix);
            down.setContentDescription(t("Bajar", "Move down") + suffix);
            remove.setContentDescription(t("Quitar", "Remove") + suffix);
            enable(up, i > 0);
            enable(down, i+1 < draft.items.size());
        }
    }

    /** The miniature uses physical edges just like the home screen, including in RTL. */
    private final class Preview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Preview(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int save = canvas.save();
            canvas.scale(getWidth()/390f, getHeight()/678f);
            paint.setColor(theme.muted);
            canvas.drawRoundRect(0,0,390,678,60,60,paint);
            paint.setColor(theme.surface);
            canvas.drawRoundRect(6,6,384,672,54,54,paint);
            paint.setColor(theme.selected);
            canvas.drawRoundRect(33,102,357,211,26,26,paint);
            paint.setColor(theme.line);
            for (int i = 0; i < 8; i++)
                canvas.drawCircle(69+84*(i%4), 286+84*(i/4), 26, paint);
            canvas.drawRoundRect(19,562,371,648,40,40,paint);
            paint.setColor(theme.surface);
            for (int i = 0; i < 4; i++) canvas.drawCircle(69+84*i,605,26,paint);
            int bottom = draft.avoidDock && draft.edge != TOP ? 550 : 648;
            boolean side = vertical();
            int available = side ? bottom-30 : 352;
            float span = available*draft.length/100f;
            float offset = (available-span)*draft.position/100f;
            float x = side ? (draft.edge == LEFT ? 19 : 315) : 19+offset;
            float y = side ? 30+offset : (draft.edge == TOP ? 30 : bottom-56);
            canvas.translate(x,y);
            paint.setColor(theme.accent);
            paint.setAlpha(225);
            canvas.drawRoundRect(0,0,side ? 56 : span,side ? span : 56,27,27,paint);
            int n = Math.min(list.getChildCount(), (int)(span/52));
            for (int i = 0; i < n; i++) {
                float mid = span/2 + (i-(n-1)/2f)*52;
                QuickBar.Glyph icon = ((Item) list.getChildAt(i)).icon;
                int child = canvas.save();
                canvas.translate(side ? 28 : mid, side ? mid : 28);
                if (icon.getWidth() > 0 && icon.getDrawable() != null) {
                    canvas.translate(-19,-19);
                    canvas.scale(38f/icon.getWidth(), 38f/icon.getHeight());
                    icon.draw(canvas);
                } else {
                    paint.setColor(theme.onAccent);
                    canvas.drawCircle(0,0,13,paint);
                }
                canvas.restoreToCount(child);
            }
            canvas.restoreToCount(save);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        source.addOnAttachStateChangeListener(this);
        IntentFilter changes = new IntentFilter(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        changes.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);
        try {
            if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(profile, changes, Context.RECEIVER_NOT_EXPORTED);
            else c.registerReceiver(profile, changes);
            watching = true;
        } catch (SecurityException restricted) {
            // The picker and launcher also check visibility at selection and launch.
        }
    }
    @Override protected void onStop() {
        source.removeOnAttachStateChangeListener(this);
        if (watching) c.unregisterReceiver(profile);
        watching = false;
        super.onStop();
    }
    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { dismiss(); }
}
