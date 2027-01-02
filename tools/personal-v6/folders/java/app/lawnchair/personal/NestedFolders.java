package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.Toast;
import app.lawnchair.gestures.folder.FolderResize;
import app.lawnchair.hotseat.DockEditor;
import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.BubbleTextView;
import com.android.launcher3.CellLayout;
import com.android.launcher3.Launcher;
import com.android.launcher3.ShortcutAndWidgetContainer;
import com.android.launcher3.Workspace;
import com.android.launcher3.folder.Folder;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.icons.FastBitmapDrawable;
import com.android.launcher3.model.ModelWriter;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Moves are changes of container on the original model item. Its children, app pair
 * ids, shortcuts, decor and widget allocations stay attached to that same id. */
public final class NestedFolders implements View.OnLongClickListener {
    private static final int HOME = -100;
    private final Launcher launcher;
    private final FolderIcon source;

    public NestedFolders(Launcher launcher, FolderIcon source) {
        this.launcher = launcher;
        this.source = source;
    }

    static boolean es(Context c) {
        return "es".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    public static String label(Context c) {
        return es(c) ? "Mover a otra carpeta" : "Move to another folder";
    }

    static String name(Context c, FolderInfo folder) {
        String text = folder.title == null ? "" : folder.title.toString().trim();
        return text.isEmpty() ? (es(c) ? "Carpeta" : "Folder") : text;
    }

    public static boolean containsFolder(ItemInfo info) {
        if (info instanceof FolderInfo) {
            for (ItemInfo entry : ((FolderInfo) info).getContents()) {
                if (entry instanceof FolderInfo) return true;
            }
        }
        return false;
    }

    private static boolean live(Launcher home, FolderIcon icon) {
        return home != null && !home.isDestroyed() && !home.isFinishing() && !home.isWorkspaceLocked()
                && icon != null && icon.isAttachedToWindow() && icon.mInfo != null
                && icon.getTag() == icon.mInfo && icon.getFolder() != null
                && !icon.getFolder().isDestroyed() && icon.mInfo.id >= 0;
    }

    // Hot path while hovering. Check the whole subtree only when committing.
    public static boolean hover(FolderIcon target, ItemInfo item) {
        return item instanceof FolderInfo && item.id >= 0 && item.container == HOME
                && target.mInfo != null && target.mInfo.id >= 0 && target.mInfo.id != item.id
                && target.mInfo.container == HOME && target.getFolder() != null
                && !target.getFolder().isOpen() && !target.getFolder().isDestroyed();
    }

    public static boolean drop(View cell, FolderIcon target, ItemInfo dragged) {
        if (!(cell instanceof FolderIcon) || !hover(target, dragged)) return false;
        FolderIcon source = (FolderIcon) cell;
        Launcher home = Launcher.getLauncher(target.getContext());
        if (!live(home, source) || !live(home, target) || source.mInfo.id != dragged.id
                || source.getFolder().isOpen() || Launcher.getLauncher(source.getContext()) != home
                || !FolderResize.INSTANCE.canEdit(home, source)
                || !FolderResize.INSTANCE.canEdit(home, target)) return false;
        FolderInfo child = source.mInfo, parent = target.mInfo;
        if (!NestedModel.canNest(child, parent) || parent.getContents().contains(child)) return false;
        ModelWriter writer = home.getModelWriter();
        // Free the full occupied rectangle before changing the span to one cell.
        home.getWorkspace().removeWorkspaceItem(source);
        child.rank = parent.getContents().size();
        parent.getContents().add(child);
        writer.modifyItemInDatabase(child, parent.id, 0, child.rank, 0, 1, 1);
        writer.notifyItemModified(parent);
        target.getFolder().reapplyItemInfo();
        target.onItemsChanged(false);
        String message = name(home, child) + (es(home) ? " se movió a " : " moved to ") + name(home, parent);
        Toast.makeText(home, message, Toast.LENGTH_SHORT).show();
        return true;
    }

    @Override public boolean onLongClick(View ignored) {
        if (!live(launcher, source) || !FolderResize.INSTANCE.canEdit(launcher, source)) return true;
        AbstractFloatingView.closeAllOpenViews(launcher, false);
        NestedPanel panel = new NestedPanel(launcher, source);
        Workspace workspace = launcher.getWorkspace();
        for (int i = 0; i < workspace.getPageCount(); ++i) {
            int screen = workspace.getScreenIdForPageIndex(i);
            if (screen < 0) continue;
            CellLayout page = workspace.getScreenWithId(screen);
            if (page == null) continue;
            ShortcutAndWidgetContainer cells = page.getShortcutsAndWidgets();
            for (int j = 0; j < cells.getChildCount(); ++j) {
                View view = cells.getChildAt(j);
                if (view instanceof FolderIcon && hover((FolderIcon) view, source.mInfo)) {
                    panel.destination((FolderIcon) view, i + 1);
                }
            }
        }
        panel.choose();
        return true;
    }

    /** A full workspace or stale dialog must never detach an item. Check every
     * predicate, including parent membership, before the first mutation. */
    static boolean extract(Launcher home, FolderIcon root, FolderInfo parent, FolderInfo child) {
        if (!live(home, root) || child.container != parent.id || !parent.getContents().contains(child)
                || (root.mInfo.container == HOME ? !FolderResize.INSTANCE.canEdit(home, root)
                : root.mInfo.container != -101 || !DockEditor.INSTANCE.canEdit$lawnchair(home))) return false;
        Workspace workspace = home.getWorkspace();
        int count = workspace.getPageCount();
        int[] xy = new int[2];
        for (int n = 0; n < count; n++) {
            int index = (workspace.getNextPage() + n) % count;
            int screen = workspace.getScreenIdForPageIndex(index);
            if (screen < 0) continue;
            CellLayout page = workspace.getScreenWithId(screen);
            if (page == null || !page.findCellForSpan(xy, 1, 1)) continue;
            ModelWriter writer = home.getModelWriter();
            child.rank = 0;
            writer.modifyItemInDatabase(child, HOME, screen, xy[0], xy[1], 1, 1);
            if (root.mInfo == parent) {
                // Let the open folder remove its bound cell and rearrange its pages.
                root.getFolder().removeFolderContent(false, child);
            } else {
                parent.getContents().remove(child);
                writer.notifyItemModified(parent);
                root.onItemsChanged(false);
            }
            AbstractFloatingView.closeAllOpenViews(home, false);
            home.inflateAndBindItemWithAnimation(child);
            return true;
        }
        FolderResize.INSTANCE.noSpace(home);
        return false;
    }

    /** Use an ordinary folder cell for both native label and icon animations. */
    public static void bind(BubbleTextView cell, Folder parent, FolderInfo child) {
        Context c = cell.getContext();
        String title = name(c, child);
        cell.setTag(child);
        cell.setText(title);
        cell.setContentDescription((es(c) ? "Subcarpeta, " : "Subfolder, ") + title);
        cell.setNestedIcon(badge(c, child, cell.getIconSize()));
        // Don't offer the launcher's flat remove/move actions for this cell.
        cell.setAccessibilityDelegate(null);
        cell.setOnClickListener(v -> {
            FolderIcon root = parent.getFolderIcon();
            Launcher home;
            try {
                home = Launcher.getLauncher(c);
            } catch (IllegalArgumentException | ClassCastException secondarySurface) {
                Toast.makeText(c, es(c) ? "Abre la carpeta en el escritorio" :
                        "Open this folder on the Home screen", Toast.LENGTH_SHORT).show();
                return;
            }
            if (live(home, root) && parent.isOpen() && root.mInfo.getContents().contains(child)) {
                new NestedPanel(home, root).open(child);
            }
        });
        cell.setOnLongClickListener(v -> v.performClick());
    }

    /** Render once when binding a preview. No recursive rasterization or icon I/O. */
    public static FastBitmapDrawable badge(Context context, FolderInfo folder, int requested) {
        int size = Math.max(1, Math.min(256, requested));
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(size / 100f, size / 100f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xff9680d7);
        c.drawRoundRect(4, 8, 48, 46, 11, 11, p);
        c.drawRoundRect(4, 18, 96, 91, 16, 16, p);
        p.setColor(0xffd9ceff);
        c.drawRoundRect(4, 25, 96, 92, 16, 16, p);
        int index = 0;
        for (ItemInfo item : folder.getContents()) {
            int x = 23 + (index % 2) * 30, y = 32 + (index / 2) * 28;
            Drawable icon = item instanceof WorkspaceItemInfo
                    ? ((WorkspaceItemInfo) item).newIcon(context) : null;
            if (icon != null) {
                icon.setBounds(x, y, x + 25, y + 25);
                icon.draw(c);
            } else {
                p.setColor(0xff6d53ae);
                c.drawRoundRect(x, y + 4, x + 25, y + 23, 5, 5, p);
            }
            if (++index == 4) break;
        }
        return new FastBitmapDrawable(b);
    }
}
