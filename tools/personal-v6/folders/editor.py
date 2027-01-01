"""Let the unsaved Original preview read the native opacity without an active override."""
from pathlib import Path
import sys

source = Path(sys.argv[1]) / 'smali_classes5/app/lawnchair/util/LawnchairUtilsKt.smali'
text = source.read_text()
name = 'getFolderPreviewAlpha(Landroid/content/Context;)I'
original = 'originalFolderAlpha(Landroid/content/Context;)I'
start = text.index('.method public static final ' + name)
end = text.index('.end method', start)
body = text[start:end]
anchor = '    float-to-int v1, v1'
if original in text or body.count(anchor) != 1 or '->alpha(' not in body:
    raise ValueError('Unexpected folder preview alpha')
# Extract the original preference read, preserving the installed getter.
head, override = body.split(anchor)
helper = head.replace(name, original) + anchor + '\n    return v1\n.end method\n'
wrapper = ('.method public static final ' + name + '\n    .locals 3\n'
           '    invoke-static {p0}, Lapp/lawnchair/util/LawnchairUtilsKt;->' + original +
           '\n    move-result v1' + override)
source.write_text(text[:start] + helper + '\n' + wrapper + text[end:])
