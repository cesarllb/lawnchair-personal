"""Launcher v6 ABI for javac and D8 only. Never package these classes."""
from pathlib import Path
import sys

def define(package, name, body, kind='class'):
    directory = Path(sys.argv[1]) / package.replace('.', '/')
    directory.mkdir(exist_ok=True, parents=True)
    file = directory / (name.split('<')[0].split()[0] + '.java')
    file.write_text(f'package {package}; public {kind} {name} {{ {body} }}\n')

base = 'com.android.launcher3'
define(base, 'Launcher extends android.app.Activity', '''
    public static native Launcher getLauncher(android.content.Context c);
    public native com.android.launcher3.model.ModelWriter getModelWriter();
    public native Workspace getWorkspace();
''')
define(base, 'Workspace', 'public native boolean isFinishedSwitchingState();')
define(base + '.model', 'ModelWriter', '')
define(base + '.model.data', 'ItemInfo', '''
    public int spanX, spanY, container;
    public CharSequence title, contentDescription;
''')
define(base + '.model.data', 'FolderInfo extends ItemInfo', '''
    public native boolean hasOption(int flag);
    public native void setOption(int flag, boolean enabled, com.android.launcher3.model.ModelWriter writer);
    public native java.util.ArrayList<ItemInfo> getContents();
''')
define(base + '.model.data', 'WorkspaceItemInfo extends ItemInfo', '''
    public native com.android.launcher3.icons.FastBitmapDrawable newIcon(android.content.Context c);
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
''')
define(base + '.folder', 'FolderIcon extends android.view.View', '''
    public FolderIcon(android.content.Context c) { super(c); }
    public com.android.launcher3.model.data.FolderInfo mInfo;
    public native void onItemsChanged(boolean animate);
    public native Folder getFolder();
''')
define('app.lawnchair.gestures.folder', 'FolderResize', '''
    public static FolderResize INSTANCE;
    public native boolean canEdit(com.android.launcher3.Launcher launcher,
        com.android.launcher3.folder.FolderIcon icon);
    public native boolean resizeSquare(com.android.launcher3.Launcher launcher,
        com.android.launcher3.folder.FolderIcon icon, int side);
    public native void noSpace(com.android.launcher3.Launcher launcher);
''')
