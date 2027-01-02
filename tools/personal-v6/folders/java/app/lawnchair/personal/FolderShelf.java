package app.lawnchair.personal;

import android.app.Dialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.lawnchair.hotseat.DockWidgets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Extra controls for PeekWidgets. Launcher retains ownership of widget IDs,
 * the host lifecycle, the picker and the workspace lock. */
public final class FolderShelf {
    private FolderShelf() {}
    public interface Container { boolean resizeShelf(View panel, int height); }
    public interface Panel { void stepShelf(int delta); }

    private static final String PREFIX = "peek_v4:folder:";
    static String widgetKey(int folderId, int slot) { return PREFIX + folderId + ":" + slot; }
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("folder_shelf_ui", 0);
    }
    private static String group(String slot) {
        return slot.substring(0, slot.lastIndexOf(':') + 1);
    }

    public static void displayed(Context c, String slot) {
        if (!slot.startsWith(PREFIX)) return;
        String id = group(slot);
        SharedPreferences p = prefs(c);
        if (!slot.equals(p.getString(id, null))) p.edit().putString(id, slot).apply();
    }

    // Called only after the picker commits a replacement or removes an ID.
    public static void changed(Context c, SharedPreferences widgets, String slot, int widgetId) {
        if (!slot.startsWith(PREFIX)) return;
        if (widgetId > 0) {
            displayed(c, slot);
            return;
        }
        String id = group(slot);
        SharedPreferences p = prefs(c);
        if (!slot.equals(p.getString(id, null))) return;
        for (int i = 0; i < 4; ++i) {
            if (widgets.getInt(id + i, 0) > 0) {
                displayed(c, id + i);
                return;
            }
        }
        p.edit().remove(id).remove(id + "folded").apply();
    }

    public static String current(Context c, int folderId) {
        return prefs(c).getString(PREFIX + folderId + ":", null);
    }

    public static List<String> dialogKeys(SharedPreferences widgets, String slot) {
        if (!slot.startsWith(PREFIX)) return Collections.singletonList(slot);
        ArrayList<String> keys = new ArrayList<>(4);
        String id = group(slot);
        for (int i = 0; i < 4; ++i) {
            if (widgets.getInt(id + i, 0) > 0) keys.add(id + i);
        }
        return keys.isEmpty() ? Collections.singletonList(slot) : keys;
    }

    // The expanded dialog uses the same Android host ID. Reclaim its update
    // callback and show the dialog's last selection when focus returns.
    public static int resume(LinearLayout panel, List<String> keys, AppWidgetHost host) {
        if (panel.getChildAt(1) != null) {
            try {
                host.startListening();
            } catch (RuntimeException unavailable) {
                // The normal render path can still show an unavailable widget.
            }
        }
        return Math.max(0, keys.indexOf(prefs(panel.getContext()).getString(group(keys.get(0)), null)));
    }

    private static int dp(View v, int n) {
        return Math.round(v.getResources().getDisplayMetrics().density * n);
    }

    public static int bind(LinearLayout panel, List<String> keys, int available, boolean floating) {
        if (!keys.get(0).startsWith(PREFIX)) return 0;
        String id = group(keys.get(0));
        SharedPreferences p = prefs(panel.getContext());
        int index = Math.max(0, keys.indexOf(p.getString(id, null)));
        boolean es = "es".equals(panel.getResources().getConfiguration().getLocales().get(0).getLanguage());
        boolean dark = (panel.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        LinearLayout bar = (LinearLayout) panel.getChildAt(0);
        TextView title = (TextView) bar.getChildAt(0);
        int ink = title.getCurrentTextColor();
        int header = dp(panel, 48);
        bar.getLayoutParams().height = header;
        bar.setPaddingRelative(dp(panel, 12), 0, dp(panel, 2), 0);
        title.setTextSize(floating ? 16 : 14);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        for (int i = 1; i < bar.getChildCount(); i++) {
            View action = bar.getChildAt(i);
            action.getLayoutParams().width = action.getLayoutParams().height = header;
            action.setTooltipText(action.getContentDescription());
        }
        if (keys.size() > 1) {
            ImageButton next = (ImageButton) bar.getChildAt(1);
            int inset = dp(panel, 12);
            next.setPadding(inset, inset, inset, inset);
            next.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            next.setImageDrawable(new Next(ink));
            next.setScaleX(panel.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1);
            // Do not steal horizontal gestures from app lists or interactive widgets.
            title.setOnTouchListener(new Swipe((Panel) panel, title));
            title.setOnLongClickListener(v -> { ((Panel) panel).stepShelf(-1); return true; });
        }

        View shell = panel.getChildAt(1);
        if (shell != null) {
            GradientDrawable surface = new GradientDrawable();
            surface.setColor(dark ? 0xff202328 : 0xffe9edf1);
            surface.setCornerRadius(dp(panel, floating ? 22 : 14));
            shell.setBackground(surface);
            shell.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) shell.getLayoutParams();
            int gap = dp(panel, 5);
            lp.setMargins(gap, 0, gap, gap);
        }
        if (floating) {
            if (shell instanceof FrameLayout) {
                ImageButton size = new ImageButton(panel.getContext());
                FolderTheme theme = new FolderTheme(panel.getContext());
                size.setImageDrawable(theme.symbol(FolderTheme.WIDE, ink, 22));
                size.setContentDescription(es ? "Tamaño y posición" : "Size and position");
                size.setTooltipText(size.getContentDescription());
                size.setBackground(theme.touch(0, 24));
                size.setOnClickListener(v -> {
                    View current = ((FrameLayout) shell).getChildAt(0);
                    if (current instanceof ShelfFrame) ((ShelfFrame) current).edit(es);
                });
                bar.addView(size, new LinearLayout.LayoutParams(header, header));
            }
            return index;
        }
        int expanded = ShelfSize.reserve(available, panel.getLayoutParams().height, header, false);
        boolean collapsed = shell == null || p.getBoolean(id + "folded", false);
        panel.getLayoutParams().height = ShelfSize.reserve(available, expanded, header, collapsed);
        if (shell != null && collapsed) shell.setVisibility(View.GONE);
        if (expanded == 0) {
            panel.setVisibility(View.GONE);
            return index;
        }
        title.setTooltipText(es ? "Abrir widget ampliado" : "Open larger widget");
        Fold button = new Fold(panel.getContext(), ink, es);
        button.label(collapsed);
        button.setOnClickListener(v -> {
            if (shell == null) {
                title.performClick();
                return;
            }
            boolean fold = shell.getVisibility() == View.VISIBLE;
            int height = fold ? header : expanded;
            if (!(panel.getParent() instanceof Container)
                    || !((Container) panel.getParent()).resizeShelf(panel, height)) return;
            panel.getLayoutParams().height = height;
            shell.setVisibility(fold ? View.GONE : View.VISIBLE);
            p.edit().putBoolean(id + "folded", fold).apply();
            button.label(fold);
            panel.requestLayout();
        });
        bar.addView(button, new LinearLayout.LayoutParams(header, header));
        return index;
    }

    // If even the 48dp header would overlap apps, reuse the existing footer
    // affordance to open the complete collection in a larger dialog.
    public static void fallback(View panel, View button) {
        if (panel.getLayoutParams().height != 0 || button == null) return;
        View title = ((ViewGroup)((ViewGroup)panel).getChildAt(0)).getChildAt(0);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(v -> title.performClick());
    }

    public static void mount(FrameLayout shell, View host, ViewGroup.LayoutParams lp, String key) {
        if (!key.startsWith(PREFIX)) {
            shell.addView(host, lp);
            return;
        }
        shell.addView(new ShelfFrame((AppWidgetHostView) host, key), lp);
    }

    /** The folder reserves its app rows first. Adjust only the widget within
     * the remaining shelf, including when returning from the expanded view. */
    private static final class ShelfFrame extends ViewGroup {
        final String key;
        final int id;
        final Fit fit;
        final WidgetFrame frame;
        final SharedPreferences prefs;
        Dialog controls;

        ShelfFrame(AppWidgetHostView host, String key) {
            super(host.getContext());
            this.key = key;
            id = host.getAppWidgetId();
            prefs = DockWidgets.INSTANCE.prefs(getContext());
            fit = new Fit(host);
            addView(fit);
            frame = new WidgetFrame(id, getResources().getDisplayMetrics().density,
                    dp(this, 96), dp(this, 64), Integer.MAX_VALUE);
            frame.fillByDefault();
            try { frame.restore(prefs.getString(WidgetFrame.PREFIX + key, null)); }
            catch (ClassCastException corrupt) { frame.restore(null); }
        }

        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
            setMeasuredDimension(width, height);
            frame.fit(width, height);
            fit.measure(MeasureSpec.makeMeasureSpec(frame.width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(frame.height, MeasureSpec.EXACTLY));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            fit.layout(frame.left, frame.top, frame.left + frame.width, frame.top + frame.height);
        }

        void edit(boolean es) {
            if (controls != null || id <= 0 || !QuickShortcuts.editable(this, true)) return;
            controls = WidgetControls.show(getContext(), frame, es, this::requestLayout, () -> {
                if (!isAttachedToWindow() || prefs.getInt(key, 0) != id
                        || !QuickShortcuts.editable(this, true)) return;
                prefs.edit().putString(WidgetFrame.PREFIX + key, frame.encode()).apply();
            });
            controls.setOnDismissListener(d -> controls = null);
        }

        @Override protected void onDetachedFromWindow() {
            if (controls != null) controls.dismiss();
            super.onDetachedFromWindow();
        }
    }

    /** Scale the actual interactive view, never a screenshot. Android applies
     * the inverse view transform when dispatching events to the provider. */
    static final class Fit extends ViewGroup {
        final AppWidgetHostView child;
        Fit(AppWidgetHostView host) {
            super(host.getContext());
            child = host;
            addView(host);
        }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
            setMeasuredDimension(w, h);
            AppWidgetProviderInfo info = child.getAppWidgetInfo();
            float scale = 1f;
            if (info != null) {
                int limit = dp(this, 1024);
                int minW = ShelfSize.minimum(info.minWidth, info.minResizeWidth,
                        (info.resizeMode & AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0,
                        child.getPaddingLeft() + child.getPaddingRight(), limit);
                int minH = ShelfSize.minimum(info.minHeight, info.minResizeHeight,
                        (info.resizeMode & AppWidgetProviderInfo.RESIZE_VERTICAL) != 0,
                        child.getPaddingTop() + child.getPaddingBottom(), limit);
                scale = ShelfSize.scale(w, h, minW, minH);
            }
            int cw = Math.min(dp(this, 1024), Math.round(w / scale));
            int ch = Math.min(dp(this, 1024), Math.round(h / scale));
            child.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                          MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            child.setPivotX(0);
            child.setPivotY(0);
            child.setScaleX(scale);
            child.setScaleY(scale);
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            int x = Math.round((r - l - w * child.getScaleX()) * .5f);
            int y = Math.round((b - t - h * child.getScaleY()) * .5f);
            child.layout(x, y, x + w, y + h);
        }
    }

    private static final class Swipe implements View.OnTouchListener {
        private final Panel panel;
        private final float threshold;
        private float x, y;
        private boolean swiping;
        Swipe(Panel panel, View label) {
            this.panel = panel;
            threshold = Math.max(dp(label, 24), 2 * ViewConfiguration.get(label.getContext()).getScaledTouchSlop());
        }
        @Override public boolean onTouch(View view, MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                x = event.getX();
                y = event.getY();
                swiping = false;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float dx = Math.abs(event.getX() - x);
                if (dx >= threshold && dx > Math.abs(event.getY() - y) * 1.5f) {
                    swiping = true;
                    view.cancelLongPress();
                    view.setPressed(false);
                }
            } else if (action == MotionEvent.ACTION_UP && swiping) {
                float dx = event.getX() - x;
                if (Math.abs(dx) >= threshold) {
                    boolean next = (dx < 0) != (view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
                    panel.stepShelf(next ? 1 : -1);
                }
                return true;
            }
            return false;
        }
    }

    private static final class Next extends android.graphics.drawable.Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path chevron = new Path();
        Next(int ink) {
            paint.setColor(ink);
            paint.setStrokeWidth(2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            chevron.moveTo(9, 6);
            chevron.lineTo(15, 12);
            chevron.lineTo(9, 18);
        }
        @Override public int getIntrinsicWidth() { return 24; }
        @Override public int getIntrinsicHeight() { return 24; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas canvas) {
            int save = canvas.save();
            canvas.translate(getBounds().left, getBounds().top);
            canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            canvas.drawPath(chevron, paint);
            canvas.restoreToCount(save);
        }
    }

    private static final class Fold extends ImageButton {
        final boolean spanish;
        final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path arrow = new Path();
        boolean folded;
        Fold(Context c, int ink, boolean es) {
            super(c);
            spanish = es;
            stroke.setColor(ink);
            stroke.setStrokeWidth(dp(this, 2));
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            setBackgroundResource(android.R.drawable.list_selector_background);
        }
        void label(boolean value) {
            folded = value;
            String title = spanish ? (value ? "Mostrar widget" : "Contraer widget")
                    : (value ? "Show widget" : "Collapse widget");
            setContentDescription(title);
            setTooltipText(title);
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float x = getWidth() * .5f, y = getHeight() * .5f;
            float dy = dp(this, 3) * (folded ? 1 : -1);
            arrow.rewind();
            arrow.moveTo(x - dp(this, 6), y - dy);
            arrow.lineTo(x, y + dy);
            arrow.lineTo(x + dp(this, 6), y - dy);
            c.drawPath(arrow, stroke);
        }
    }
}
