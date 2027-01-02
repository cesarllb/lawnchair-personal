package app.lawnchair.personal;

import android.content.Context;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.widget.ImageView;
import android.widget.TextView;

import app.lawnchair.hotseat.DockEditor;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.popup.SystemShortcut;
import com.android.launcher3.views.ActivityContext;

/** A regular app popup row, kept separate from the global home double-tap gesture. */
public final class TapMenu extends SystemShortcut {
    private final View source;
    private final ItemInfo item;
    private final String key;
    private final int label;
    private final boolean favorites;

    public static SystemShortcut.Factory factory(int icon, int label) {
        return create(icon, label, false);
    }

    public static SystemShortcut.Factory phone(int icon, int label) {
        return create(icon, label, true);
    }

    private static SystemShortcut.Factory create(int icon, int label, boolean favorites) {
        return (context, item, source) -> {
            if (!(context instanceof Launcher) || !(item instanceof WorkspaceItemInfo)
                    || (item.container != -100 && item.container != -101 && item.container != -103)
                    || source == null || source.getTag() != item || !source.isAttachedToWindow()
                    || (!favorites && !DockEditor.INSTANCE.canEdit$lawnchair((Launcher) context))) return null;
            if (favorites && !PhoneFavorites.isDialer((Launcher) context, (WorkspaceItemInfo) item))
                return null;
            String key = AppDoubleTap.key(source);
            return key == null ? null : new TapMenu(icon, label, context, item, source, key, favorites);
        };
    }

    // Only change popup layout for menus that actually contain this labeled row.
    public static boolean hasGestureRow(java.util.List<?> rows) {
        for (Object row : rows) if (row instanceof TapMenu) return true;
        return false;
    }

    private TapMenu(int icon, int label, ActivityContext context, ItemInfo item,
                    View source, String key, boolean favorites) {
        super(icon, label, context, item, source, false);
        this.source = source;
        this.item = item;
        this.key = key;
        this.label = label;
        this.favorites = favorites;
    }

    @Override public void onClick(View row) {
        // The popup can outlive a rebind. Never edit a replacement icon.
        if (source.isAttachedToWindow() && source.getTag() == item
                && key.equals(AppDoubleTap.key(source))) {
            if (favorites) PhoneFavorites.open(source);
            else AppDoubleTap.edit(source);
        }
    }

    // Keep the same native action ID for existing accessibility bindings.
    private static boolean spanish(Context context) {
        return "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    private String title(Context context) {
        if (favorites) return spanish(context) ? "Favoritos" : "Favorites";
        return spanish(context) ? "Gestos de la app" : "App gestures";
    }

    @Override public void setIconAndLabelFor(View icon, TextView text) {
        super.setIconAndLabelFor(icon, text);
        text.setText(title(text.getContext()));
    }

    @Override public void setIconAndContentDescriptionFor(ImageView icon) {
        super.setIconAndContentDescriptionFor(icon);
        icon.setContentDescription(title(icon.getContext()));
    }

    @Override public AccessibilityAction createAccessibilityAction(Context context) {
        return new AccessibilityAction(label, title(context));
    }
}
