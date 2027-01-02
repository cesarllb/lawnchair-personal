"""Route compact Google-bar groups through the native dock widget picker."""
from pathlib import Path
import sys


root = Path(sys.argv[1]) / 'smali_classes13/app/lawnchair/hotseat'
picker = root / 'DockWidgetPickerActivity.smali'
store = root / 'DockWidgets.smali'
activity = 'Lapp/lawnchair/hotseat/DockWidgetPickerActivity;'
widgets = 'Lapp/lawnchair/hotseat/DockWidgets;'
group = 'Lapp/lawnchair/personal/QuickWidgetGroup;'
host = 'Landroid/appwidget/AppWidgetHost;'
prefs = 'Landroid/content/SharedPreferences;'
editor = 'Landroid/content/SharedPreferences$Editor;'
string = 'Ljava/lang/String;'
files = {file: file.read_text() for file in (picker, store)}


def edit(file, signature, old, new):
    text = files[file]
    start = text.index('.method ' + signature)
    end = text.index('.end method', start)
    if text.count(old, start, end) != 1:
        raise ValueError(f'Unexpected {file.name} {signature} around {old}')
    files[file] = text[:start] + text[start:end].replace(old, new) + text[end:]


# The dock row and Peek already have live listeners. Give each quick group
# its own host so closing the sheet cannot disconnect any of those listeners.
native = '    const/16 v2, 0x405'
edit(picker, 'static final host_delegate$lambda$0(', native, f'''    invoke-direct {{p0}}, {activity}->getSlot(){string}
    move-result-object v2
    invoke-static {{v2}}, {group}->hostId({string})I
    move-result v2
    if-nez v2, :goto_0
''' + native)

# Use the picker mode for tall providers and no search shortcuts, without
# mislabelling these groups as app swipe widgets or folder widgets.
peek = f'    invoke-direct {{p0}}, {activity}->isPeek()Z'
edit(picker, 'public static final synthetic access$isPeek(', peek, f'''    invoke-direct {{p0}}, {activity}->getSlot(){string}
    move-result-object v0
    invoke-static {{v0}}, {group}->hostId({string})I
    move-result v0
    if-eqz v0, :ordinary
    const/4 v0, 0x1
    return v0
    :ordinary
''' + peek)
edit(picker, 'private final ProviderList(', peek.replace('p0', 'v3'),
     f'    invoke-static {{v3}}, {activity}->access$isPeek({activity})Z')
label = f'    invoke-virtual {{v6, v7, v1}}, {widgets}->label({string}Z)I'
edit(picker, 'private final Header(', label, f'''    invoke-static {{v7}}, {group}->hostId({string})I
    move-result v6
    if-eqz v6, :dock_label
    sget v6, Lcom/android/launcher3/R$string;->widget_button_text:I
    goto :goto_7
    :dock_label
    sget-object v6, {widgets}->INSTANCE:{widgets}
''' + label)

# The original picker owns the permission prompt, provider configuration,
# cancellation and pending IDs. Update group metadata in its same final edit.
save = f'    invoke-interface {{v5}}, {editor}->apply()V'
edit(store, 'public final replace(', save, f'''    invoke-static {{v0, v5, p3, p4}}, {group}->prepare({prefs}{editor}{string}I)V
    invoke-static {{p1, v0, v5, p3, p4}}, Lapp/lawnchair/personal/DeviceBackup;->rebind(Landroid/content/Context;{prefs}{editor}{string}I)V
''' + save)
release = f'    invoke-virtual {{p0, p2, v1}}, {widgets}->release({host}I)V'
edit(store, 'public final replace(', release, f'''    invoke-static {{v0, p2, p3, v1}}, {group}->canRelease({prefs}{host}{string}I)Z
    move-result v2
    if-eqz v2, :cond_1
''' + release)

for file, text in files.items():
    file.write_text(text)
