package app.lawnchair.personal;

import android.view.View;

import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;

/** Additional flags in the existing FolderInfo.options column. */
public final class FolderLook {
    static final int ONE_UI = 0x20;
    static final int CIRCULAR = 0x40;
    private static final int DESKTOP = -100;

    private FolderLook() {}

    public static boolean large(View view) {
        if (!(view instanceof FolderIcon)) return false;
        FolderInfo info = ((FolderIcon) view).mInfo;
        return info != null && info.container == DESKTOP && info.spanX == 2
                && info.spanY == 2 && info.hasOption(ONE_UI);
    }

    static boolean circular(FolderInfo info) {
        return info != null && info.container == DESKTOP && info.hasOption(CIRCULAR);
    }
}
