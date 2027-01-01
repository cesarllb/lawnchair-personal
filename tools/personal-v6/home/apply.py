"""Remove Apps list only from the Home popup and its editor. Run after dock."""
from pathlib import Path
import re
import sys


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f'Unexpected Personal v6 popup code at {old!r}')
    return text.replace(old, new)


def section(text, start, end):
    i = text.index(start)
    return text[i:text.index(end, i + len(start))]


def remove_entry(text, start, end, array, size, index):
    """Remove one array initializer and compact all later aput-object indices."""
    entry = section(text, start, end)
    if '"all_apps"' not in entry or f', {hex(index)}\n\n    aput-object' not in entry:
        raise ValueError('Unexpected Apps list position')
    text = once(text, entry, '')
    text = once(text, f'const/16 {array}, {hex(size)}\n\n    new-array {array}, {array},',
                f'const/16 {array}, {hex(size - 1)}\n\n    new-array {array}, {array},')
    pattern = rf'(const/16 (v\d+), )(0x[0-9a-f]+)(?=\n\n    aput-object v\d+, {array}, \2\n)'
    shifted = []

    def compact(match):
        current = int(match[3], 16)
        if current <= index:
            return match[0]
        shifted.append(current)
        return match[1] + hex(current - 1)

    text = re.sub(pattern, compact, text)
    if shifted != list(range(index + 1, size)):
        raise ValueError(f'Unexpected popup indices {shifted}')
    return text


def apply(root):
    popup = root / 'smali_classes5/app/lawnchair/ui/popup'
    options = popup / 'LauncherOptionsPopup.smali'
    codec = popup / 'LauncherOptionsPopupKt.smali'
    accessibility = root / 'smali_classes15/com/android/launcher3/views/AccessibilityActionsView.smali'
    s = options.read_text()

    # The default list feeds both new installs and the editor's Reset action.
    # The dock patch has already removed the separate dock_widgets shortcut.
    defaults = section(s, '.method static constructor <clinit>()V', '.end method')
    s = once(s, defaults, remove_entry(defaults, '    .line 38\n', '    .line 39\n',
                                       'v0', 14, 8))

    # Keep the public v6 Java/Kotlin calling convention, but never construct
    # the removed action, expose its editor metadata, or include it in a reset.
    menu = section(s, '.method public final getLauncherOptions(', '.end method')
    s = once(s, menu, remove_entry(menu, '    .line 144\n', '    .line 151\n',
                                   'v13', 14, 9))
    metadata = section(s, '.method public final getMetadataForOption(', '.end method')
    item = section(metadata, '    :sswitch_1\n    const-string v0, "all_apps"', '    :sswitch_2\n')
    updated = once(metadata, item, '')
    updated = once(updated, '        0x6b26e650 -> :sswitch_1\n', '')
    s = once(s, metadata, updated)

    # The legacy stock-order comparison runs after unsupported IDs were
    # filtered. Preserve the ordering and on/off state of every other entry.
    stock = section(s, '    const-string v23, "default_page"', '    move-result-object v0')
    updated = once(stock, '    const-string v17, "all_apps"\n\n', '')
    updated = re.sub(r'const-string v(1[89]|2[0-3]),',
                     lambda m: f'const-string v{int(m[1]) - 1},', updated)
    updated = once(updated, 'filled-new-array/range {v12 .. v23}',
                   'filled-new-array/range {v12 .. v22}')
    s = once(s, stock, updated)

    # Both saved identifiers now go through v6's existing supported-ID filter.
    t = codec.read_text()
    alias = section(t, '    const-string v8, "enterAllApps"', '    move-object v8, v0')
    if '->getDEFAULT_ORDER()' not in t or '"all_apps"' not in alias:
        raise ValueError('Missing popup preference filter')
    t = once(t, alias, '')
    if any(token in s + t for token in ('"all_apps"', '"enterAllApps"', '->all_apps_button_label:')):
        raise ValueError('An Apps list entry remains in the Home menu')

    # TalkBack used the popup as its action list. Advertise the existing
    # performAccessibilityAction branch independently of the long-press menu.
    a = accessibility.read_text()
    anchor = '    .local v0, "info":Landroid/view/accessibility/AccessibilityNodeInfo;'
    a = once(a, anchor, anchor + '''
    sget v4, Lcom/android/launcher3/R$string;->all_apps_button_label:I
    invoke-virtual {p0}, Landroid/view/View;->getContext()Landroid/content/Context;
    move-result-object v1
    invoke-virtual {v1, v4}, Landroid/content/Context;->getText(I)Ljava/lang/CharSequence;
    move-result-object v5
    new-instance v3, Landroid/view/accessibility/AccessibilityNodeInfo$AccessibilityAction;
    invoke-direct {v3, v4, v5}, Landroid/view/accessibility/AccessibilityNodeInfo$AccessibilityAction;-><init>(ILjava/lang/CharSequence;)V
    invoke-virtual {v0, v3}, Landroid/view/accessibility/AccessibilityNodeInfo;->addAction(Landroid/view/accessibility/AccessibilityNodeInfo$AccessibilityAction;)V
''')

    for file, text in ((options, s), (codec, t), (accessibility, a)):
        file.write_text(text)
        print('Home:', file.relative_to(root))


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
