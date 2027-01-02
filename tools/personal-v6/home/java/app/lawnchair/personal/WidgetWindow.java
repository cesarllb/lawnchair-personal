package app.lawnchair.personal;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.hotseat.DockEditor;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** An interactive widget in normal use. Only its editing overlay handles drags. */
public final class WidgetWindow extends Dialog implements Application.ActivityLifecycleCallbacks {
    private final WidgetBinding binding;
    private final FolderTheme theme;
    private final WidgetFrame frame;
    private final FrameLayout root, overlay;
    private final LinearLayout card;
    private final TextView heading;
    private final Button action, reset;
    private final ImageButton close;
    private final boolean es;
    private final CharSequence title;
    private boolean editing;
    private Dialog controls;

    /** Icon swipes only. Folder peeks keep their original pager and host. */
    public static void showForIcon(Launcher home, View source) {
        if (home == null || !SwipeWidget.enabled(source)) return;
        WorkspaceItemInfo item = (WorkspaceItemInfo) source.getTag();
        if (!open(home, source, SwipeWidget.slot(item), SwipeWidget.id(home, item), false))
            unavailable(home);
    }

    static void unavailable(Launcher home) {
        Toast.makeText(home, NestedFolders.es(home)
                ? "Widget no disponible. Revisa el perfil o elige otro widget."
                : "Widget unavailable. Check the profile or choose another widget.", Toast.LENGTH_SHORT).show();
    }

    static boolean open(Launcher home, View source, String key, int id, boolean edit) {
        if (edit && !QuickShortcuts.editable(source, true)) return false;
        WidgetWindow window = null;
        try {
            window = new WidgetWindow(home, source, key, id, edit);
            window.show();
            return true;
        } catch (RuntimeException unavailable) {
            if (window != null) {
                window.binding.stop();
                home.getApplication().unregisterActivityLifecycleCallbacks(window);
                if (window.isShowing()) window.dismiss();
            }
            return false;
        }
    }

    private String t(String es, String en) { return this.es ? es : en; }
    private int dp(int size) { return theme.dp(size); }

