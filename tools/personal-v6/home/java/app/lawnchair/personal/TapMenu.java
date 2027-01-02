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

    public static SystemShortcut.Factory factory(int icon, int label) {
        return (context, item, source) -> {
            if (!(context instanceof Launcher) || !(item instanceof WorkspaceItemInfo)
                    || (item.container != -100 && item.container != -101)
                    || source == null || source.getTag() != item || !source.isAttachedToWindow()
                    || !DockEditor.INSTANCE.canEdit$lawnchair((Launcher) context)) return null;
            String key = AppDoubleTap.key(source);
            return key == null ? null : new TapMenu(icon, label, context, item, source, key);
        };
    }

    private TapMenu(int icon, int label, ActivityContext context, ItemInfo item,
                    View source, String key) {
        super(icon, label, context, item, source, false);
        this.source = source;
        this.item = item;
        this.key = key;
        this.label = label;
    }

    @Override public void onClick(View row) {
        // The popup can outlive a rebind. Never edit a replacement icon.
        if (source.isAttachedToWindow() && source.getTag() == item
                && key.equals(AppDoubleTap.key(source))) AppDoubleTap.edit(source);
    }

    // Personal ships this label for es-ES only. Cover the other Spanish locales
    // in icon-only, text and accessibility variants, keeping native translations elsewhere.
    private static boolean spanish(Context context) {
        return "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    @Override public void setIconAndLabelFor(View icon, TextView text) {
        super.setIconAndLabelFor(icon, text);
        if (spanish(text.getContext())) text.setText("Doble toque");
    }

    @Override public void setIconAndContentDescriptionFor(ImageView icon) {
        super.setIconAndContentDescriptionFor(icon);
        if (spanish(icon.getContext())) icon.setContentDescription("Doble toque");
    }

    @Override public AccessibilityAction createAccessibilityAction(Context context) {
        return spanish(context) ? new AccessibilityAction(label, "Doble toque")
                : super.createAccessibilityAction(context);
    }
}
