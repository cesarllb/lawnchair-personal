"""Add the per-app double tap shortcut to Lawnchair's normal popup factory list."""
from pathlib import Path
import sys

FACTORY = 'Lcom/android/launcher3/popup/SystemShortcut$Factory;'
ACTION = 'Lapp/lawnchair/personal/TapMenu;->factory(II)' + FACTORY
PHONE = 'Lapp/lawnchair/personal/TapMenu;->phone(II)' + FACTORY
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
    method = method.replace(allocation, allocation.replace('0x4', '0x6'))
    method = method.replace(last, f'''{last}

    sget v4, Lcom/android/launcher3/R$drawable;->ic_touch:I
    sget v5, Lcom/android/launcher3/R$string;->gesture_double_tap:I
    invoke-static {{v4, v5}}, {ACTION}
    move-result-object v4
    const/4 v5, 0x4
    aput-object v4, v3, v5

    sget v4, Lcom/android/launcher3/R$drawable;->ic_phone:I
    sget v5, Lcom/android/launcher3/R$string;->all_apps_search_result_contacts_from_device:I
    invoke-static {{v4, v5}}, {PHONE}
    move-result-object v4
    const/4 v5, 0x5
    aput-object v4, v3, v5''')
    return source[:start] + method + source[end:]


PEEK = 'smali_classes14/app/lawnchair/peek/PeekWidgets.smali'
POPUP = 'smali_classes7/com/android/launcher3/popup/PopupContainerWithArrow.smali'


def edit_method(source, signature, before, after):
    start = source.index('.method ' + signature)
    end = source.index('.end method', start)
    method = source[start:end]
    if method.count(before) != 1 or after in method:
        raise ValueError(f'Unexpected gesture hook in {signature}')
    return source[:start] + method.replace(before, after) + source[end:]


def swipe(source):
    # Keep the stored item-ID guard. Suggestions have no stable ID for swipe widgets.
    for signature, container, limit, target in (
            ('public static final configureIcon(', 'v0', 'v1', ':cond_1'),
            ('public final hasSwipeWidget(', 'v2', 'v3', ':cond_2')):
        desktop = f'const/16 {limit}, -0x64'
        reject = f'if-ne {container}, {limit}, {target}'
        source = edit_method(source, signature, desktop + '\n\n    ' + reject,
                             f'''{desktop}
    if-eq {container}, {limit}, :gesture_icon
    const/16 {limit}, -0x65
    {reject}
    :gesture_icon''')
    return source


def popup(source):
    # Legacy overflow collapses every non-widget row to an unlabeled icon. Use
    # Lawnchair's existing height-aware layout that respects isCollapsible.
    feature = ('invoke-static {}, Lcom/android/launcher3/Flags;->enableLongPressRemoveShortcut()Z'
               '\n\n    move-result v0')
    return edit_method(source, 'private addAllShortcuts(ILjava/util/List;)V', feature, f'''{feature}
    if-nez v0, :gesture_rows_ready
    invoke-static {{p2}}, Lapp/lawnchair/personal/TapMenu;->hasGestureRow(Ljava/util/List;)Z
    move-result v0
    :gesture_rows_ready''')


if __name__ == '__main__':
    for name, transform in ((LAUNCHER, patch), (PEEK, swipe), (POPUP, popup)):
        path = Path(sys.argv[1]) / name
        path.write_text(transform(path.read_text()))
