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
define(base, 'Insettable', 'void setInsets(android.graphics.Rect rect);', 'interface')
define(base + '.statemanager', 'BaseState', '', 'interface')
define(base, 'LauncherState implements com.android.launcher3.statemanager.BaseState', 'public static LauncherState NORMAL;')
define(base + '.statemanager', 'StateManager', '''
    public native BaseState getState();
    public native boolean isInTransition();
''')
define(base, 'Hotseat extends android.widget.FrameLayout', 'public Hotseat(android.content.Context c) { super(c); }')
define(base + '.dragndrop', 'DragLayer extends com.android.launcher3.views.BaseDragLayer', '''
    public DragLayer(android.content.Context c) { super(c); }
''')
define(base + '.dragndrop', 'LauncherDragController', 'public native boolean isDragging();')
define(base + '.logging', 'StatsLogManager', '''
    public interface EventEnum {}
    public enum LauncherEvent implements EventEnum { IGNORE }
''')
define(base + '.views', 'OptionsPopupView', '''
    public static class OptionItem {
        public OptionItem(CharSequence label, android.graphics.drawable.Drawable icon,
                com.android.launcher3.logging.StatsLogManager.EventEnum event, android.view.View.OnLongClickListener click) {}
    }
''')
define(base, 'AbstractFloatingView', '''
    public static native AbstractFloatingView getTopOpenView(com.android.launcher3.views.ActivityContext c);
    public static native void closeAllOpenViews(com.android.launcher3.views.ActivityContext c, boolean animate);
''')
define(base, 'Launcher extends android.app.Activity implements com.android.launcher3.views.ActivityContext', '''
    public static native Launcher getLauncher(android.content.Context c);
    public native com.android.launcher3.statemanager.StateManager getStateManager();
    public native com.android.launcher3.dragndrop.DragLayer getDragLayer();
    public native com.android.launcher3.dragndrop.LauncherDragController getDragController();
    public native Hotseat getHotseat();
    public native boolean isWorkspaceLocked();
    public native com.android.launcher3.model.ModelWriter getModelWriter();
    public native Workspace getWorkspace();
    public native android.view.View.OnClickListener getItemOnClickListener();
    public native void inflateAndBindItemWithAnimation(com.android.launcher3.model.data.ItemInfo item);
''')
define(base, 'Workspace', '''
    public native boolean isFinishedSwitchingState();
    public native int getPageCount();
    public native int getNextPage();
    public native int getScreenIdForPageIndex(int page);
    public native CellLayout getScreenWithId(int screen);
    public native void removeWorkspaceItem(android.view.View item);
''')
define(base + '.celllayout', 'CellLayoutLayoutParams extends android.view.ViewGroup.MarginLayoutParams', '''
    public CellLayoutLayoutParams() { super(0, 0); }
    public int cellHSpan;
''')
define(base, 'CellLayout', '''
    public native int getCountX();
    public native float getFolderCreationRadius(int[] cell);
    public native android.view.View getChildAt(int x, int y);
    public native boolean isRegionVacant(int x, int y, int w, int h);
    public native void markCellsAsOccupiedForView(android.view.View view);
    public native void markCellsAsUnoccupiedForView(android.view.View view);
    public native void removeView(android.view.View view);
    public native ShortcutAndWidgetContainer getShortcutsAndWidgets();
    public native boolean findCellForSpan(int[] position, int width, int height);
''')
define(base, 'MultipageCellLayout extends CellLayout', '')
define(base, 'ShortcutAndWidgetContainer', '''
    public native int getChildCount();
    public native android.view.View getChildAt(int i);
''')
define(base + '.model', 'DatabaseHelper', '''
    public native android.database.sqlite.SQLiteDatabase getWritableDatabase();
    public native int generateNewItemId();
''')
define(base + '.popup', 'PopupContainerWithArrow', '''
    public static native PopupContainerWithArrow showForIcon(com.android.launcher3.BubbleTextView icon);
''')
define(base, 'BubbleTextView extends android.widget.TextView', '''
    public BubbleTextView(android.content.Context c) { super(c); }
    public native int getIconSize();
    public native void setNestedIcon(com.android.launcher3.icons.FastBitmapDrawable icon);
''')
define(base + '.folder', 'FolderPagedView', '''
    public native android.view.View createNewView(com.android.launcher3.model.data.ItemInfo item);
''')
define(base + '.model', 'ModelWriter', '''
    public native void modifyItemInDatabase(com.android.launcher3.model.data.ItemInfo item,
        int container, int screen, int col, int row, int width, int height);
    public native void notifyItemModified(com.android.launcher3.model.data.ItemInfo item);
''')
define(base + '.model.data', 'ItemInfo', '''
    public int spanX, spanY, container, id, screenId, cellX, cellY, rank;
    public int itemType;
    public android.os.UserHandle user;
    public native android.content.ComponentName getTargetComponent();
    public native boolean isDisabled();
    public CharSequence title, contentDescription;
''')
define(base + '.model.data', 'FolderInfo extends ItemInfo', '''
    public int options;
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
    public FastBitmapDrawable(android.graphics.Bitmap bitmap) {}
    public native void draw(android.graphics.Canvas canvas);
    public native void setAlpha(int alpha);
    public native void setColorFilter(android.graphics.ColorFilter color);
    public native int getOpacity();
''')
define(base + '.touch', 'ItemClickHandler', '''
    public static native void onClickAppShortcut(android.view.View source,
        com.android.launcher3.model.data.WorkspaceItemInfo item, com.android.launcher3.Launcher launcher);
''')
define(base + '.folder', 'Folder extends android.view.View', '''
    public Folder(android.content.Context c) { super(c); }
    public native FolderPagedView getContent();
    public native FolderIcon getFolderIcon();
    public native void removeFolderContent(boolean animate, com.android.launcher3.model.data.ItemInfo... items);
    public native boolean isOpen();
    public native boolean isDestroyed();
    public native void animateOpen();
    public native void openStandard();
    public native void reapplyItemInfo();
''')
define(base + '.folder', 'FolderIcon extends android.view.View', '''
    public FolderIcon(android.content.Context c) { super(c); }
    public int previewFade;
    public native com.android.launcher3.BubbleTextView getFolderName();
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
    public native boolean getInDock();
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
define(base + '.popup', 'SystemShortcut implements android.view.View.OnClickListener', '''
    public SystemShortcut(int icon, int label, com.android.launcher3.views.ActivityContext context, com.android.launcher3.model.data.ItemInfo item, android.view.View source, boolean collapse) {}
    public native void onClick(android.view.View v);
    public native void setIconAndLabelFor(android.view.View icon, android.widget.TextView label);
    public native void setIconAndContentDescriptionFor(android.widget.ImageView view);
    public native android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction createAccessibilityAction(android.content.Context context);
    public interface Factory {
        SystemShortcut getShortcut(com.android.launcher3.views.ActivityContext context, com.android.launcher3.model.data.ItemInfo item, android.view.View original);
    }
''')

define('app.lawnchair.peek', 'PeekWidgets', '''
public static PeekWidgets INSTANCE;
public native boolean hasSwipeWidget(android.view.View view);
public static native void configureIcon(com.android.launcher3.Launcher home,
    com.android.launcher3.model.data.WorkspaceItemInfo info);
''')
define(base + '.util', 'ViewCache', '''
    public native boolean warmFolderIcon(int id, android.content.Context context, int expected);
''')
