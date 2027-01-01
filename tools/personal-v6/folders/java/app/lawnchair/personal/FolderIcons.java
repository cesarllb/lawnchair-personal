package app.lawnchair.personal;

import android.content.Context;
import android.graphics.drawable.Drawable;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherSettings;
import com.android.launcher3.icons.cache.CacheLookupFlag;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.util.CancellableTask;
import java.util.function.Consumer;

/** One reusable slot. Both the immediate drawable and the cache callback run on the UI thread. */
final class FolderIcons {
    private CancellableTask<?> pending;
    private int generation;

    void bind(Context context, WorkspaceItemInfo item, Consumer<Drawable> show) {
        clear();
        int token = generation;
        CacheLookupFlag expected = LauncherSettings.Favorites.DESKTOP_ICON_FLAG;
        boolean upgrade = item.getMatchingLookupFlag().isVisuallyLessThan(expected);
        show.accept(item.newIcon(context));
        if (!upgrade || token != generation) return;

        // Use the original item, including its user and shortcut identity, just like
        // PreviewItemManager. A slot may have rotated away and back before delivery.
        pending = LauncherAppState.getInstance(context).getIconCache().updateIconInBackground(
                updated -> {
                    if (generation != token || updated != item) return;
                    pending = null;
                    show.accept(item.newIcon(context));
                }, item, expected);
    }

    void clear() {
        generation++;
        if (pending != null) {
            pending.cancel();
            pending = null;
        }
    }
}
