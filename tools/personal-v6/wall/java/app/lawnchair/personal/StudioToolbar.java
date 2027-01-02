package app.lawnchair.personal;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ImageButton;
import android.widget.TextView;
import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.StudioStore;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

/** Native controls beside Studio's original interactive preview. */
public final class StudioToolbar extends LinearLayout {
    private static final int EXPAND = 0, SHOW = 1, HIDE = 2, DICE = 3, UNDO = 4, REDO = 5;
    private final FolderTheme theme;
    private final boolean es;
    private final StudioHistory history;
    private final Design applied;
    private final TextView name, status, items, variation, pages;
    private final ImageButton undo, redo;
    private Function0<Unit> expand, toggle, random;
    private Function1<Integer, Unit> go;
    private int currentPage, total;
    private boolean showing;

    public static Function1<Context, View> factory() { return StudioToolbar::new; }

    public static Function1<View, Unit> bind(String title, Design design, boolean showing, int page, int total,
            Function0<Unit> expand, Function0<Unit> toggle, Function1<Integer, Unit> go, Function0<Unit> random) {
        return v -> {
            StudioToolbar t = (StudioToolbar) v;
            t.expand = expand;
            t.toggle = toggle;
            t.go = go;
            t.random = random;
            t.update(title, design, showing, page, total);
            return Unit.INSTANCE;
        };
    }

    static StudioHistory find(Context c) {
        while (!(c instanceof StudioHistory.Owner) && c instanceof ContextWrapper) {
            Context next = ((ContextWrapper)c).getBaseContext();
            if (next == c) break;
            c = next;
        }
        return c instanceof StudioHistory.Owner ? ((StudioHistory.Owner)c).studioHistory() : null;
    }

