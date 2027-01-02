package app.lawnchair.personal;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A single window around the entire shortcut. Only the edit overlay owns drags. */
final class DockPopup extends FrameLayout {
    private final FolderTheme theme;
    private final boolean es;
    private final ViewGroup card;
    private final View header;
    private final DockPopupFrame placement;
    private final WidgetFrame frame;
    private final SharedPreferences prefs;
    private final BooleanSupplier editable;
    private final ImageButton edit;
    private final Drawable natural, floating;
    private final int focusMode;
    private FrameLayout overlay;
    private LinearLayout bar;
    private TextView dimensions;
    private Dialog controls;
    private boolean suspended, resumeAfterLayout;
    private IntConsumer widthChanged;
    private Consumer<Boolean> pause;

    DockPopup(Dialog owner, FolderTheme theme, ViewGroup card, LinearLayout header,
              int slot, boolean widgets, BooleanSupplier editable) {
        super(theme.context);
        this.theme = theme;
        es = QuickShortcuts.es(getContext());
        this.card = card;
        this.header = header;
        this.editable = editable;
        this.focusMode = card.getDescendantFocusability();
        placement = new DockPopupFrame(widgets, slot, theme.density);
        frame = placement.frame;
        prefs = QuickShortcuts.prefs(getContext());
        reload();
        setMotionEventSplittingEnabled(false);
        setOnClickListener(v -> owner.cancel());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (Build.VERSION.SDK_INT >= 29) setForceDarkAllowed(false);
        Window window = owner.getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        natural = card.getBackground();
        floating = widgets ? theme.box(theme.surface, 28) : natural;
        card.setClickable(true); // Don't treat gaps between controls as taps outside.
        card.setClipToOutline(true);
        addView(card);
        edit = symbol(FolderTheme.WIDE, t("Tamaño y posición", "Size and position"), this::begin);
        header.addView(edit, header.getChildCount() - 1, new LinearLayout.LayoutParams(dp(48), dp(48)));
        owner.setContentView(this);
    }

    private void reload() {
        try {
            placement.restore(prefs.getString(placement.key, null));
        } catch (ClassCastException invalid) {
            placement.restore(null);
        }
    }

    void onWidth(IntConsumer listener) { widthChanged = listener; }
    void onPauseSizes(Consumer<Boolean> listener) { pause = listener; }

    // Widget arrangement has its own controls. Give that editor its original
    // full width and height without discarding the popup's saved placement.
    void contentEditor(boolean active, boolean allowed) {
        suspended = active;
        edit.setVisibility(!active && allowed ? VISIBLE : GONE);
        requestLayout();
    }

