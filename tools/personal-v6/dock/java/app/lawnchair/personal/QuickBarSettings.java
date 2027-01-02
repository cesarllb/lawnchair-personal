package app.lawnchair.personal;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Single action below the bar picker. The actual dock above it is the only preview. */
final class QuickBarSettings extends LinearLayout implements SharedPreferences.OnSharedPreferenceChangeListener {
    private final TextView summary;
    private final LinearLayout action;
    private final String title;

    QuickBarSettings(Context context) {
        super(context);
        FolderTheme t = new FolderTheme(context);
        setPaddingRelative(t.dp(16), t.dp(8), t.dp(16), t.dp(8));
        action = new LinearLayout(context) {
            @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        };
        action.setGravity(Gravity.CENTER_VERTICAL);
        action.setBackground(t.touch(t.card, 18));
        action.setPaddingRelative(t.dp(14), t.dp(15), t.dp(14), t.dp(15));
        action.setFocusable(true);
        action.setOnClickListener(v -> QuickShortcuts.edit(v, false, 0));
        ImageView edit = new ImageView(context);
        edit.setBackground(t.box(t.selected, 20));
        edit.setImageDrawable(t.symbol(FolderTheme.EDIT, t.accent, 22));
        edit.setScaleType(ImageView.ScaleType.CENTER);
        action.addView(edit, t.dp(40), t.dp(40));
        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);
        labels.setPaddingRelative(t.dp(14), 0, t.dp(8), 0);
        title = QuickShortcuts.es(context) ? "Editar accesos" : "Edit shortcuts";
        labels.addView(t.text(title, 17, t.ink, true));
        summary = t.text("", 14, t.quiet, false);
        summary.setPadding(0, t.dp(4), 0, 0);
        labels.addView(summary);
        labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        action.addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        ImageView arrow = new ImageView(context);
        arrow.setImageDrawable(t.symbol(FolderTheme.NEXT, t.quiet, 22));
        action.addView(arrow, t.dp(22), t.dp(22));
        addView(action, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        QuickShortcuts.prefs(getContext()).registerOnSharedPreferenceChangeListener(this);
        update();
    }

    @Override protected void onDetachedFromWindow() {
        QuickShortcuts.prefs(getContext()).unregisterOnSharedPreferenceChangeListener(this);
        removeCallbacks(refresh);
        super.onDetachedFromWindow();
    }

    private final Runnable refresh = this::update;

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (isAttachedToWindow()) {
            removeCallbacks(refresh);
            post(refresh);
        }
    }

    private void update() {
        Context c = getContext();
        QuickDraft draft = new QuickDraft(key -> QuickShortcuts.prefs(c).getString(key, null), 0);
        String detail = QuickBarSummary.describe(draft, QuickShortcuts.es(c));
        summary.setText(detail);
        action.setContentDescription(title + ". " + detail);
    }

    /** Only a tap on a visible shortcut edits it. Do not launch an app from the
     * preview, or consume a swipe intended for the scrolling preferences page. */
    static final class PreviewTap implements OnTouchListener {
        private final int slop;
        private final Rect bounds = new Rect();
        private final int[] origin = new int[2];
        private float x, y;
        private QuickBar.Shortcut down;

        PreviewTap(View sample) {
            slop = ViewConfiguration.get(sample.getContext()).getScaledTouchSlop();
        }

        @Override public boolean onTouch(View sample, MotionEvent e) {
            int event = e.getActionMasked();
            if (event == MotionEvent.ACTION_DOWN) {
                x = e.getRawX();
                y = e.getRawY();
                sample.getRootView().getLocationOnScreen(origin);
                down = hit(sample, Math.round(x) - origin[0], Math.round(y) - origin[1]);
                return down != null;
            }
            if (down == null) return false;
            if (event == MotionEvent.ACTION_CANCEL || e.getPointerCount() != 1
                    || Math.abs(e.getRawX() - x) > slop || Math.abs(e.getRawY() - y) > slop) {
                down = null;
            } else if (event == MotionEvent.ACTION_UP) {
                QuickBar.Shortcut target = down;
                down = null;
                sample.getRootView().getLocationOnScreen(origin);
                if (hit(sample, Math.round(e.getRawX()) - origin[0],
                        Math.round(e.getRawY()) - origin[1]) == target) {
                    QuickShortcuts.edit(sample, false, target.slot);
                }
            }
            return true;
        }

        private QuickBar.Shortcut hit(View view, int x, int y) {
            if (view.getVisibility() != VISIBLE || view.getAlpha() == 0f) return null;
            if (view instanceof QuickBar.Shortcut) {
                return view.getGlobalVisibleRect(bounds) && bounds.contains(x, y)
                        ? (QuickBar.Shortcut) view : null;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) {
                    QuickBar.Shortcut match = hit(group.getChildAt(i), x, y);
                    if (match != null) return match;
                }
            }
            return null;
        }
    }
}
