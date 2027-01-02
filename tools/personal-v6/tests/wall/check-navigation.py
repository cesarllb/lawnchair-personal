"""Local Studio history tests and assembled navigation, library and preview links."""
from pathlib import Path
import os
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile

KIT = Path(__file__).resolve().parents[2]
WALL = KIT / 'wall/java/app/lawnchair/personal'


def history(tmp):
    (tmp / "MutableState.java").write_text('''package androidx.compose.runtime;
        public interface MutableState<T> { T getValue(); void setValue(T value); }''')
    (tmp / "Design.java").write_text('''package app.lawnchair.studio;
        public record Design(int value) {}''')
    (tmp / "Check.java").write_text('''package app.lawnchair.personal;
import androidx.compose.runtime.MutableState;
import app.lawnchair.studio.Design;
class Check implements MutableState<Design> {
    Design draft = new Design(0);
    StudioHistory history = new StudioHistory();
    public void setValue(Design value){draft = value;}
    public Design getValue(){return draft;}
    void display(int value) {
        draft = new Design(value);
        history.observe(draft);
    }
    void test() {
        history.attach(this);
        display(0);
        assert !history.canUndo() && !history.canRedo();
        display(1);
        history.beginDrag();
        for(int n=2;n<400;n++)display(n);
        setValue(new Design(400));
        history.endDrag();
        history.observe(draft);
        history.attach(this);
        history.move(false);
        assert draft.value()==1 && history.canRedo();
        history.move(false);
        assert draft.value()==0 && !history.canUndo();
        history.move(true);
        history.move(true);
        assert draft.value()==400 && !history.canRedo();
        history.beginDrag();
        display(130);
        display(400);
        history.endDrag();
        history.move(false);
        assert draft.value()==1;
        display(3);
        assert !history.canRedo();
        for(int n=4;n<=105;n++)display(n);
        int count=0;
        while(history.canUndo()){history.move(false); count++;}
        assert count==40 && draft.value()==65;
        Check another = new Check();
        history.attach(another);
        assert !history.canUndo() && !history.canRedo();
        System.out.println("Undo, redo, 399 changes in one gesture, cancelled drag, bounds and state isolation OK");
    }
    public static void main(String[] args) {new Check().test();}
}''')
    subprocess.run(['javac', '-d', tmp, *tmp.glob('*.java'), WALL / 'StudioHistory.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Check'], check=True)


def check(entry, app, panel):
    method = runpy.run_path(str(KIT / 'tests/folders/check-art-apk.py'))['method']
    launch = 'StudioActivity$Companion;.open:(Landroid/content/Context;)V'
    method(entry, 'HomeStyleSheetKt.showHomeStyleSheet$lambda$0$0$4$0',
           'ComposeBottomSheet;.close:', launch)
    method(entry, 'WallpaperGalleryActivity.Gallery$lambda$18$1$0$1$0$0', launch)
    method(app, 'StudioActivity$Companion.open', 'const-class v1, Lapp/lawnchair/studio/StudioActivity;',
           'Intent;.<init>:', 'Context;.startActivity:')
    method(app, 'StudioActivity.Workshop', 'StudioHistory;.attach:')
    # v5 holds the selected index only until studioTabs returns. The six
    # subsequent remember markers take a String in that same register.
    tabs = method(app, 'StudioActivity.Workshop$lambda$34$5',
                  '.getIntValue:()I', 'move-result v5', '{v10, v0, v5}', '.studioTabs:',
                  'const-string v5, "CC(remember):StudioActivity.kt#', '.endReplaceGroup:',
                  '.rememberScrollState:', '.verticalScroll$default:')
    marker = '{v7, v4, v5}, Landroidx/compose/runtime/ComposerKt;.sourceInformationMarkerStart:'
    assert tabs.count(marker) == 6
    method(app, 'StudioActivity.studioTabs', 'StudioTabs;.factory:', 'StudioTabs;.bind:', '.AndroidView:')
    method(app, 'StudioCanvasKt.StudioHero', '.StudioScreen:', '.studioToolbar:', '.endRestartGroup:')
    method(app, 'StudioCanvasKt.studioToolbar', 'StudioToolbar;.factory:', 'StudioToolbar;.bind:', '.AndroidView:')
    method(app, 'StudioActivity.Workshop$lambda$34$5$0$1$5$0', '.Workshop$lambda$4:', '#int 1 ', '.Workshop$lambda$10:')
    method(app, 'StudioControlsKt.StudioLibrary', 'StudioLibrary;.factory:', 'StudioLibrary;.bind:',
           '.AndroidView:', '.endRestartGroup:')
    method(panel, 'StudioHistory.move', '.getValue:', '.removeLast:', '.setValue:')
    method(panel, 'StudioAdjust$1.onStartTrackingTouch', 'StudioHistory;.beginDrag:')
    method(panel, 'StudioAdjust$1.onStopTrackingTouch', 'StudioHistory;.endDrag:')
    method(panel, 'StudioToolbar.update', '.observe:', '.refreshButtons:', 'FlowCollection;.nameOf:')
    method(panel, 'StudioLibrary.options', 'PersonalPopup;.actions:')
    method(panel, 'StudioLibrary.confirm', 'PersonalPopup;.confirm:')
    method(panel, 'StudioLibrary.write', 'StudioStore;.putPreset:', '.refresh:')
    method(panel, 'StudioLibrary.refresh', 'StudioStore;.presets:', '.removeAllViews:', '.append:')
    method(panel, 'StudioLibrary.share', 'StudioStore;.encode:', '.createChooser:', '.startActivity:')
    assert 'StudioStore;.decode:' in panel and 'StudioPreview;.draw:' in panel
    print('Studio launch, tab markers, preview, history, Adjust and Library verified in DEX 5/11/25')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as temp:
        history(Path(temp))
        if len(sys.argv) > 1:
            tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
            with zipfile.ZipFile(sys.argv[1]) as apk:
                def dump(n):
                    dex = apk.extract(f'classes{n}.dex', temp)
                    return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
                check(dump(5), dump(11), dump(25))