    boolean editing() { return overlay != null && overlay.getVisibility() == VISIBLE; }
    private String t(String spanish, String english) { return es ? spanish : english; }
    private int dp(int value) { return theme.dp(value); }
    private static int exact(int px) { return MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY); }

    private ImageButton symbol(int glyph, String label, Runnable action) {
        ImageButton button = new ImageButton(getContext());
        button.setBackgroundTintList(null);
        button.setImageTintList(null);
        button.setImageDrawable(theme.symbol(glyph, theme.accent, 22));
        button.setBackground(theme.touch(Color.TRANSPARENT, 24));
        button.setContentDescription(label);
        button.setTooltipText(label);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private Button button(String label, Runnable action, boolean primary) {
        Button b = theme.button(label, action);
        b.setTextColor(primary ? theme.onAccent : theme.accent);
        b.setBackground(theme.touch(primary ? theme.accent : theme.selected, 24));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setMaxLines(1);
        b.setEllipsize(TextUtils.TruncateAt.END);
        return b;
    }

    private void createOverlay() {
        overlay = new FrameLayout(getContext());
        overlay.setClickable(true);
        overlay.setMotionEventSplittingEnabled(false);
        GradientDrawable shade = theme.box(0x32000000, 28);
        shade.setStroke(Math.max(1, dp(2)), theme.accent);
        overlay.setBackground(shade);
        overlay.setClipToOutline(true);
        bar = new LinearLayout(getContext());
        bar.setMotionEventSplittingEnabled(false);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(theme.surface);
        bar.setPadding(dp(6), 0, dp(6), 0);
        dimensions = theme.text("", 14, theme.accent, true);
        dimensions.setCompoundDrawablesRelative(theme.symbol(FolderTheme.WIDE, theme.accent, 20),
                null, null, null);
        dimensions.setCompoundDrawablePadding(dp(6));
        dimensions.setPaddingRelative(dp(8), 0, dp(4), 0);
        dimensions.setGravity(Gravity.CENTER_VERTICAL);
        dimensions.setSingleLine();
        dimensions.setEllipsize(TextUtils.TruncateAt.END);
        dimensions.setOnClickListener(v -> adjust());
        dimensions.setOnTouchListener(new Drag(false));
        bar.addView(dimensions, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        bar.addView(button(t("Listo", "Done"), this::save, true), WRAP_CONTENT, dp(48));
        bar.addView(symbol(FolderTheme.CLOSE, t("Cancelar", "Cancel"), this::cancelEdit), dp(48), dp(48));
        overlay.addView(bar, MATCH_PARENT, dp(60));
        Button adjust = button(t("Ajustar", "Adjust"), this::adjust, false);
        LayoutParams lp = new LayoutParams(WRAP_CONTENT, dp(48), Gravity.BOTTOM | Gravity.LEFT);
        lp.setMargins(dp(10), 0, dp(68), dp(10));
        overlay.addView(adjust, lp);
        Button grip = button("↘", this::adjust, true);
        grip.setPadding(0, 0, 0, 0);
        grip.setTextSize(24);
        grip.setContentDescription(t("Cambiar tamaño del panel", "Resize panel"));
        grip.setOnTouchListener(new Drag(true));
        lp = new LayoutParams(dp(48), dp(48), Gravity.BOTTOM | Gravity.RIGHT);
        lp.setMargins(0, 0, dp(10), dp(10));
        overlay.addView(grip, lp);
        addView(overlay);
    }

    private void begin() {
        if (editing() || suspended || !editable.getAsBoolean()) return;
        if (overlay == null) createOverlay();
        if (pause != null) pause.accept(true);
        resumeAfterLayout = false;
        card.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        card.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        overlay.setVisibility(VISIBLE);
        dimensions.requestFocus();
        requestLayout();
    }

    private void save() {
        if (!editing()) return;
        if (editable.getAsBoolean()) {
            SharedPreferences.Editor editor = prefs.edit();
            String value = frame.encode();
            if (value == null) editor.remove(placement.key);
            else editor.putString(placement.key, value);
            editor.apply();
        }
        cancelEdit();
    }

    boolean cancelEdit() {
        if (!editing()) return false;
        if (controls != null) controls.dismiss();
        reload();
        overlay.setVisibility(GONE);
        card.setDescendantFocusability(focusMode);
        card.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        resumeAfterLayout = true;
        edit.requestFocus();
        requestLayout();
        return true;
    }

    private void adjust() {
        if (controls != null || !editing()) return;
        controls = WidgetControls.show(getContext(), frame, es, () -> {
            // Reset must show the measured automatic dimensions in the stepper, too.
            if (frame.automatic()) measureCard(getWidth(), getHeight());
            requestLayout();
        });
        controls.setOnDismissListener(d -> controls = null);
    }

    @Override protected void onDetachedFromWindow() {
        if (controls != null) controls.dismiss();
        super.onDetachedFromWindow();
    }

    private void measureCard(int width, int height) {
        int w = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        int h = Math.max(0, height - getPaddingTop() - getPaddingBottom());
        placement.fit(w, h);
        boolean wrap = suspended || frame.automatic();
        Drawable background = wrap && !editing() ? natural : floating;
        if (card.getBackground() != background) card.setBackground(background);
        int actualWidth = wrap ? placement.naturalWidth() : frame.width;
        if (widthChanged != null) widthChanged.accept(actualWidth);
        card.measure(exact(actualWidth), wrap ? MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST)
                : exact(frame.height));
        if (wrap) placement.wrap(card.getMeasuredHeight());
    }

    @Override protected void onMeasure(int width, int height) {
        int w = MeasureSpec.getSize(width), h = MeasureSpec.getSize(height);
        setMeasuredDimension(w, h);
        measureCard(w, h);
        if (!editing()) return;
        int headerHeight = card.getPaddingTop() + header.getMeasuredHeight()
                + (placement.widgets ? dp(4) : 0);
        bar.getLayoutParams().height = Math.max(dp(56), headerHeight);
        String size = Math.round(frame.width / theme.density) + " × "
                + Math.round(frame.height / theme.density) + " dp";
        if (!size.contentEquals(dimensions.getText())) {
            dimensions.setText(size);
            dimensions.setContentDescription(t("Mover panel", "Move panel") + " · " + size);
        }
        overlay.measure(exact(frame.width), exact(frame.height));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = getPaddingLeft() + frame.left, y = getPaddingTop() + frame.top;
        card.layout(x, y, x + frame.width, y + frame.height);
        if (editing()) overlay.layout(x, y, x + frame.width, y + frame.height);
        if (resumeAfterLayout) {
            resumeAfterLayout = false;
            if (pause != null) pause.accept(false);
        }
    }

    private final class Drag implements OnTouchListener {
        private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        private final boolean resize;
        private boolean active, moved;
        private int startX, startY;
        private float rawX, rawY;
        private String before;

        Drag(boolean resize) { this.resize = resize; }

        @Override public boolean onTouch(View view, MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                active = editing();
                moved = false;
                startX = resize ? frame.width : frame.left;
                startY = resize ? frame.height : frame.top;
                rawX = e.getRawX();
                rawY = e.getRawY();
                before = frame.encode();
                return active;
            }
            if (!active || !editing()) return true;
            if (action == MotionEvent.ACTION_CANCEL || e.getPointerCount() != 1) {
                active = false;
                frame.restore(before);
                requestLayout();
                return true;
            }
            int dx = Math.round(e.getRawX() - rawX), dy = Math.round(e.getRawY() - rawY);
            moved |= Math.abs(dx) > slop || Math.abs(dy) > slop;
            if (moved) {
                if (resize) frame.resizeTo(startX + dx, startY + dy);
                else frame.moveTo(startX + dx, startY + dy);
                requestLayout();
            }
            if (action == MotionEvent.ACTION_UP) {
                active = false;
                if (!moved) view.performClick();
            }
            return true;
        }
    }
}
