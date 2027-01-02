"""Exercise the stack result state machine, then check it is wired into the actual APK."""
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

tests = Path(__file__).resolve().parent
source = tests.parents[1] / 'home/java/app/lawnchair/personal/StackFlow.java'
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(['javac', '-d', tmp, source, tests / 'StackFlowTest.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.StackFlowTest'], check=True)
    if len(sys.argv) == 1:
        sys.exit(0)
    with zipfile.ZipFile(sys.argv[1]) as apk:
        def dex(index):
            path = apk.extract(f'classes{index}.dex', tmp)
            return subprocess.check_output(['dexdump', '-d', path], encoding='utf-8', errors='replace')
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

    check('add', '.allocateAppWidgetId:', 'android.appwidget.action.APPWIDGET_PICK',
          '.queryIntentActivities:', 'com.android.launcher3.QuickstepWidgetPickerActivity',
          '.startActivityForResult:')
    check('onActivityResult', '.result:', '.bind:', '.verify:', '.discard:')
    check('bind', '.bindAppWidgetIdIfAllowed:', 'android.appwidget.action.APPWIDGET_BIND')
    check('verify', '.append:', '.save$lawnchair:', '.added:', '.startAppWidgetConfigureActivityForResult:')
    check('discard', '.clear:', '.members:', '.release:')
    check('onSaveInstanceState', '"stage"', '"id"')
    check('undo', '.save$lawnchair:')
    for cls in ('StackDrag', 'StackFlow', 'StackPanel'):
        assert 'Lapp/lawnchair/personal/' + cls + ';' in code
    print('Stack activity, bind/configure flow, save, undo and drag present in APK')
