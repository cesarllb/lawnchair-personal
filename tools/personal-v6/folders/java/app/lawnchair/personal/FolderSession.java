package app.lawnchair.personal;

import app.lawnchair.gestures.folder.FolderResize;
import app.lawnchair.hotseat.DockEditor;
import app.lawnchair.studio.Decor;
import app.lawnchair.studio.Kind;
import app.lawnchair.studio.Ornament;
import app.lawnchair.studio.StudioStore;
import app.lawnchair.ui.preferences.visual.Finish;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** One draft for all pages. Only the native picker owns Android widget IDs. */
final class FolderSession {
    static final int SIZE = 0, STYLE = 1, BACKGROUND = 2, DECOR = 3, WIDGETS = 4, POPUP = 5;
    private static final int COVER = 0x10;
    private static final String AREA = "folders";
    final Launcher launcher;
    final FolderIcon icon;
    final FolderInfo info;
    final int id;
    final boolean desktop;
    final String initialName;
    private final Finish initialFinish;
    private final Decor initialDecor;

    int width, height, mode, opacity, blur;
    int pattern, popup, entrance;
    boolean contextual, continuous;
    boolean cover, all;
    Ornament ornament;
    int color, intensity, spacing;
    boolean animate;

    FolderSession(Launcher launcher, FolderIcon icon) {
        this.launcher = launcher;
        this.icon = icon;
        info = icon.mInfo;
        id = info.id;
        desktop = info.container == -100;
        initialName = info.title == null ? "" : info.title.toString();
        width = info.spanX;
        height = info.spanY;
        pattern = FolderLook.selected(info);
        cover = info.hasOption(COVER);
        popup = FolderPresentation.shape(info);
        entrance = FolderPresentation.entrance(info);
        contextual = FolderPresentation.contextual(info);
        continuous = info.hasOption(FolderPresentation.CONTINUOUS);

        initialFinish = SurfaceEffects.style(launcher, AREA);
        mode = initialFinish.getMode();
        opacity = initialFinish.getOpacity();
        blur = initialFinish.getRadius();
        initialDecor = StudioStore.INSTANCE.decor(launcher, id, Kind.FOLDER);
        ornament = initialDecor == null ? Ornament.NONE : initialDecor.getType();
        color = initialDecor == null ? 0 : initialDecor.getColor();
        intensity = initialDecor == null ? 80 : initialDecor.getIntensity();
        spacing = initialDecor == null ? 35 : initialDecor.getSpacing();
        animate = initialDecor == null || initialDecor.getAnimate();
    }

    boolean editable() {
        if (launcher.isFinishing() || launcher.isDestroyed() || launcher.isWorkspaceLocked()
                || !icon.isAttachedToWindow()
                || icon.mInfo != info || icon.getTag() != info || info.id != id) return false;
        return desktop ? FolderResize.INSTANCE.canEdit(launcher, icon)
                : info.container == -101 && DockEditor.INSTANCE.canEdit$lawnchair(launcher);
    }

    boolean available(int tab) {
        switch (tab) {
            case SIZE: return desktop;
            case POPUP:
            case STYLE:
            case BACKGROUND: return true;
            case DECOR: return id >= 0;
            case WIDGETS: return desktop && id >= 0;
            default: return false;
        }
    }

    boolean fits(int w, int h) {
        return desktop && w >= 1 && w <= 3 && h >= 1 && h <= 3 &&
                ((info.spanX == w && info.spanY == h) || FolderResize.INSTANCE.fits(launcher, icon, w, h));
    }

    boolean supports(int kind) {
        return desktop && FolderPattern.compatible(kind, width, height, FolderLook.apps(info));
    }

    int format() { return supports(pattern) ? pattern : FolderPattern.CLASSIC; }

    boolean large() { return format() == FolderPattern.ONE_UI; }

    boolean canCover() {
        return width == 1 && height == 1 && !info.getContents().isEmpty()
                && info.getContents().get(0) instanceof WorkspaceItemInfo;
    }

    Decor decoration() {
        return ornament == Ornament.NONE ? null : new Decor(ornament, color, intensity, spacing, animate);
    }

    boolean surfaceChanged() {
        return mode != initialFinish.getMode() || opacity != initialFinish.getOpacity()
                || blur != initialFinish.getRadius();
    }

    private void option(int flag, boolean enabled) {
        if (info.hasOption(flag) != enabled) info.setOption(flag, enabled, launcher.getModelWriter());
    }

    enum Result { SAVED, NO_SPACE, STALE }

    Result apply(String name) {
        if (!editable()) return Result.STALE;
        // Check occupancy again at save time, before touching anything else.
        if (desktop && (info.spanX != width || info.spanY != height)
                && !FolderResize.INSTANCE.resizeTo(launcher, icon, width, height)) {
            return Result.NO_SPACE;
        }
        if (!initialName.equals(name)) {
            info.setTitle(name, launcher.getModelWriter());
            icon.onTitleChanged(name);
            if (icon.getFolder() != null) icon.getFolder().reapplyItemInfo();
        }
        if (desktop) {
            // A smaller size or a temporarily missing app falls back to Classic.
            // Retain the choice so resizing back restores the user's layout.
            for (int kind : FolderPattern.CHOICES)
                if (kind != FolderPattern.CLASSIC) option(kind, kind == pattern);
        }
        option(COVER, cover);
        int flags = FolderPresentation.encode(popup, entrance, contextual, continuous);
        int changes = (info.options ^ flags) & FolderPresentation.MASK;
        if ((changes & ~flags) != 0) info.setOption(changes & ~flags, false, launcher.getModelWriter());
        if ((changes & flags) != 0) info.setOption(changes & flags, true, launcher.getModelWriter());
        if (id >= 0) {
            Decor next = decoration();
            if (all || (next == null ? initialDecor != null : !next.equals(initialDecor))) {
                StudioStore.INSTANCE.setDecor(launcher, id, Kind.FOLDER, next, all);
            }
        }
        if (surfaceChanged()) {
            SurfaceEffects.INSTANCE.save(launcher,
                    java.util.Collections.singletonMap(AREA, new Finish(mode, opacity, blur)));
        }
        icon.onItemsChanged(false);
        return Result.SAVED;
    }
}
