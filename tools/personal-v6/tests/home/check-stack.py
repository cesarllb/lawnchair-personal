"""Exercise the stack result state machine, then check it is wired into the actual APK."""
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

tests = Path(__file__).resolve().parent
source = tests.parents[1] / 'home/java/app/lawnchair/personal/StackFlow.java'
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(['javac', '-d', tmp, source, source.with_name('StackChoices.java'),
                    tests / 'StackFlowTest.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.StackFlowTest'], check=True)
    if len(sys.argv) == 1:
        sys.exit(0)
    with zipfile.ZipFile(sys.argv[1]) as apk:
        for name in apk.namelist():
            if name.startswith('classes') and name.endswith('.dex'):
                assert b'android.appwidget.action.APPWIDGET_PICK' not in apk.read(name), name

        def dex(index):
            path = apk.extract(f'classes{index}.dex', tmp)
            return subprocess.check_output(['dexdump', '-d', path], encoding='utf-8', errors='replace')
        picker = dex(7)
        start = picker.index('com.android.launcher3.QuickstepWidgetPickerActivity.lambda$refreshAndBindWidgets$5:(')
        method = picker[start:picker.index('      catches ', start)]
        assert (method.index('.bindWidgets:') < method.index('.openWidgetsSheet:')
                < method.index('"stack_picker"') < method.index('.getBooleanExtra:')
                < method.index('if-eqz') < method.index('return-void')
                < method.index('Lcom/android/launcher3/model/WidgetPredictionsRequester;'))
        del picker
        entry = dex(12)
        code = dex(25)
    assert 'WidgetStackActivity$Picker' not in entry
    start = entry.index('app.lawnchair.stack.WidgetStackActivity.<init>:(')
    assert 'Lapp/lawnchair/personal/StackEditor;.<init>' in entry[start:start+700]

    def check(name, *links):
        start = code.index('app.lawnchair.personal.StackEditor.' + name + ':(')
        body = code[start:code.index('      catches ', start)]
        for link in links:
            assert link in body, (name, link)

    check('add', '.allocateAppWidgetId:', 'com.android.launcher3.QuickstepWidgetPickerActivity',
          '"stack_picker"', '.startActivityForResult:', '.chooseLocal:')
    check('chooseLocal', 'StackPicker;.show:')
    check('onActivityResult', 'android.intent.extra.COMPONENT_NAME', 'android.intent.extra.USER',
          'is_pending_widget_drag', '.handleResult:')
    check('handleResult', '.result:', '.bind:', '.verify:', '.discard:')
    check('bind', '.bindAppWidgetIdIfAllowed:', 'android.appwidget.action.APPWIDGET_BIND')
    check('verify', '.append:', '.save$lawnchair:', '.added:', '.startAppWidgetConfigureActivityForResult:')
    check('discard', '.clear:', '.members:', '.release:')
    check('onSaveInstanceState', '"stage"', '"id"')
    check('undo', '.save$lawnchair:')
    for cls in ('StackDrag', 'StackFlow', 'StackPanel', 'StackPicker', 'StackChoices'):
        assert 'Lapp/lawnchair/personal/' + cls + ';' in code
    print('Launcher picker, prediction guard, searchable fallback, bind/configure, save, undo and drag present in APK')
