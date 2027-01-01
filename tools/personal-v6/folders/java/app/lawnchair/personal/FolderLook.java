package app.lawnchair.personal;

import android.view.View;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Additional flags in the existing FolderInfo.options column. */
public final class FolderLook {
    static final int ONE_UI = FolderPattern.ONE_UI;
    static final int CIRCULAR = 0x40;
    private static final int DESKTOP = -100;

    private FolderLook() {}

    static int selected(FolderInfo info) {
        for (int kind : FolderPattern.CHOICES) {
            if (kind != 0 && info.hasOption(kind)) return kind;
        }
        return FolderPattern.CLASSIC;
    }

    // A pair or a custom item cannot be launched as an individual app.
    static int apps(FolderInfo info) {
        java.util.List<?> contents = info.getContents();
        for (int i = 0; i < contents.size(); ++i)
            if (!(contents.get(i) instanceof WorkspaceItemInfo)) return -1;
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

    static boolean circular(FolderInfo info) {
        return info != null && info.container == DESKTOP && info.hasOption(CIRCULAR);
    }
}
