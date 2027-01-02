package app.lawnchair.personal;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.touch.ItemClickHandler;
import java.util.ArrayList;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** One system back step per nested level, leaving the original open folder intact. */
public final class NestedPanel extends Dialog implements View.OnAttachStateChangeListener {
    private final Launcher home;
    private final FolderIcon anchor;
    private final FolderInfo outer;
    private final ArrayList<FolderInfo> path = new ArrayList<>();
    private final ArrayList<FolderIcons> loaders = new ArrayList<>();
    private final LinearLayout contents, body;
    private final FolderTheme theme;
    private final ScrollView scroll;
    private final int width;

    NestedPanel(Launcher home, FolderIcon anchor) {
        super(home);
        this.home = home;
        this.anchor = anchor;
        outer = anchor.mInfo;
        path.add(outer);
        theme = new FolderTheme(home);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCanceledOnTouchOutside(true);
        width = Math.min(dp(360), home.getResources().getDisplayMetrics().widthPixels - dp(32));
        body = column();
        body.setPadding(dp(14), dp(16), dp(14), dp(16));
        body.setBackground(theme.box(theme.surface, 28));
        contents = column();
        scroll = new ScrollView(home);
        scroll.addView(contents);
        body.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1));
        setContentView(body);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        setOnDismissListener(d -> {
            clearIcons();
            anchor.removeOnAttachStateChangeListener(this);
        });
    }

    private int dp(int size) { return theme.dp(size); }
    private String t(String es, String en) { return NestedFolders.es(home) ? es : en; }
    private String name(FolderInfo f) { return NestedFolders.name(home, f); }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(home);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private void header(String title, String detail, boolean back) {
        LinearLayout head = new LinearLayout(home);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = column();
        names.setPadding(dp(8),0,dp(8),0);
        TextView main = theme.text(title, 22, theme.ink, true);
        main.setSingleLine();
        main.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(main);
        TextView subtitle = theme.text(detail, 14, theme.quiet, false);
        subtitle.setPadding(0,dp(3),0,0);
        subtitle.setSingleLine();
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(subtitle);
        ImageButton action = new ImageButton(home);
        action.setBackground(theme.touch(theme.card, 24));
        action.setImageDrawable(theme.symbol(back ? FolderTheme.NEXT : FolderTheme.CLOSE, theme.ink, 24));
        if (back) action.setRotation(180);
        action.setContentDescription(back ? t("Volver", "Back") : t("Cerrar", "Close"));
        action.setOnClickListener(v -> goBack());
        if (back) head.addView(action, dp(48), dp(48));
        head.addView(names, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        if (!back) head.addView(action, dp(48), dp(48));
        if (body.getChildAt(0) != scroll) body.removeViewAt(0);
        body.addView(head, 0, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        head.setPadding(0,0,0,dp(10));
        setTitle(title);
        if (isShowing()) {
            main.announceForAccessibility(title);
            scroll.scrollTo(0,0);
        } else {
            if (!valid()) return;
            show();
            getWindow().setLayout(width, WRAP_CONTENT);
            anchor.addOnAttachStateChangeListener(this);
        }
    }

    void destination(FolderIcon target, int page) {
        LinearLayout row = new LinearLayout(home);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12),dp(10),dp(12),dp(10));
        row.setBackground(theme.touch(theme.card,18));
        android.widget.ImageView image = new android.widget.ImageView(home);
        image.setImageDrawable(NestedFolders.badge(home, target.mInfo, dp(46)));
        row.addView(image,dp(46),dp(46));
        LinearLayout text = column();
        text.setPadding(dp(12),0,dp(8),0);
        text.addView(theme.text(name(target.mInfo),16,theme.ink,true));
        text.addView(theme.text(t("Página ", "Page ") + page,13,theme.quiet,false));
        row.addView(text, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        android.widget.ImageView next = new android.widget.ImageView(home);
        next.setImageDrawable(theme.symbol(FolderTheme.NEXT,theme.quiet,22));
        row.addView(next, dp(24),dp(24));
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            if (!valid() || !NestedFolders.drop(anchor, target, outer)) {
                Toast.makeText(home, t("La carpeta cambió. Vuelve a intentarlo.",
                        "Folder changed. Try again."), Toast.LENGTH_SHORT).show();
            }
            dismiss();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        lp.topMargin = dp(6);
        contents.addView(row,lp);
    }

    void choose() {
        if (contents.getChildCount() == 0) {
            TextView empty = theme.text(t("Crea otra carpeta en el escritorio para mover esta dentro.",
                    "Create another Home screen folder to move this one into."), 15, theme.ink, false);
            empty.setPadding(dp(14),dp(16),dp(14),dp(16));
            empty.setBackground(theme.box(theme.card,18));
            contents.addView(empty);
        }
        header(t("Elige una carpeta", "Choose a folder"), t("Destino de ", "Move ") + name(outer), false);
    }

    private boolean valid() {
        if (home.isDestroyed() || home.isFinishing() || anchor.mInfo != outer
                || !anchor.isAttachedToWindow() || anchor.getFolder().isDestroyed()) return false;
        if (path.size() > 1 && !anchor.getFolder().isOpen()) return false;
        for (int i = 1; i < path.size(); ++i) {
            FolderInfo p = path.get(i-1), child = path.get(i);
            if (child.container != p.id || !p.getContents().contains(child)) return false;
        }
        return true;
    }

    void open(FolderInfo child) {
        if (path.contains(child)) return;
        if (path.size() == 1) {
            Button out = theme.button(t("Sacar al inicio","Move to Home screen"), () -> {
                int n = path.size();
                if (!valid() || n < 2 || NestedFolders.extract(home, anchor, path.get(n-2), path.get(n-1))) {
                    dismiss();
                }
            });
            out.setTextColor(theme.accent);
            out.setBackground(theme.touch(theme.card, 20));
            body.addView(out, MATCH_PARENT, WRAP_CONTENT);
        }
        path.add(child);
        render();
    }

    private void render() {
        if (!valid()) { dismiss(); return; }
        clearIcons();
        contents.removeAllViews();
        FolderInfo child = path.get(path.size()-1);
        int columns = width < dp(278) ? 2 : child.getContents().size() <= 6 || width < dp(340) ? 3 : 4;
        LinearLayout row = null;
        int i = 0;
        for (ItemInfo item : child.getContents()) {
            if (i++ % columns == 0) {
                row = new LinearLayout(home);
                row.setWeightSum(columns);
                contents.addView(row,MATCH_PARENT,WRAP_CONTENT);
            }
            View tile = tile(child, item);
            row.addView(tile, new LinearLayout.LayoutParams(0, dp(96), 1));
        }
        if (i == 0) {
            contents.addView(theme.text(t("Carpeta vacía","Empty folder"),15,theme.quiet,false));
        }
        header(name(child), t("En ","In ") + name(path.get(path.size()-2)), true);
    }

    private View tile(FolderInfo child, ItemInfo item) {
        // Pair launches require the original AppPairIcon, including its two user handles.
        if (!(item instanceof WorkspaceItemInfo) && !(item instanceof FolderInfo)) {
            View pair = anchor.getFolder().getContent().createNewView(item);
            pair.setOnLongClickListener(null);
            pair.setLongClickable(false);
            pair.setAccessibilityDelegate(null);
            pair.setOnClickListener(v -> {
                if (valid() && child.getContents().contains(item)) home.getItemOnClickListener().onClick(v);
                dismiss();
            });
            return pair;
        }
        String title = item instanceof FolderInfo ? name((FolderInfo) item)
                : item.title == null ? "" : item.title.toString();
        TextView tile = theme.text(title, 13, theme.ink, false);
        tile.setSingleLine();
        tile.setEllipsize(TextUtils.TruncateAt.END);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(3), dp(10), dp(3), 0);
        tile.setCompoundDrawablePadding(dp(6));
        tile.setBackground(theme.touch(Color.TRANSPARENT, 16));
        tile.setFocusable(true);
        if (item instanceof FolderInfo) {
            FolderInfo folder = (FolderInfo) item;
            tile.setContentDescription(t("Subcarpeta, ", "Subfolder, ") + title);
            tile.setCompoundDrawablesWithIntrinsicBounds(null,
                    NestedFolders.badge(home, folder, dp(48)), null, null);
            tile.setOnClickListener(v -> open(folder));
        } else {
            WorkspaceItemInfo app = (WorkspaceItemInfo) item;
            tile.setContentDescription(item.contentDescription == null ? title : item.contentDescription);
            FolderIcons loader = new FolderIcons();
            loaders.add(loader);
            loader.bind(home, app, icon -> {
                icon.setBounds(0,0,dp(48),dp(48));
                tile.setCompoundDrawables(null, icon, null, null);
            });
            tile.setOnClickListener(v -> {
                if (valid() && child.getContents().contains(app)) {
                    dismiss();
                    ItemClickHandler.onClickAppShortcut(anchor, app, home);
                } else dismiss();
            });
        }
        return tile;
    }

    /** Native removal visits only direct children. The model already owns the
     * database operation, so update only loaded shortcut lists under that root. */
    public static void prune(FolderIcon root, java.util.function.Predicate<ItemInfo> removed) {
        if (!NestedFolders.containsFolder(root.mInfo)) return;
        java.util.ArrayDeque<FolderInfo> pending = new java.util.ArrayDeque<>();
        pending.add(root.mInfo);
        boolean changed = false;
        while (!pending.isEmpty()) {
            FolderInfo parent = pending.remove();
            java.util.Iterator<ItemInfo> it = parent.getContents().iterator();
            while (it.hasNext()) {
                ItemInfo entry = it.next();
                if (entry instanceof FolderInfo) {
                    pending.add((FolderInfo) entry);
                } else if (parent != root.mInfo && entry instanceof WorkspaceItemInfo && removed.test(entry)) {
                    it.remove();
                    changed = true;
                }
            }
        }
        if (changed) root.onItemsChanged(false);
    }

    private void clearIcons() {
        for (FolderIcons loader : loaders) loader.clear();
        loaders.clear();
    }

    private void goBack() {
        if (path.size() <= 2) dismiss();
        else {
            path.remove(path.size()-1);
            render();
        }
    }

    @Override public void onBackPressed() { goBack(); }
    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) { dismiss(); }
}
