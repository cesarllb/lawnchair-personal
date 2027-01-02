"""Launcher v6 ABI for javac and D8 only. Never package these classes."""
from pathlib import Path
import sys

def define(package, name, body, kind='class'):
    directory = Path(sys.argv[1]) / package.replace('.', '/')
    directory.mkdir(exist_ok=True, parents=True)
    file = directory / (name.split('<')[0].split()[0] + '.java')
    file.write_text(f'package {package}; public {kind} {name} {{ {body} }}\n')

base = 'com.android.launcher3'
define('app.lawnchair.util', 'LawnchairUtilsKt', '''
    public static native int resolveFolderPreviewColor(android.content.Context context);
    public static native int originalFolderAlpha(android.content.Context context);
    public static native int getCustomFolderColor(android.content.Context context);
''')
define(base + '.views', 'ActivityContext', '', 'interface')
define(base + '.views', 'BaseDragLayer extends android.view.ViewGroup', '''
    public BaseDragLayer(android.content.Context c) { super(c); }
    protected native void onLayout(boolean changed, int l, int t, int r, int b);
    public native float getDescendantRectRelativeToSelf(android.view.View view, android.graphics.Rect rect);
    public static class LayoutParams extends android.view.ViewGroup.LayoutParams {
        public LayoutParams() { super(0, 0); }
        public int x, y;
    }
''')
define(base, 'AbstractFloatingView', '''
    public static native void closeAllOpenViews(com.android.launcher3.views.ActivityContext c, boolean animate);
''')
define(base, 'Launcher extends android.app.Activity implements com.android.launcher3.views.ActivityContext', '''
    public static native Launcher getLauncher(android.content.Context c);
    public native boolean isWorkspaceLocked();
    public native com.android.launcher3.model.ModelWriter getModelWriter();
    public native Workspace getWorkspace();
''')
define(base, 'Workspace', 'public native boolean isFinishedSwitchingState();')
define(base + '.model', 'ModelWriter', '')
define(base + '.model.data', 'ItemInfo', '''
    public int spanX, spanY, container, id;
    public CharSequence title, contentDescription;
''')
define(base + '.model.data', 'FolderInfo extends ItemInfo', '''
    public native void setTitle(CharSequence title, com.android.launcher3.model.ModelWriter writer);
    public native boolean hasOption(int flag);
    public native void setOption(int flag, boolean enabled, com.android.launcher3.model.ModelWriter writer);
    public native java.util.ArrayList<ItemInfo> getContents();
''')
define(base + '.model.data', 'WorkspaceItemInfo extends ItemInfoWithIcon', '')
define(base + '.model.data', 'ItemInfoWithIcon extends ItemInfo', '''
    public native com.android.launcher3.icons.FastBitmapDrawable newIcon(android.content.Context c);
    public native com.android.launcher3.icons.cache.CacheLookupFlag getMatchingLookupFlag();
''')
define(base + '.icons.cache', 'CacheLookupFlag', '''
    public native boolean isVisuallyLessThan(CacheLookupFlag other);
''')
define(base, 'LauncherSettings', '''
    public static class Favorites {
        public static com.android.launcher3.icons.cache.CacheLookupFlag DESKTOP_ICON_FLAG;
    }
''')
define(base, 'LauncherAppState', '''
    public static native LauncherAppState getInstance(android.content.Context c);
    public native com.android.launcher3.icons.IconCache getIconCache();
''')
define(base + '.util', 'CancellableTask<T>', 'public native void cancel();')
define(base + '.icons', 'IconCache', '''
    public interface ItemInfoUpdateReceiver {
        void reapplyItemInfo(com.android.launcher3.model.data.ItemInfoWithIcon info);
    }
    public native com.android.launcher3.util.CancellableTask<?> updateIconInBackground(
        ItemInfoUpdateReceiver receiver, com.android.launcher3.model.data.ItemInfoWithIcon info,
        com.android.launcher3.icons.cache.CacheLookupFlag flag);
''')
define(base + '.icons', 'FastBitmapDrawable extends android.graphics.drawable.Drawable', '''
    public native void draw(android.graphics.Canvas canvas);
    public native void setAlpha(int alpha);
    public native void setColorFilter(android.graphics.ColorFilter color);
    public native int getOpacity();
''')
define(base + '.touch', 'ItemClickHandler', '''
    public static native void onClickAppShortcut(android.view.View source,
        com.android.launcher3.model.data.WorkspaceItemInfo item, com.android.launcher3.Launcher launcher);
''')
define(base + '.folder', 'Folder', '''
    public native boolean isOpen();
    public native boolean isDestroyed();
    public native void animateOpen();
    public native void reapplyItemInfo();
''')
define(base + '.folder', 'FolderIcon extends android.view.View', '''
    public FolderIcon(android.content.Context c) { super(c); }
    public int previewFade;
    public native void getStudioBounds(android.graphics.Rect bounds);
    public native void setIconVisible(boolean visible);
    public native boolean getIconVisible();
    public native boolean isExpandedFolder();
    public native boolean hasConfiguredVerticalIconSwipeGesture();
    public com.android.launcher3.model.data.FolderInfo mInfo;
    public native void onTitleChanged(CharSequence title);
    public native void onItemsChanged(boolean animate);
    public native Folder getFolder();
''')
define('app.lawnchair.gestures.folder', 'FolderResize', '''
    public static FolderResize INSTANCE;
    public native boolean canEdit(com.android.launcher3.Launcher launcher,
        com.android.launcher3.folder.FolderIcon icon);
    public native boolean resizeTo(com.android.launcher3.Launcher launcher,
        com.android.launcher3.folder.FolderIcon icon, int width, int height);
    public native boolean fits(com.android.launcher3.Launcher launcher,
        com.android.launcher3.folder.FolderIcon icon, int width, int height);
    public native void noSpace(com.android.launcher3.Launcher launcher);
''')

