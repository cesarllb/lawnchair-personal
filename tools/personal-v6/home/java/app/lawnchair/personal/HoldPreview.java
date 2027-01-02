package app.lawnchair.personal;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.graphics.Rect;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** The icon owns the touch. Keep the shortcut strip next to it, outside the live content. */
final class HoldPreview {
    private final ViewGroup decor;
    private final FrameLayout layer;
    private final FolderTheme theme;
    private AppWidgetHost host;
    private AppWindow app;
    private boolean closed;
    private HoldStrip strip;

    // Use a distinct picker slot in the same per-profile widget host, including its release guards.
    static String slot(String key) { return key + ":hold"; }

    static boolean enabled(View cell, String key) {
        return key != null && AppDoubleTap.enabled(cell, slot(key));
    }

    static HoldPreview show(View cell, String key) {
        if (key == null || !key.equals(AppDoubleTap.key(cell))) return null;
        Launcher home = Launcher.getLauncher(cell.getContext());
        if (home == null || home.isFinishing() || home.isDestroyed() || home.isWorkspaceLocked()) return null;
        int action = AppDoubleTap.action(cell, slot(key));
        if (action == AppDoubleTap.OFF) return null;
        HoldPreview peek = new HoldPreview(home);
        try {
            if (peek.attach(home, cell, key, action)) return peek;
        } catch (RuntimeException unavailable) {
            // A work profile, widget provider or secondary display may have gone away.
        }
        peek.hide();
        Toast.makeText(home, NestedFolders.es(home)
                ? "Vista no disponible. Revisa Gestos de la app."
                : "Preview unavailable. Check App gestures.", Toast.LENGTH_SHORT).show();
        return null;
    }

    private HoldPreview(Launcher home) {
        decor = (ViewGroup) home.getWindow().getDecorView();
        theme = new FolderTheme(home);
        layer = new FrameLayout(home);
        layer.setFocusable(false);
        layer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        layer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        layer.setBackgroundColor(0x46000000);
        layer.setClickable(true);
        layer.setMotionEventSplittingEnabled(false);
        layer.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { hide(); }
        });
    }

    private boolean attach(Launcher home, View cell, String key, int action) {
        Rect area = new Rect();
        int[] loc = new int[2];
        decor.getWindowVisibleDisplayFrame(area);
        decor.getLocationOnScreen(loc);
        area.offset(-loc[0], -loc[1]);
        if (!area.intersect(0, 0, decor.getWidth(), decor.getHeight())) return false;
        area.inset(theme.dp(12), theme.dp(12));
        if (area.width() < theme.dp(120) || area.height() < theme.dp(136)) return false;
        Rect anchor = new Rect();
        if (!cell.getGlobalVisibleRect(anchor)) return false;
        int gap = theme.dp(8);
        int above = anchor.top - gap - area.top;
        int below = area.bottom - anchor.bottom - gap;
        WorkspaceItemInfo item = (WorkspaceItemInfo) cell.getTag();
        boolean live = action == AppDoubleTap.FLOATING;
        int width = Math.min(area.width(), theme.dp(live ? 380 : 480));
        LinearLayout card = new LinearLayout(home);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setElevation(theme.dp(10));
        card.setBackground(theme.box(theme.surface, 26));
        card.setClipToOutline(true);
        if (android.os.Build.VERSION.SDK_INT >= 29) card.setForceDarkAllowed(false);
        LinearLayout header = new LinearLayout(home);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(theme.dp(14), theme.dp(10), theme.dp(14), theme.dp(10));
        ImageView icon = new ImageView(home);
        icon.setImageDrawable(item.newIcon(home));
        header.addView(icon, theme.dp(30), theme.dp(30));
        LinearLayout labels = new LinearLayout(home);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPaddingRelative(theme.dp(10), 0, 0, 0);
        TextView title = theme.text(String.valueOf(item.title), 16, theme.ink, true);
        title.setSingleLine();
        title.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(title);
        TextView hint = theme.text("", 13, theme.quiet, false);
        hint.setSingleLine();
        hint.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(hint);
        boolean onTop = above >= below;
        strip = new HoldStrip(home, cell, key, theme, hint, width, onTop);
        if (!onTop) card.addView(strip.view(), MATCH_PARENT, strip.height());
        header.addView(labels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        card.addView(header, MATCH_PARENT, WRAP_CONTENT);
        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(area.height(), View.MeasureSpec.AT_MOST));
        int top = header.getMeasuredHeight() + strip.height();
        int free = Math.max(above, below);
        // Never cover the held icon, even in landscape. If the live card won't
        // fit on either side, let Launcher3 open its ordinary shortcut menu.
        int cap = free - top;
        if (cap < theme.dp(72)) return false;
        int height;
        if (live) {
            height = Math.min(cap, Math.round(width * 1.42f));
            int widget = AppDoubleTap.action(cell, key);
            app = new AppWindow(home, item, width, height, widget);
            card.addView(app.view(), MATCH_PARENT, height);
        } else {
            AppWidgetProviderInfo provider = DockWidgets.INSTANCE.info(home, slot(key));
            if (provider == null) return false;
            AppWidgetHost owner = new AppWidgetHost(home, QuickWidgetGroup.TAP_HOST);
            boolean ours = false;
            for (int id : owner.getAppWidgetIds()) if (id == action) ours = true;
            if (!ours) return false;
            height = Math.min(cap, theme.dp(QuickWidgetGroup.heightDp(provider, theme.density, 0)));
            AppWidgetHostView widget = owner.createView(home, action, provider);
            widget.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (!closed && (r - l != or - ol || b - t != ob - ot)) QuickWidgets.updateSize(widget, theme);
            });
            card.addView(widget, MATCH_PARENT, height);
            host = owner;
            owner.startListening();
        }
        if (onTop) card.addView(strip.view(), MATCH_PARENT, strip.height());
        int total = top + height;
        int left = Math.max(area.left, Math.min(area.right - width, anchor.centerX() - width / 2));
        int y = above >= below ? anchor.top - gap - total : anchor.bottom + gap;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, total, Gravity.TOP | Gravity.LEFT);
        lp.topMargin = Math.max(area.top, Math.min(area.bottom - total, y));
        lp.leftMargin = left;
        layer.addView(card, lp);
        decor.addView(layer, MATCH_PARENT, MATCH_PARENT);
        strip.start();
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            card.setPivotY(above >= below ? total : 0);
            card.setPivotX(Math.max(0, Math.min(width, anchor.centerX() - left)));
            card.setScaleX(.94f);
            card.setScaleY(.94f);
            card.setAlpha(.45f);
            card.animate().alpha(1).scaleX(1).scaleY(1).setDuration(125).start();
        }
        return true;
    }

    boolean move(MotionEvent e, float downX, float downY, int slop) {
        return strip.move(e, downX, downY, slop);
    }

    Runnable release(MotionEvent e) { return strip.release(e); }

    void hide() {
        if (closed) return;
        closed = true;
        if (strip != null) strip.close();
        if (app != null) app.release();
        if (host != null) {
            try { host.stopListening(); } catch (RuntimeException ignored) {}
            host = null;
        }
        if (layer.getParent() == decor && layer.isAttachedToWindow()) decor.removeView(layer);
    }
}
