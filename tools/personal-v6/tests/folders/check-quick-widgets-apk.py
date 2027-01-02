"""Check the original picker paths and the new live group in the packaged APK."""
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile


art = runpy.run_path(str(Path(__file__).with_name('check-art-apk.py')))
method, public_static = art['method'], art['public_static']


def check(picker, panel):
    name = 'DockWidgetPickerActivity.'
    method(picker, name + 'host_delegate$lambda$0', '.isPeek:', '.getSlot:',
           'QuickWidgetGroup;.hostId:', 'if-nez', '#int 1029 ', 'AppWidgetHost;.<init>:')
    method(picker, name + 'Header', 'QuickWidgetGroup;.hostId:', '.widget_button_text:', 'DockWidgets;.label:')
    method(picker, name + 'ProviderList', '.access$isPeek:', '.emptyList:', 'DockAction;.getEntries:')
    method(picker, name + 'access$isPeek', '.getSlot:', 'QuickWidgetGroup;.hostId:', 'return v0', '.isPeek:')
    method(picker, name + 'select', '.allocateAppWidgetId:', '.getProfile:', '.bindAppWidgetIdIfAllowed:',
           '.configure:', '.startActivityForResult:', '.cancelPending:')
    method(picker, name + 'configure', '.getAppWidgetInfo:', '.configure:', '.startAppWidgetConfigureActivityForResult:',
           '.complete:')
    method(picker, name + 'complete', '.getAppWidgetInfo:', '.getHost:', '.getSlot:',
           'DockWidgets;.replace:', '.pending:', '.finish:')
    method(picker, name + 'onActivityResult', '.cancelPending$default:', '.configure:', '.complete:')
    method(picker, name + 'cancelPending', '.pending:', 'DockWidgets;.release:', '.pending:')
    method(picker, 'DockWidgets.replace', '.putInt:', 'QuickWidgetGroup;.prepare:', 'DeviceBackup;.rebind:', '.apply:',
           'FolderShelf;.changed:', 'QuickWidgetGroup;.canRelease:', 'if-eqz', 'DockWidgets;.release:')
    for action in ('show', 'edit'):
        public_static(panel, 'QuickWidgets.' + action, '(Landroid/content/Context;I)V')
    public_static(panel, 'QuickWidgets.count', '(Landroid/content/Context;I)I')
    method(panel, 'QuickWidgets.editable', '.isDestroyed:', '.isFinishing:', '.canEdit$lawnchair:')
    method(panel, 'QuickWidgets.pick', '.editable:', 'QuickWidgetGroup;.id:', '.picking:',
           'DockWidgetPickerActivity$Companion;.open$lawnchair:')
    method(panel, 'QuickWidgets.render', '.stopHost:', '.removeAllViews:', '.items:',
           'QuickWidgetGroup;.hostId:', 'AppWidgetHost;.<init>:', '.info:', 'WidgetBoard;.<init>:', '.widget:', '.editor:', '.startListening:')
    method(panel, 'QuickWidgets.widget', '.createView:', 'WidgetBoard;.host:', 'FolderShelf$Fit;.<init>:', '.addView:')
    method(panel, 'WidgetBoard.<init>', 'QuickWidgetGroup;.frame:', 'WidgetGrid;.decode:', 'WidgetGrid;.arrange:')
    method(panel, 'WidgetBoard.dispatchTouchEvent', '.canEdit:', '.preview:', '.finish:')
    method(panel, 'WidgetBoard.preview', 'WidgetGrid;.drag:', '.requestLayout:')
    method(panel, 'WidgetBoard.host', '.addOnLayoutChangeListener:')
    method(panel, 'WidgetBoard.commit', '.canEdit:', 'WidgetGrid;.encode:', 'QuickWidgetGroup;.place:')
    method(panel, 'QuickWidgetGroup.place', '.items:', '.edit:', '.id:', '.apply:')
    method(panel, 'QuickWidgets.updateSize', '.getWidth:', '.getHeight:', '.SDK_INT:',
           '.updateAppWidgetSize:', '.updateAppWidgetSize:')
    method(panel, 'QuickWidgets.onActivityResumed', '.picking:', '.isShowing:', '.editable:', '.render:')
    method(panel, 'QuickWidgets.onStop', '.unregisterActivityLifecycleCallbacks:', '.cancel:',
           '.setTranslationY:', '.resetPull:', '.stopHost:')
    method(panel, 'QuickWidgets.canPull', '.editing:', '.picking:', '.isTouchExplorationEnabled:',
           '.getLocationInWindow:', 'QuickWidgets$WidgetScroll;.atTop:')
    method(panel, 'QuickWidgets$WidgetScroll.atTop', '.canScrollVertically:', 'AbsSeekBar;',
           'Button;', 'ImageButton;', '.getChildAt:', '.getScrollY:', '.atTop:')
    method(panel, 'QuickWidgets.dispatchTouchEvent', '.canPull:', 'WidgetPull;.begin:',
           'VelocityTracker;.obtain:', 'WidgetPull;.move:', 'MotionEvent;.obtain:', '.setAction:',
           'Dialog;.dispatchTouchEvent:', 'MotionEvent;.recycle:', 'WidgetPull;.distance:',
           '.setTranslationY:', '.computeCurrentVelocity:', '.getYVelocity:', 'WidgetPull;.finish:',
           '.resetPull:', '.settle:')
    method(panel, 'QuickWidgets.resetPull', 'VelocityTracker;.recycle:', 'WidgetPull;.reset:')
    method(panel, 'QuickWidgets.settle', '.areAnimatorsEnabled:', '.translationY:',
           '.setDuration:', '.withEndAction:', '.start:')
    method(panel, 'QuickWidgets.stopHost', '.stopListening:')
    method(panel, 'QuickWidgetGroup.canRelease', '.hostId:', '.id:', '.getAppWidgetIds:')
    method(panel, 'QuickWidgets$WidgetScroll.onInterceptTouchEvent', '.canScrollVertically:',
           'ScrollView;.onInterceptTouchEvent:')


if __name__ == '__main__':
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        def dump(index):
            dex = apk.extract(f'classes{index}.dex', tmp)
            return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
        panel = dump(25)
        check(dump(13), panel)
        method(panel, 'QuickShortcuts.open', 'QuickWidgets;.show:')
        method(panel, 'QuickEditor.pick', 'QuickDraft;.group:', 'QuickWidgets;.configure:')
        method(panel, 'QuickWidgets.show', 'QuickShortcuts;.logical:', 'QuickWidgets;.open:')
    print('Compact widget groups, picker, ID ownership, listener and scrolling hooks verified')