hotseat = 'app.lawnchair.hotseat'
define(hotseat, 'DockEditor', '''
    public static DockEditor INSTANCE;
    public native boolean canEdit$lawnchair(com.android.launcher3.Launcher launcher);
''')
define(hotseat, 'DockWidgets', '''
    public static DockWidgets INSTANCE;
    public native void replace(android.content.Context context, android.appwidget.AppWidgetHost host,
        String slot, int id);
    public native android.content.SharedPreferences prefs(android.content.Context context);
    public native android.appwidget.AppWidgetProviderInfo info(android.content.Context context, String key);
    public native CharSequence labelForProvider(android.content.Context context, android.appwidget.AppWidgetProviderInfo p);
''')
define(hotseat, 'DockWidgetPickerActivity', '''
    public static Companion Companion;
    public static class Companion {
        public native void open$lawnchair(android.content.Context context, String key, String provider);
    }
''')
studio = 'app.lawnchair.studio'
define(studio, 'Kind', 'public static Kind FOLDER, WIDGET;')
define(studio, 'Ornament', 'public static Ornament NONE, HALO, FLOWERS, FRAME, STARS, GEOMETRY, WAVES;')
define(studio, 'Decor', '''
    public Decor(Ornament type, int color, int intensity, int spacing, boolean animate) {}
    public native Ornament getType();
    public native int getColor();
    public native int getIntensity();
    public native int getSpacing();
    public native boolean getAnimate();
''')
define(studio, 'Target', '''
    public native android.graphics.RectF getRect();
    public native Kind getKind();
    public native int getId();
    public Target(int id, Kind kind, android.graphics.RectF rect, int color, boolean dock) {}
    public static native boolean round(android.content.Context context, boolean cover);
    public native int getColor();
''')
define(studio, 'DecorRenderer', '''
    public static DecorRenderer INSTANCE;
    public native void draw(android.graphics.Canvas canvas, Target target, Decor decor, float progress);
''')