    private StudioToolbar(Context c) {
        super(c);
        theme = new FolderTheme(c);
        es = QuickShortcuts.es(c);
        history = find(c);
        applied = StudioStore.INSTANCE.design(c);
        setOrientation(VERTICAL);
        setBackground(theme.box(theme.card, 19));
        if (Build.VERSION.SDK_INT >= 29) setForceDarkAllowed(false);
        name = theme.text("", 18, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) name.setAccessibilityHeading(true);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(9), dp(8), dp(7), 0);
        addView(name);
        status = theme.text("", 13, theme.quiet, false);
        status.setPadding(dp(9), dp(2), dp(6), dp(8));
        addView(status);
        TextView bigger = action(EXPAND, es ? "Ampliar" : "Full screen", () -> expand.invoke());
        bigger.setBackground(theme.touch(theme.selected, 16));
        bigger.setTextColor(theme.accent);
        items = action(SHOW, "", () -> toggle.invoke());
        variation = action(DICE, es ? "Otra variante" : "New variation", () -> random.invoke());
        LinearLayout controls = new LinearLayout(c);
        controls.setGravity(Gravity.CENTER);
        addView(controls, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        undo = historyButton(controls, false, es ? "Deshacer" : "Undo");
        redo = historyButton(controls, true, es ? "Rehacer" : "Redo");
        pages = theme.text("", 13, theme.ink, true);
        pages.setGravity(Gravity.CENTER);
        pages.setFocusable(true);
        pages.setMinimumHeight(dp(48));
        pages.setBackground(theme.touch(theme.segment, 18));
        pages.setOnClickListener(v -> go.invoke((currentPage + 1) % total));
        controls.addView(pages, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.15f));
        if (history == null) {
            undo.setVisibility(GONE);
            redo.setVisibility(GONE);
        }
    }

    private int dp(int x) { return theme.dp(x); }

    private TextView action(int icon, String text, Runnable run) {
        TextView button = theme.text(text, 14, theme.ink, true);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setMinimumHeight(dp(48));
        button.setPaddingRelative(dp(9), dp(5), dp(4), dp(5));
        button.setFocusable(true);
        button.setCompoundDrawablePadding(dp(8));
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(glyph(icon), null, null, null);
        button.setBackground(theme.touch(0, 16));
        button.setOnClickListener(v -> run.run());
        addView(button, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        return button;
    }

    private ImageButton historyButton(LinearLayout row, boolean forward, String text) {
        ImageButton button = new ImageButton(getContext());
        button.setBackgroundTintList(null);
        button.setImageTintList(null);
        button.setPadding(dp(4), dp(4), dp(4), dp(4));
        button.setMinimumHeight(dp(48));
        button.setFocusable(true);
        button.setBackground(theme.touch(0, 16));
        button.setTooltipText(text);
        button.setContentDescription(text);
        button.setImageDrawable(glyph(forward ? REDO : UNDO));
        button.setOnClickListener(v -> {
            history.move(forward);
            refreshButtons();
        });
        row.addView(button, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        return button;
    }

    private void update(String title, Design d, boolean show, int page, int count) {
        if (history != null) history.observe(d);
        refreshButtons();
        String preset = FlowCollection.nameOf(d);
        if (d.getArt() == Art.OFF) title = es ? "Sin patrón" : "No pattern";
        set(name, preset == null ? title : preset);
        String motion = d.getMotion() == Motion.STATIC ? (es ? "Fijo" : "Still")
                : d.getMotion() == Motion.INTERACTIVE ? (es ? "Al tocar" : "On touch") : (es ? "Dinámico" : "Dynamic");
        boolean draft = !d.equals(applied);
        String state = draft ? (es ? "Borrador" : "Draft") : (es ? "Actual" : "Current");
        set(status, d.getArt() == Art.OFF ? state : state + " · " + motion);
        status.setTextColor(draft ? theme.accent : theme.quiet);
        if (showing != show || items.length() == 0) {
            showing = show;
            items.setCompoundDrawablesRelativeWithIntrinsicBounds(glyph(show ? HIDE : SHOW), null, null, null);
            items.setText(es ? (show ? "Ocultar apps" : "Ver apps") : (show ? "Hide apps" : "Show apps"));
            items.setContentDescription(items.getText() + (es ? " en la vista previa" : " in the preview"));
        }
        variation.setVisibility(d.getArt() == Art.OFF ? GONE : VISIBLE);
        if (total != count || currentPage != page) {
            total = count;
            currentPage = page;
            pages.setVisibility(count > 1 ? VISIBLE : GONE);
            pages.setText((page + 1) + "/" + count + (getLayoutDirection() == LAYOUT_DIRECTION_RTL ? " ‹" : " ›"));
            String next = es ? "Página siguiente" : "Next page";
            pages.setContentDescription(next + " · " + pages.getText());
            pages.setTooltipText(next);
        }
    }

    private static void set(TextView view, String value) {
        if (!TextUtils.equals(view.getText(), value)) view.setText(value);
    }

    private void refreshButtons() {
        if (history == null) return;
        undo.setEnabled(history.canUndo());
        redo.setEnabled(history.canRedo());
        undo.setAlpha(undo.isEnabled() ? 1f : .36f);
        redo.setAlpha(redo.isEnabled() ? 1f : .36f);
    }

    private Drawable glyph(int type) {
        return new Glyph(type, dp(21), theme.accent);
    }

    private static final class Glyph extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final int size;
        Glyph(int kind, int px, int color) {
            size = px;
            paint.setColor(color);
            paint.setStrokeWidth(1.8f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (kind == UNDO || kind == REDO) {
                path.moveTo(4, 9); path.lineTo(14, 9);
                path.cubicTo(22, 9, 22, 19, 14, 19); path.lineTo(10, 19);
                path.moveTo(9, 4); path.lineTo(4, 9); path.lineTo(9, 14);
                if (kind == REDO) {
                    android.graphics.Matrix mirror = new android.graphics.Matrix();
                    mirror.setScale(-1, 1, 12, 12);
                    path.transform(mirror);
                }
                setAutoMirrored(true);
            } else if (kind == EXPAND) {
                path.moveTo(4, 10); path.lineTo(4, 4); path.lineTo(10, 4);
                path.moveTo(14, 4); path.lineTo(20, 4); path.lineTo(20, 10);
                path.moveTo(20, 14); path.lineTo(20, 20); path.lineTo(14, 20);
                path.moveTo(10, 20); path.lineTo(4, 20); path.lineTo(4, 14);
            } else if (kind == DICE) {
                path.addRoundRect(3, 3, 21, 21, 5, 5, Path.Direction.CW);
                for (int x = 8; x <= 16; x += 4) path.addCircle(x, x, .65f, Path.Direction.CW);
            } else {
                path.moveTo(2, 12); path.cubicTo(7, 3, 17, 3, 22, 12);
                path.cubicTo(17, 21, 7, 21, 2, 12);
                path.addCircle(12, 12, 3.3f, Path.Direction.CW);
                if (kind == HIDE) { path.moveTo(4, 3); path.lineTo(20, 21); }
            }
        }

        @Override public void draw(Canvas c) {
            int save = c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            if (isAutoMirrored() && getLayoutDirection() == LAYOUT_DIRECTION_RTL) c.scale(-1, 1, 12, 12);
            c.drawPath(path, paint);
            c.restoreToCount(save);
        }
        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
