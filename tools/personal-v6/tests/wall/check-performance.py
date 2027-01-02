"""Exercise real wallpaper cadence and draw paths on a JVM; optional patched StudioLayer path."""
from pathlib import Path
import os
import runpy
import subprocess
import sys

here = Path(__file__).resolve().parent
kit = here.parent.parent
if len(sys.argv) == 2:
    path = Path(sys.argv[1])
    if path.is_dir():
        path /= 'smali_classes11/app/lawnchair/studio/StudioLayer.smali'
    text = path.read_text()

    def method(name):
        return text.split('.method ' + name, 1)[1].split('.end method', 1)[0]

    touch = method('public final touch(')
    assert 'StudioFrames;->press(' in touch and '->canAnimate()Z' in touch
    assert '->interactiveStart:' not in method('public onPreDraw()Z')
    assert touch.count('->interactiveStart:') == 1 and '->inTransition()Z' in touch
    gate = method('private final canAnimate()Z')
    for call in ['->hasWindowFocus()', '->getWindowVisibility()', '->isInState(',
                 '->areAnimatorsEnabled()', 'StudioFrames;->visible(']:
        assert call in gate, call
    draw = method('public final draw(')
    assert 'StudioFrames;->sample(' in draw and 'LiveBackdrop$Frame;)V' in draw
    assert 'SplatRenderer;->sensors(' in draw and 'DecorRenderer;->draw(' in draw
    assert 'StudioFrames;->post(' in method('private final schedule()V')
    assert 'SplatRenderer;->stop()' in method('static final tick$lambda$0(')
    for name in ['private final stop()V', 'public final refresh$lawnchair()V']:
        assert 'StudioFrames;->reset()' in method(name)
    print('PASS one gesture source, lifecycle, draw and decoration hooks')

# Run the baseline checks too. Reuse their temporary, independent JVM doubles
# (the baseline temporarily removes RenderNode at runtime for pre-29 checks).
cwd = Path.cwd()
try:
    fixture = runpy.run_path(str(kit / 'tests/test.py'))
    make = fixture['make']
    make('android.os.SystemClock', 'public static long now; public static long uptimeMillis(){return now;}')
    make('android.os.PowerManager', '''
        public boolean interactive=true,save;
        public boolean isInteractive(){return interactive;}
        public boolean isPowerSaveMode(){return save;}''')
    make('android.view.MotionEvent', '''
        public static final int ACTION_DOWN=0;
        private final long time;
        private final int action;
        public MotionEvent(long t,int a){time=t;action=a;}
        public long getDownTime(){return time;}
        public int getActionMasked(){return action;}''')
    make('app.lawnchair.personal.SplatRenderer', '''
        public static boolean moving;
        public static boolean isPanning(){return moving;}''')
    def extend(name, members):
        file = Path('stubs', name.replace('.', '/') + '.java')
        source = file.read_text()
        file.write_text(source[:source.rindex('}')] + members + '\n}\n')

    extend('app.lawnchair.studio.Art', 'public static final Art SPLATS=new Art(), ORBIT=new Art();')
    extend('android.view.View', '''
        public boolean shown=true,attached=true;
        public float alpha=1f;
        public boolean isShown(){return shown;}
        public boolean isAttachedToWindow(){return attached;}
        public float getAlpha(){return alpha;}
        public long delay=-1;
        public void postOnAnimationDelayed(Runnable r,long d){delay=d;}
        public void postOnAnimation(Runnable r){delay=0;}''')
    clock = kit / 'wall/java/app/lawnchair/personal/StudioFrames.java'
    subprocess.run(['javac', '-d', 'perf', *map(str,Path('stubs').rglob('*.java')),
                    str(fixture['HELPER']), str(clock), str(here/'CheckPerformance.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', 'perf', 'CheckPerformance'], check=True)
finally:
    os.chdir(cwd)