    private WidgetWindow(Launcher home, View source, String key, int id, boolean edit) {
        super(home, FolderTheme.isDark(home) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        setOwnerActivity(home);
        theme = new FolderTheme(getContext());
        binding = new WidgetBinding(home, source, key, id, theme);
        frame = binding.frame;
        es = NestedFolders.es(home);
        title = DockWidgets.INSTANCE.labelForProvider(home, binding.provider);
        setTitle(title);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.42f);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        root = new FrameLayout(getContext());
        root.setOnClickListener(v -> cancel());
        if (Build.VERSION.SDK_INT >= 29) root.setForceDarkAllowed(false);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                layoutFrame();
                return insets;
            });
        }
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> layoutFrame());
        card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(theme.box(theme.surface, 26));
        card.setClipToOutline(true);
        card.setElevation(dp(9));
        card.setClickable(true);
        card.setPadding(dp(8), 0, dp(8), dp(8));
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        heading = theme.text("", 15, theme.ink, true);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setSingleLine();
        heading.setEllipsize(TextUtils.TruncateAt.END);
        heading.setPaddingRelative(dp(10), 0, 0, 0);
        heading.setOnTouchListener(new Drag(false));
        heading.setOnClickListener(v -> adjust());
        header.addView(heading, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        action = theme.button("", this::toggle);
        action.setPadding(0, 0, 0, 0);
        header.addView(action, dp(64), dp(48));
        close = new ImageButton(getContext());
        close.setImageDrawable(theme.symbol(FolderTheme.CLOSE, theme.ink, 22));
        close.setBackground(theme.touch(Color.TRANSPARENT, 24));
        close.setOnClickListener(v -> cancel());
        header.addView(close, dp(48), dp(48));
        card.addView(header, MATCH_PARENT, dp(52));
        FrameLayout body = new FrameLayout(getContext());
        body.addView(new FolderShelf.Fit(binding.view), MATCH_PARENT, MATCH_PARENT);
        overlay = new FrameLayout(getContext());
        GradientDrawable veil = theme.box((theme.surface & 0xffffff) | 0xb0000000, 18);
        veil.setStroke(dp(2), theme.accent);
        overlay.setBackground(veil);
        overlay.setClickable(true);
        LinearLayout tools = new LinearLayout(getContext());
        tools.setGravity(Gravity.CENTER);
        Button adjust = button(t("Ajustar", "Adjust"), this::adjust);
        tools.addView(adjust, WRAP_CONTENT, dp(48));
        reset = button(t("Restablecer", "Reset"), this::reset);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(WRAP_CONTENT, dp(48));
        rp.setMarginStart(dp(6));
        tools.addView(reset, rp);
        FrameLayout.LayoutParams toolsLp = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER);
        toolsLp.bottomMargin = dp(16);
        overlay.addView(tools, toolsLp);
        Button grip = button("↘", this::adjust);
        grip.setPadding(0, 0, 0, 0);
        grip.setTextSize(24);
        grip.setOnTouchListener(new Drag(true));
        grip.setContentDescription(t("Cambiar tamaño del widget", "Resize widget"));
        overlay.addView(grip, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.RIGHT | Gravity.BOTTOM));
        body.addView(overlay, MATCH_PARENT, MATCH_PARENT);
        card.addView(body, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        root.addView(card, new FrameLayout.LayoutParams(1, 1, Gravity.LEFT | Gravity.TOP));
        setContentView(root, new android.view.ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        setEditing(edit);
    }

    private Button button(String label, Runnable run) {
        Button b = theme.button(label, run);
        b.setTextColor(theme.onAccent);
        b.setBackground(theme.touch(theme.accent, 24));
        b.setPadding(dp(12), 0, dp(12), 0);
        return b;
    }

    private void layoutFrame() {
        int w = root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
        int h = root.getHeight() - root.getPaddingTop() - root.getPaddingBottom();
        if (w <= 0 || h <= 0) return;
        int margin = Math.min(dp(12), Math.max(0, Math.min(w - dp(188), h - dp(160)) / 2));
        frame.fit(w - 2 * margin - 2 * dp(8), h - 2 * margin - dp(52) - dp(8));
        int width = frame.width + 2 * dp(8), height = frame.height + dp(52) + dp(8);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) card.getLayoutParams();
        if (lp.width != width || lp.height != height) {
            lp.width = width;
            lp.height = height;
            card.setLayoutParams(lp);
        }
        card.setTranslationX(margin + frame.left);
        card.setTranslationY(margin + frame.top);
        reset.setVisibility(frame.width >= dp(232) && frame.height >= dp(136) ? View.VISIBLE : View.GONE);
        if (editing) {
            heading.setText("↕  " + Math.round(frame.width / theme.density) + " × "
                    + Math.round(frame.height / theme.density));
        }
    }

    private void setEditing(boolean active) {
        editing = active;
        binding.editing(active);
        overlay.setVisibility(active ? View.VISIBLE : View.GONE);
        binding.view.setImportantForAccessibility(active ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        binding.view.setDescendantFocusability(active ? android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                : android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        heading.setClickable(active);
        heading.setText(active ? "" : title);
        heading.setContentDescription(active ? t("Mover widget o abrir controles", "Move widget or open controls") : null);
        close.setContentDescription(active ? t("Cancelar", "Cancel") : t("Cerrar widget", "Close widget"));
        action.setVisibility(active || DockEditor.INSTANCE.canEdit$lawnchair(binding.home)
                ? View.VISIBLE : View.GONE);
        action.setText(active ? t("Listo", "Done") : t("Editar", "Edit"));
        action.setTextColor(active ? theme.onAccent : theme.accent);
        action.setBackground(theme.touch(active ? theme.accent : theme.surface, 24));
        layoutFrame();
    }

    private void toggle() {
        if (editing) {
            if (!binding.save()) { dismiss(); return; }
            setEditing(false);
        } else if (binding.current() && QuickShortcuts.editable(binding.source, true)) {
            setEditing(true);
        }
    }

    @Override public void cancel() {
        if (!editing) { super.cancel(); return; }
        binding.restore();
        setEditing(false);
    }

    private void reset() {
        frame.restore(null);
        layoutFrame();
    }

    private void adjust() {
        if (!editing || controls != null) return;
        controls = WidgetControls.show(binding.home, frame, es, this::layoutFrame);
        controls.setOnDismissListener(dialog -> controls = null);
    }

    private final class Drag implements View.OnTouchListener {
        private final boolean resize;
        private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        private boolean tracking, moved;
        private float downX, downY;
        private int startX, startY;
        private String before;

        Drag(boolean resize) { this.resize = resize; }

        @Override public boolean onTouch(View v, MotionEvent e) {
            if (!editing) return false;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                tracking = true;
                moved = false;
                downX = e.getRawX();
                downY = e.getRawY();
                startX = resize ? frame.width : frame.left;
                startY = resize ? frame.height : frame.top;
                before = frame.encode();
                return true;
            }
            if (!tracking) return true;
            if (action == MotionEvent.ACTION_CANCEL || e.getPointerCount() > 1) {
                tracking = false;
                frame.restore(before);
                layoutFrame();
                return true;
            }
            int dx = Math.round(e.getRawX() - downX), dy = Math.round(e.getRawY() - downY);
            if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
            if (moved) {
                if (resize) frame.resizeTo(startX + dx, startY + dy);
                else frame.moveTo(startX + dx, startY + dy);
                layoutFrame();
            }
            if (action == MotionEvent.ACTION_UP) {
                tracking = false;
                if (!moved) v.performClick();
            }
            return true;
        }
    }

    @Override protected void onStart() {
        super.onStart();
        getWindow().setLayout(MATCH_PARENT, MATCH_PARENT);
        binding.start();
        binding.home.getApplication().registerActivityLifecycleCallbacks(this);
    }

    @Override protected void onStop() {
        binding.home.getApplication().unregisterActivityLifecycleCallbacks(this);
        if (controls != null) controls.dismiss();
        binding.stop();
        super.onStop();
    }

    @Override public void onActivityPaused(Activity a) { if (a == binding.home) dismiss(); }
    @Override public void onActivityDestroyed(Activity a) { if (a == binding.home) dismiss(); }
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityCreated(Activity a, Bundle state) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
}
