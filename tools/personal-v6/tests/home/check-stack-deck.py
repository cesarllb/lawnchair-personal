"""Exercise the real card geometry on the JVM and optionally check packaged DEX links."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


SOURCE = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal/StackMotion.java'

PROBE = r"""
package app.lawnchair.personal;

import app.lawnchair.personal.StackMotion.Card;

final class DeckProbe {
    final StackMotion motion = new StackMotion();
    final Card[] slots = motion.cards.clone();
    int width, height;
    int frames;

    // A widget can be very wide (e.g. music player) or narrow (calendar).
    // Use the actual rotated bounds, not the unrotated footprint.
    void fits(Card card) {
        double a = Math.toRadians(card.angle);
        double c = Math.abs(Math.cos(a)), s = Math.abs(Math.sin(a));
        double w = card.scale * (width*c + height*s);
        double h = card.scale * (height*c + width*s);
        assert w + 2 * Math.abs(card.x) <= width + .001 : "horizontal clip " + width + "x" + height;
        assert h <= height + .001 : "vertical clip " + width + "x" + height;
    }

    long frame(int count, int start, float progress, boolean rtl) {
        motion.frame(count, start, progress, rtl);
        frames++;
        int used = Math.min(count, 3);
        assert motion.cards.length == 3;
        int seen = 0;
        long hash = 1;
        for (int i = 0; i < used; ++i) {
            Card c = motion.cards[i];
            assert c == slots[i] && c != null;
            assert c.index >= 0 && c.index < count;
            assert (seen & (1 << c.index)) == 0 : "same provider drawn twice";
            seen |= 1 << c.index;
            assert Math.abs(c.x) <= width && Math.abs(c.angle) < 90;
            assert c.scale > 0 && c.scale <= 1 && c.shade >= 0 && c.shade <= 2;
            hash = hash*31 + c.index;
            hash = hash*31 + Float.floatToIntBits(c.x);
            hash = hash*31 + Float.floatToIntBits(c.angle);
            hash = hash*31 + Float.floatToIntBits(c.scale);
            hash = hash*31 + Float.floatToIntBits(c.shade);
        }
        assert (seen & (1 << ((start + 1) % count))) != 0 : "incoming card disappeared";
        return hash;
    }

    long rest(int count, int start, float progress, boolean rtl) {
        long hash = frame(count, start, progress, rtl);
        int top = Math.min(count, 3) - 1;
        int selected = (start + (progress == 1 ? 1 : 0)) % count;
        for (int depth = 0; depth <= top; depth++) {
            Card card = motion.cards[top - depth];
            assert card.index == (selected + depth) % count : "wrong deck order";
            fits(card);
            if (depth == 0) {
                assert card.scale == .88f && card.angle == 0 && card.x == 0 && card.shade == 0;
            } else {
                Card above = motion.cards[top - depth + 1];
                assert card.angle < above.angle && card.scale < above.scale && card.shade > above.shade;
            }
        }
        return hash;
    }

    void sweep(int count, int start, boolean rtl) {
        int top = Math.min(count, 3) - 1;
        long[] path = new long[101];
        for (int i = 0; i <= 100; ++i) {
            path[i] = frame(count, start, i / 100f, rtl);
            assert motion.cards[top].index == (i < 50 ? start : (start + 1) % count);
            if (i == 50) {
                // At the hand-off both moving cards should be clearly separated.
                int sign = rtl ? -1 : 1;
                Card incoming = motion.cards[top], outgoing = motion.cards[top - 1];
                assert outgoing.index == start;
                assert incoming.x * sign > .3f * width && outgoing.x * sign < -.3f * width;
                assert incoming.angle * sign > 0 && outgoing.angle * sign < 0;
            }
        }
        // Returning to a previous frame (reverse, cancel, interrupted swipe)
        // must not depend on the prior drawing order or a stale fourth page.
        for (int i = 100; i >= 0; --i) assert frame(count, start, i / 100f, rtl) == path[i];
    }

    void check(int w, int h) {
        width = w;
        height = h;
        motion.size(w,h);
        for (int n = 1; n <= 8; n++) for (int start = 0; start < n; ++start) {
            long initial = rest(n,start,0,false);
            assert initial == rest(n,start,0,true);
            long end = rest(n,start,1,false);
            assert end == rest(n,start,1,true);
            assert end == rest(n,(start + 1) % n,0,false) : "jump between turns";
            if (n > 1) {
                sweep(n,start,false);
                sweep(n,start,true);
                assert initial == rest(n,start,0,false);
            }
        }
    }

