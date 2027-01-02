package app.lawnchair.personal;

import android.view.View;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Additional flags in the existing FolderInfo.options column. */
public final class FolderLook {
    static final int ONE_UI = FolderPattern.ONE_UI;
    private static final int DESKTOP = -100;

    private FolderLook() {}

    static int selected(FolderInfo info) {
        // Older builds stored a popup preference in the Radial bit alongside a
        // separate desktop style. Preserve that style until the next edit.
        for (int kind : FolderPattern.CHOICES) {
            if (kind != 0 && kind != FolderPattern.RADIAL && info.hasOption(kind)) return kind;
        }
        return info.hasOption(FolderPattern.RADIAL) ? FolderPattern.RADIAL : FolderPattern.CLASSIC;
    }

    // A pair or a custom item cannot be launched as an individual app.
    static int apps(FolderInfo info) {
        java.util.List<?> contents = info.getContents();
        for (int i = 0; i < contents.size(); ++i) {
            Object item = contents.get(i);
            if (!(item instanceof WorkspaceItemInfo) && !(item instanceof FolderInfo)) return -1;
        }
        return contents.size();
    }

    static int format(FolderInfo info) {
        if (info == null || info.container != DESKTOP) return FolderPattern.CLASSIC;
        int kind = selected(info);
        int count = kind == 0 || kind == ONE_UI ? 0 : apps(info);
        return FolderPattern.compatible(kind, info.spanX, info.spanY, count) ? kind : FolderPattern.CLASSIC;
    }

    public static boolean large(View view) {
        return view instanceof FolderIcon && format(((FolderIcon) view).mInfo) != FolderPattern.CLASSIC;
    }
}
