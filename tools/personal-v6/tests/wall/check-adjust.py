"""Studio's Adjust panel, draft edits, color entry and DEX integration."""
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile


KIT = Path(__file__).resolve().parents[2]
WALL = KIT / 'wall/java/app/lawnchair/personal'


def model(tmp):
    for name, declaration in {
        'Art': 'enum Art { OFF, BOTANICAL, GLASS, CONSTELLATION, MATERIAL, FLOW, DOODLE, SPLATS, ORBIT }',
        'Motion': 'enum Motion { STATIC, INTERACTIVE, DYNAMIC }',
        'Design': '''record Design(Art getArt, int getSeed, int getColor, int getDensity, int getShape,
             int getMovement, Motion getMotion, boolean getGradient, int getOpacity) {}''',
    }.items():
        (tmp / (name + '.java')).write_text('package app.lawnchair.studio; public ' + declaration)
    (tmp / 'Test.java').write_text('''
package app.lawnchair.personal;
import app.lawnchair.studio.*;
import static app.lawnchair.personal.StudioTuning.*;
public class Test {
    public static void main(String[] args) {
        assert parse("  #e6aB42  ") == 0xffe6ab42;
        assert parse("000000") == 0xff000000 && parse("#FFFFFF") == 0xffffffff;
        for (String bad : new String[]{"#123", "12345678", "-12345", "6gaaa1", "", "#abcdef0"})
            assert parse(bad) == 0;
        for (Art art : Art.values()) {
            Design original = new Design(art, 937, COLORS[3], 10, 86, 99, Motion.DYNAMIC, false, 10);
            for (int param = 0; param < 4; param++) {
                for (int v = -1; v <= 101; v++) {
                    int n = Math.max(0, Math.min(100, v));
                    Design result = amount(original, param, v);
                    assert result.equals(new Design(art, 937, COLORS[3], param == DENSITY ? n : 10,
                            param == SIZE ? n : 86, param == MOVEMENT ? n : 99, Motion.DYNAMIC,
                            false, param == OPACITY ? n : 10));
                }
            }
            Design edited = amount(amount(amount(original, MOVEMENT, 0), SIZE, 5), OPACITY, 0);
            edited = style(edited, 0, true, Motion.STATIC);
            assert edited.equals(new Design(art, 937, 0, 10, 5, 0, Motion.STATIC, true, 0));
            assert style(edited, 0, false, Motion.DYNAMIC).getMovement() == 50;
            boolean depth = art == Art.ORBIT || art == Art.SPLATS;
            assert depth(art) == depth;
            assert defaults(edited).equals(new Design(art, 937, 0, 55, 50, 50,
                    depth ? Motion.DYNAMIC : Motion.INTERACTIVE, true, 85));
        }
        for (FlowCollection flow : FlowCollection.ALL) {
            Design d = flow.design;
            assert defaults(style(amount(d, SIZE, 0), 0, false, Motion.STATIC)).equals(d);
        }
        System.out.println("Studio adjustment ranges, modes, color, reset and 3D defaults OK");
    }
}
''')
    subprocess.run(['javac', '-d', tmp, *tmp.glob('*.java'), WALL / 'StudioTuning.java',
                    WALL / 'FlowCollection.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Test'], check=True)


def check(studio, panel):
    method = runpy.run_path(str(KIT / 'tests/folders/check-art-apk.py'))['method']
    method(studio, 'StudioControlsKt.Tune', '.startRestartGroup:', '.shouldExecute:',
           'StudioAdjust;.factory:', '.fillMaxWidth$default:', '{v1, v2, v0, v15}',
           'StudioAdjust;.bind:', '.AndroidView:', 'move-object v3, v0', '.skipToGroupEnd:',
           '.endRestartGroup:', '.updateScope:')
    method(panel, 'StudioAdjust.lambda$bind$0', '.styles:', '.clear:', '.update:', '.tracking:',
           '.pending:', '.equals:', '.render:')
    method(panel, 'StudioAdjust.render', '.OFF:', '.getMotion:', 'StudioTuning;.depth:', '.SPLATS:',
           '.getMovement:', '.getGradient:', '.getColor:', '.getDensity:', '.getShape:', '.getOpacity:')
    method(panel, 'StudioAdjust.change', '.tracking:', '.pending:', '.postOnAnimation:', '.invoke:')
    method(panel, 'StudioAdjust.flush', '.removeCallbacks:', '.invoke:')
    method(panel, 'StudioAdjust$1.onStartTrackingTouch', '.requestDisallowInterceptTouchEvent:')
    method(panel, 'StudioAdjust$1.onProgressChanged', 'if-eqz', '.accept:')
    method(panel, 'StudioAdjust$1.onStopTrackingTouch', '.requestDisallowInterceptTouchEvent:')
    method(panel, 'StudioAdjust.useColor', 'StudioTuning;.parse:', '.setError:', '.color:')
    method(panel, 'StudioAdjust.reset', 'StudioTuning;.defaults:', '.change:')
    method(panel, 'StudioTuning.depth', '.SPLATS:', '.ORBIT:')
    assert 'PersonalPopup;.confirm:' in panel[panel.index('StudioAdjust.<init>:'):panel.index('StudioTuning.amount:')]
    print('Adjust callbacks, Compose restart group and controls verified in DEX 11 and 25')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as temp:
        model(Path(temp))
        if len(sys.argv) > 1:
            tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
            with zipfile.ZipFile(sys.argv[1]) as apk:
                def dump(n):
                    dex = apk.extract(f'classes{n}.dex', temp)
                    return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
                check(dump(11), dump(25))
