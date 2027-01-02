package app.lawnchair.personal;

import android.graphics.Rect;
import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.android.launcher3.BubbleTextView;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.popup.PopupContainerWithArrow;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.FutureTask;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Slide targets adjacent to the pressed icon. The icon still owns the original event stream. */
final class HoldStrip {
    private static final int MORE = 3, GESTURES = 4, FAVORITES = 5;
    private final Launcher home;
    private final View source;
    private final WorkspaceItemInfo item;
    private final String key;
    private final FolderTheme theme;
    private final boolean es;
    private final HoldAim aim;
    private final LinearLayout row, actions;
    private final TextView hint;
    private final int capacity, height;
    private final Tile[] tiles = new Tile[6];
    private final Rect bounds = new Rect();
    private final int[] origin = new int[2];
    private final Handler main = new Handler(Looper.getMainLooper());
    private FutureTask<Void> task;
    private volatile boolean closed;

    HoldStrip(Launcher home, View source, String key, FolderTheme theme, TextView hint,
              int width, boolean above) {
        this.home = home;
        this.source = source;
        this.item = (WorkspaceItemInfo) source.getTag();
        this.key = key;
        this.theme = theme;
        this.hint = hint;
        this.es = NestedFolders.es(home);
        aim = new HoldAim(above);
        int pad = theme.dp(8);
        int available = width - 2 * pad;
        capacity = Math.max(1, Math.min(3, available / theme.dp(70) - 1));
        height = theme.dp(56) + 2 * theme.text("A", 12, theme.ink, true).getLineHeight();
        row = new LinearLayout(home);
        row.setPadding(pad, pad, pad, pad);
        actions = new LinearLayout(home);
        row.addView(actions, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f));
        // Keep More fixed even when a provider responds partway through a slide.
        Tile more = tile(MORE, es ? "Más" : "More", null);
        row.addView(more, available / (capacity + 1), MATCH_PARENT);
        TextView loading = theme.text(es ? "Buscando accesos…" : "Loading shortcuts…", 13, theme.quiet, false);
        loading.setGravity(Gravity.CENTER);
        actions.addView(loading, MATCH_PARENT, MATCH_PARENT);
        resetHint();
    }

    int height() { return height; }
    View view() { return row; }

    void start() {
        task = new FutureTask<>(() -> {
            List<HoldActions.Entry> list = HoldActions.load(home, item);
            if (!closed) main.post(() -> {
                if (!closed && current()) populate(list);
            });
            return null;
        });
        try { AsyncTask.THREAD_POOL_EXECUTOR.execute(task); }
        catch (RuntimeException busy) { populate(Collections.emptyList()); }
    }

    private boolean current() {
        return source.getTag() == item && source.isAttachedToWindow() && source.isShown()
                && source.hasWindowFocus() && source.isEnabled() && !home.isFinishing()
                && !home.isDestroyed() && !home.isWorkspaceLocked() && key.equals(AppDoubleTap.key(source));
    }

    private void populate(List<HoldActions.Entry> list) {
        actions.removeAllViews();
        boolean phone = PhoneFavorites.isDialer(home, item);
        if (phone) {
            actions.addView(tile(FAVORITES, es ? "Favoritos" : "Favorites", null),
                    new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f));
        }
        if (list.isEmpty() && !phone) {
            actions.addView(tile(GESTURES, es ? "Gestos de la app" : "App gestures", null),
                    MATCH_PARENT, MATCH_PARENT);
        } else {
            for (int i = 0; i < Math.min(capacity - (phone ? 1 : 0), list.size()); i++) {
                HoldActions.Entry entry = list.get(i);
                actions.addView(tile(i, entry.label, entry), new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f));
            }
        }
    }

    private Tile tile(int id, String label, HoldActions.Entry entry) {
        Tile tile = new Tile(id, label, entry);
        tiles[id] = tile;
        return tile;
    }

    private final class Tile extends LinearLayout {
        final TextView caption;
        final HoldActions.Entry entry;
        final LinearLayout face;
        final TextView symbol;

        Tile(int id, String name, HoldActions.Entry action) {
            super(home);
            entry = action;
            setPadding(theme.dp(2), 0, theme.dp(2), 0);
            face = new LinearLayout(home);
            face.setOrientation(VERTICAL);
            face.setGravity(Gravity.CENTER);
            face.setPadding(theme.dp(3), 0, theme.dp(3), 0);
            addView(face, MATCH_PARENT, MATCH_PARENT);
            if (action == null) {
                symbol = theme.text(id == MORE ? "•••" : id == FAVORITES ? "★" : "⚙", id == MORE ? 16 : 18, theme.ink, true);
                symbol.setGravity(Gravity.CENTER);
                face.addView(symbol, MATCH_PARENT, theme.dp(24));
            } else {
                symbol = null;
                ImageView icon = new ImageView(home);
                icon.setImageDrawable(entry.icon != null ? entry.icon : item.newIcon(home));
                face.addView(icon, theme.dp(24), theme.dp(24));
            }
            caption = theme.text(name, 12, theme.ink, true);
            caption.setGravity(Gravity.CENTER);
            caption.setPadding(0, theme.dp(3), 0, 0);
            caption.setMaxLines(2);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            face.addView(caption, MATCH_PARENT, WRAP_CONTENT);
            highlight(false);
        }

        void highlight(boolean active) {
            face.setBackground(theme.box(active ? theme.accent : theme.card, 16));
            caption.setTextColor(active ? theme.onAccent : theme.ink);
            if (symbol != null) symbol.setTextColor(active ? theme.onAccent : theme.accent);
        }
    }

    private void resetHint() {
        hint.setText(es ? "Desliza y suelta en un acceso" : "Slide to a shortcut and release");
    }

    private int hit(MotionEvent e) {
        if (closed || !row.isAttachedToWindow()) return -1;
        // getGlobalVisibleRect includes ancestor transforms, even during the reveal.
        row.getRootView().getLocationOnScreen(origin);
        for (int i = 0; i < tiles.length; i++) {
            Tile tile = tiles[i];
            if (tile == null || !tile.getGlobalVisibleRect(bounds)) continue;
            bounds.offset(origin[0], origin[1]);
            if (bounds.contains((int)e.getRawX(), (int)e.getRawY())) return i;
        }
        return -1;
    }

    boolean move(MotionEvent event, float downX, float downY, int slop) {
        int previous = aim.selected();
        if (!aim.move(event.getX() - downX, event.getY() - downY, slop, hit(event))) return false;
        int selected = aim.selected();
        if (previous != selected) {
            if (previous >= 0) tiles[previous].highlight(false);
            if (selected >= 0) {
                tiles[selected].highlight(true);
                hint.setText(tiles[selected].caption.getText());
                source.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            } else resetHint();
        }
        return true;
    }

    Runnable release(MotionEvent event) {
        int hit = hit(event);
        if (!aim.release(hit)) return null;
        HoldActions.Entry entry = tiles[hit].entry;
        Rect start = new Rect(bounds);
        return () -> {
            if (!current()) return;
            if (hit == MORE) {
                if (source instanceof BubbleTextView
                        && PopupContainerWithArrow.showForIcon((BubbleTextView)source) != null) return;
            } else if (hit == GESTURES) {
                AppDoubleTap.edit(source);
                return;
            } else if (hit == FAVORITES) {
                if (PhoneFavorites.open(source)) return;
            } else if (HoldActions.launch(home, item, entry, start)) return;
            Toast.makeText(home, es ? "Acceso no disponible" : "Shortcut unavailable",
                    Toast.LENGTH_SHORT).show();
        };
    }

    void close() {
        closed = true;
        if (task != null) task.cancel(false);
        main.removeCallbacksAndMessages(null);
    }
}
