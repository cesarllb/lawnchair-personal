"""Check both Personal popup palettes and, optionally, the assembled dialog paths."""
import os
from pathlib import Path
import re
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile


KIT = Path(__file__).resolve().parents[2]
FOLDERS = KIT / 'folders/java/app/lawnchair/personal'


def luminance(color):
    def linear(component):
        c = component / 255
        return c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4

    return sum(linear((color >> shift) & 255) * weight
               for shift, weight in [(16, .2126), (8, .7152), (0, .0722)])


def over(foreground, background):
    a = (foreground >> 24) / 255
    return 0xff000000 | sum(round(((foreground >> s) & 255) * a +
                                 ((background >> s) & 255) * (1 - a)) << s for s in (16, 8, 0))


def contrast(text, background):
    assert text >> 24 == background >> 24 == 255
    lo, hi = sorted([luminance(text), luminance(background)])
    ratio = (hi + .05) / (lo + .05)
    assert ratio >= 4.5, (hex(text), hex(background), ratio)
    return ratio


def palette_pairs():
    src = (FOLDERS / 'FolderTheme.java').read_text()
    return re.findall(r'(\w+) = dark \? 0x(\w+) : 0x(\w+);', src)


def palettes():
    colors = palette_pairs()
    for i, mode in enumerate(['dark', 'light']):
        c = {name: int(pair[i], 16) for name, *pair in colors}
        scores = []
        for fg, surfaces in [('ink', ['surface', 'card', 'segment', 'selected']),
                             ('quiet', ['surface', 'card']),
                             ('accent', ['surface', 'selected', 'card']),
                             ('onAccent', ['accent'])]:
            for bg in surfaces:
                scores.append(contrast(c[fg], c[bg]))
                scores.append(contrast(c[fg], over(c['ripple'], c[bg])))
        scores.append(contrast(c['muted'], c['segment']))
        print(f'{mode} popup labels, hints, selections, actions and presses ≥ {min(scores):.2f}:1')
    # Check the worst backdrop, a completely white wallpaper under the folder name.
    editor = (FOLDERS / 'FolderOptions.java').read_text()
    panel = int(re.search(r'name.setBackground\(new InsetDrawable\(theme.box\(0x(\w+)', editor)[1], 16)
    hint = int(re.search(r'name.setHintTextColor\(0x(\w+)', editor)[1], 16)
    for text in [0xffffffff, hint]:
        contrast(text, over(panel, 0xffffffff))


def check(peek, code):
    method = runpy.run_path(str(KIT / 'tests/folders/check-art-apk.py'))['method']
    theme = method(code, 'FolderTheme.<init>')
    for name, *colors in palette_pairs():
        for color in colors:
            literal = '#int -1 ' if color == 'ffffffff' else '#' + color
            assert literal in theme, (name, color, 'packaged palette differs from source')
    method(peek, 'PeekWidgets.editFolder', '.peek_in_folder:', 'PersonalPopup;.widgets:')
    method(code, 'QuickShortcuts.edit', 'QuickEditor;.<init>:', 'QuickEditor;.present:')
    method(code, 'QuickPicker.<init>', 'PersonalPopup;.search:')
    method(code, 'FolderOptions$Editor.apply', 'PersonalPopup;.confirm:')
    assert 'PersonalPopup;.choose:' not in method(code, 'QuickWidgets.editor')
    method(code, 'QuickWidgets.adjustWidget', 'QuickWidgetGroup;.size:', '.sizeButton:')
    method(code, 'QuickWidgets.sizeButton', '.setSelected:', '.setCompoundDrawablesRelative:')
    assert code.count('PersonalPopup;.confirm:') >= 2
    method(code, 'PersonalPopup.<init>', 'FolderTheme;.isDark:', '.ink:', '.text:', '.surface:', '.box:')
    method(code, 'PersonalPopup$Search.<init>', '.quiet:', '.setHintTextColor:', '.ink:', '.setTextColor:',
           '.card:', '.setBackground:', '.quiet:', '.text:', '.setEmptyView:')
    method(code, 'PersonalPopup$2.getView', '.ink:', '.setTextColor:', '.setMaxLines:', '.test:',
           '.setChecked:', '.selected:', '.setBackground:', '.setCheckMarkDrawable:', '.setText:')
    method(code, 'PersonalPopup.confirm', '.quiet:', '.ink:', '.setTextColor:', '.onAccent:', '.setTextColor:')
    print('Popup paths verified in DEX 14 and 25')


if __name__ == '__main__':
    palettes()
    if len(sys.argv) > 1:
        tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
        with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
            def dump(n):
                dex = apk.extract(f'classes{n}.dex', tmp)
                return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
            check(dump(14), dump(25))
