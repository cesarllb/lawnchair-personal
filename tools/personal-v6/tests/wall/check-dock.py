"""Check wallpaper selection on the JVM and optionally its wiring in a Personal APK."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile


KIT = Path(__file__).resolve().parents[2]


def check_selection(tmp):
    # Keep the API minimal. Selection must not depend on coordinates, icon
    # appearance, page index, or the particular type of view in the hotseat.
    sources = {
        'Target': """
public final class Target {
    private final boolean inDock;
    public Target(boolean dock) { inDock = dock; }
    public boolean getInDock() { return inDock; }
}
""",
        'Scene': """
public final class Scene {
    private final int width, height, page;
    private final List<Target> targets;
    public Scene(int w, int h, int p, List<Target> items) {
        width = w; height = h; page = p;
        targets = Collections.unmodifiableList(items);
    }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getPage() { return page; }
    public List<Target> getTargets() { return targets; }
}
""",
        'Check': """
import app.lawnchair.personal.WallpaperTargets;
public class Check {
    public static void main(String[] args) {
        for (int n = 0; n <= 10; n++) {
            for (int mask = 0; mask < (1 << n); mask++) {
                List<Target> original = new ArrayList<>(), expected = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    boolean dock = (mask & (1 << i)) != 0;
                    Target item = new Target(dock);
                    original.add(item);
                    if (!dock) expected.add(item);
                }
                Scene full = new Scene(591, 1280, 3, new ArrayList<>(original));
                Scene art = WallpaperTargets.select(full);
                assert (art == full) == (mask == 0);
                assert art.getWidth() == 591 && art.getHeight() == 1280 && art.getPage() == 3;
                assert art.getTargets().equals(expected);
                assert full.getTargets().equals(original);
                assert WallpaperTargets.select(art) == art;
            }
        }
        System.out.println("Wallpaper: 2047 layouts, order, identity and original targets OK");
    }
}
""",
    }
    files = [KIT / 'wall/java/app/lawnchair/personal/WallpaperTargets.java']
    for name, code in sources.items():
        path = tmp / f'{name}.java'
        path.write_text('package app.lawnchair.studio;\nimport java.util.*;\n' + code)
        files.append(path)
    subprocess.run(['javac', '--release', '8', '-d', tmp, *files], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.studio.Check'], check=True)


def check_apk(apk, tmp):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index):
        dex = apk.extract(f'classes{index}.dex', tmp)
        return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')

    def method(name, *steps):
        start = code.index(name + ':(')
        body = code[start:code.index('      catches ', start)]
        pos = 0
        for step in steps:
            offset = body.find(step, pos)
            assert offset >= 0, (name, step)
            pos = offset + len(step)
        return body

    code = dump(11)
    dock = ('const/16 v10, #int 64 ', 'const/4 v9, #int 1 ')
    method('StudioRuntime.capture$lawnchair', '.capture$collect$default:', '.getHotseat:',
           '.getPageCount:', '.getPageAt:', *dock, '.capture$collect$default:',
           '.getQsb:', *dock, '.capture$add$default:')
    method('Scene.forWallpaper', '.wallpaper:', 'if-nez', 'WallpaperTargets;.select:',
           'iput-object', '.wallpaper:', 'return-object')
    method('ArtRenderer.draw', 'Scene;.forWallpaper:', 'move-result-object v23',
           'SplatRenderer;.draw:', 'Page;.recent:', 'Page;.getLayout:', 'Target;.copy$default:',
           'Page;.<init>:', 'Page;.draw:')
    method('StudioLayer.layoutKey', '.layoutKey$page:', '.hasDecor:', 'if-eqz', '.getHotseat:')
    method('StudioLayer.inTransition', '.hasDecor:', 'if-eqz', '.getHotseat:', '.getDragController:')
    for body in (method('StudioLayer.drawDock', '.getInDock:', 'DecorRenderer;.draw:'),
                 method('StudioPreview.draw', 'PreviewOrnaments;.draw:', '.getTargets:', '.marker:'),
                 method('StudioLayer.onPreDraw', '.capture$lawnchair$default:', 'StudioStore;.decor:')):
        assert '.forWallpaper:' not in body
    code = dump(25)
    method('WallpaperTargets.select', 'Scene;.getTargets:', 'Target;.getInDock:',
           'Scene;.getWidth:', 'Scene;.getHeight:', 'Scene;.getPage:', 'Scene;.<init>:')
    print("APK: dock pages, shortcut bar, shared renderer, manual decorations and preview OK")


with tempfile.TemporaryDirectory() as directory:
    check_selection(Path(directory))
    for path in sys.argv[1:]:
        with zipfile.ZipFile(path) as archive:
            check_apk(archive, directory)
