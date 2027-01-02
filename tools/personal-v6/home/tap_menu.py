"""Add the per-app double tap shortcut to Lawnchair's normal popup factory list."""
from pathlib import Path
import sys

FACTORY = 'Lcom/android/launcher3/popup/SystemShortcut$Factory;'
ACTION = 'Lapp/lawnchair/personal/TapMenu;->factory(II)' + FACTORY
LAUNCHER = 'smali_classes17/app/lawnchair/LawnchairLauncher.smali'


def patch(source):
    start = source.index('.method public getSupportedShortcuts(I)Ljava/util/stream/Stream;')
    end = source.index('.end method', start)
    method = source[start:end]
    allocation = 'const/4 v3, 0x4\n\n    new-array v3, v3, [' + FACTORY
    last = 'aput-object v4, v3, v1'
    if (method.count(allocation) != 1 or method.count(last) != 1 or ACTION in method
            or 'Lapp/lawnchair/hotseat/DockEditor;->getFactory()' + FACTORY not in method):
        raise ValueError('Unexpected app shortcut factories')
    # Keep the original slots and their ordering. v4 and v5 are free after
    # storing the dock editor. Resolve resources from the installed APK.
    method = method.replace(allocation, allocation.replace('0x4', '0x5'))
    method = method.replace(last, f'''{last}

    sget v4, Lcom/android/launcher3/R$drawable;->ic_touch:I
    sget v5, Lcom/android/launcher3/R$string;->gesture_double_tap:I
    invoke-static {{v4, v5}}, {ACTION}
    move-result-object v4
    const/4 v5, 0x4
    aput-object v4, v3, v5''')
    return source[:start] + method + source[end:]


if __name__ == '__main__':
    path = Path(sys.argv[1]) / LAUNCHER
    path.write_text(patch(path.read_text()))