    public static void main(String[] args) {
        DeckProbe probe = new DeckProbe();
        for (int[] size : new int[][]{{330,330},{1080,176},{148,928},{640,481},{421,283},{1,1}}) {
            probe.check(size[0],size[1]);
        }
        System.out.println("PASS deck geometry: " + probe.frames + " frames, 1–8 pages, rotated bounds, RTL, reversal and wrap");
    }
}
"""


def test_dex(tmp, path):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def classes(index, *names):
        name = f'classes{index}.dex'
        if path.is_dir():
            file = path / name
        else:
            with zipfile.ZipFile(path) as apk:
                file = apk.extract(name, tmp)
        code = subprocess.check_output([tool, '-d', file], encoding='utf-8', errors='replace')
        return ''.join(part for part in code.split('Class descriptor  : ')
                       if part.startswith(tuple("'L" + cls for cls in names)))

    def method(code, name, *calls):
        index = code.index('] ' + name + ':(')
        body = code[index:code.index('      catches ', index)]
        for call in calls:
            assert call in body, (name, call)
        return body

    host = 'com.android.launcher3.widget.LauncherAppWidgetHostView'
    pager = 'app.lawnchair.stack.WidgetStackPager'
    deck = 'app.lawnchair.personal.StackDeck'
    widgets = classes(10, host.replace('.', '/') + ';')
    stacks = classes(12, pager.replace('.', '/') + ';')
    helpers = classes(25, 'app/lawnchair/personal/StackDeck', 'app/lawnchair/personal/StackMotion')
    method(widgets, host + '.dispatchDraw', 'StackDeck;.draw:(Landroid/graphics/Canvas;)V',
           'BaseLauncherAppWidgetHostView;.dispatchDraw:')
    method(widgets, host + '.onWindowVisibilityChanged', 'StackDeck;.stop:')
    assert 'Lapp/lawnchair/personal/StackDeck$Host;' in widgets
    method(widgets, host + '.stackVisible', 'invoke-super', '.dispatchDraw:')
    method(widgets, host + '.stackHidden', 'invoke-super', '.drawChild:')
    method(widgets, host + '.stackTouch', 'invoke-super', '.dispatchTouchEvent:')
    method(widgets, host + '.dispatchTouchEvent', 'WidgetStackPager;.consume:', '.cancelLongPress:',
           'MotionEvent;.setAction:', 'MotionEvent;.recycle:', 'StackDeck;.touch:')
    method(widgets, host + '.performAccessibilityAction', 'WidgetStackPager;.step:(Z)Z')
    assert 'WidgetStackPager;.deck:Lapp/lawnchair/personal/StackDeck;' in stacks
    method(stacks, pager + '.reload', '.buildDeck:')
    method(stacks, pager + '.buildDeck', '.isStacked:', 'StackDeck;.<init>:', '.hiddenRoots:')
    method(stacks, pager + '.onLayout', 'StackDeck;.layout:')
    method(stacks, pager + '.onSharedPreferenceChanged', 'StackDeck;.selected:')
    step = method(stacks, pager + '.step', 'StackDeck;.turn:(Z)V', 'WidgetStacks;.select$lawnchair:',
                  '.announceForAccessibility:')
    assert step.index('StackDeck;.turn:') < step.index('WidgetStacks;.select$lawnchair:')
    assert not any(call in step for call in ('.animate:', '.setAlpha:', '.setTranslationX:'))
    consume = method(stacks, pager + '.consume', 'StackDeck;.track:', 'StackDeck;.release:')
    assert consume.index('WidgetStackPager;.step:') < consume.index('StackDeck;.release:')
    method(stacks, pager + '.reset', 'StackDeck;.dispose:')
    method(stacks, pager + '.show', '.setVisibility:', '.invalidate:')
    method(helpers, deck + '.layout', 'StackMotion;.size:(II)V')
    draw = method(helpers, deck + '.draw', 'StackMotion;.frame:(IIFZ)V', '.drawCard:')
    card = method(helpers, deck + '.drawCard', 'StackDeck$Host;.stackVisible:', 'StackDeck$Host;.stackHidden:')
    assert '.setVisibility:' not in draw + card
    # Guard the per-frame code in the APK. Provider views keep their own drawing
    # lifecycle. The stack renderer must never allocate a bitmap or lay them out.
    motion = 'app.lawnchair.personal.StackMotion'
    drawing = draw + card + ''.join(method(helpers, deck + name) for name in ('.dots', '.baseRoot'))
    drawing += ''.join(method(helpers, motion + name) for name in
                       ('.frame', '.rest', '.ease', '.blend', '$Card.set'))
    for forbidden in ('new-instance', 'new-array', 'filled-new-array', '.saveLayer',
                      '.createBitmap:', '.requestLayout:', '.updateAppWidgetSize:',
                      '.measure:', '.setVisibility:', '.inflate:', '.invalidate:'):
        assert forbidden not in drawing, forbidden
    method(helpers, deck + '.touch', 'MotionEvent;.transform:', 'StackDeck$Host;.stackTouch:', 'MotionEvent;.recycle:')
    method(helpers, deck + '.dispose', '.setClipToOutline:')

    # Match full cross-DEX method descriptors, including the Kotlin/Java bridge types.
    links = set(re.findall(r'invoke-\S+ .*?Lapp/lawnchair/personal/StackDeck;\.([^\s]+)', widgets + stacks))
    assert len(links) >= 5
    for link in links:
        assert '] ' + deck + '.' + link in helpers, link
    bridges = set(re.findall(r'invoke-interface(?:/range)? .*?StackDeck\$Host;\.([^\s]+)', helpers))
    assert len(bridges) == 3, bridges
    for bridge in bridges:
        assert '] ' + host + '.' + bridge in widgets, bridge
    print('PASS deck DEX 10/12/25: draw, touch, selection, accessibility, disposal and method descriptors')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as tmp:
        java = Path(tmp, 'DeckProbe.java')
        java.write_text(PROBE, encoding='utf-8')
        subprocess.run(['javac', '--release', '8', '-Xlint:-options', '-d', tmp, SOURCE, java], check=True)
        subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.DeckProbe'], check=True)
        if len(sys.argv) > 1:
            test_dex(tmp, Path(sys.argv[1]))
