"""Use the destination grid's Smartspace width in both v6 workspace migration paths."""
from pathlib import Path
import sys


MODEL = 'com/android/launcher3/model'
OWNER = f'L{MODEL}/GridSizeMigrationDBController;'
OCCUPANCY = 'Lcom/android/launcher3/util/GridOccupancy;'
CONTEXT = 'Landroid/content/Context;'
RESERVE = f'reserveSmartspace({OCCUPANCY}{CONTEXT}I)V'


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError('Unexpected grid migration instructions: ' + old)
    return text.replace(old, new)


def controller(body):
    # v7 is the fresh occupancy, v5 the context, v2 the destination width.
    # v10 must remain true for marking existing entries later in this loop.
    if 'move-object/from16 v5, p8' not in body or 'move/from16 v2, p4' not in body:
        raise ValueError('Unexpected controller registers')
    return once(body, '''    if-nez v1, :cond_0

    if-eqz v6, :cond_0

    move v12, v10

    goto :goto_0

    :cond_0
    move v12, v11

    :goto_0
    invoke-direct {v9, v11, v12}, Landroid/graphics/Point;-><init>(II)V''',
                f'''    invoke-direct {{v9, v11, v11}}, Landroid/graphics/Point;-><init>(II)V
    if-nez v1, :cond_0
    if-eqz v6, :cond_0
    invoke-static {{v7, v5, v2}}, {OWNER}->{RESERVE}
    :cond_0''')


def logic(body):
    # v5 held the input list. Its last use is the constructor before the
    # Smartspace branch. Reuse it as hasSmartspace for original-position checks.
    if ('move-object/from16 v12, p1' not in body or 'move/from16 v1, p3' not in body
            or 'v5' in body[body.index('    .line 523'):]):
        raise ValueError('Unexpected migration logic registers')
    body = once(body, '''    if-nez v0, :cond_0''', '''    const/4 v5, 0x0
    if-nez v0, :cond_0''')
    body = once(body, '''    if-eqz v7, :cond_0

    .line 524
    new-instance v7, Landroid/graphics/Point;

    invoke-direct {v7, v6, v13}, Landroid/graphics/Point;-><init>(II)V

    goto :goto_0''', f'''    if-eqz v7, :cond_0
    const/4 v5, 0x1
    invoke-static {{v11, v12, v1}}, {OWNER}->{RESERVE}''')
    return once(body, '''    iget v6, v14, Landroid/graphics/Point;->y:I''',
                f'''    iget v6, v14, Landroid/graphics/Point;->y:I
    if-eqz v5, :keep_row
    iget v8, v7, L{MODEL}/DbEntry;->cellY:I
    if-nez v8, :keep_row
    const/4 v6, 0x0
    :keep_row''')


def patch(text, qualifier, change):
    start = text.index('.method private ' + qualifier + ' solveGridPlacement(')
    end = text.index('.end method', start)
    return text[:start] + change(text[start:end]) + text[end:]


def apply(root):
    model = Path(root) / 'smali_classes16' / MODEL
    db = model / 'GridSizeMigrationDBController.smali'
    kt = model / 'GridSizeMigrationLogic.smali'
    java_code = patch(db.read_text(), 'static', controller)
    kotlin_code = patch(kt.read_text(), 'final', logic)
    # markCells has six registers including the receiver. Keep a separate
    # contiguous range here so neither caller needs to move live registers.
    java_code += f"""
.method static {RESERVE}
    .locals 6
    invoke-static {{p1, p2}}, Lapp/lawnchair/personal/GlanceLayout;->span({CONTEXT}I)I
    move-result v3
    move-object v0, p0
    const/4 v1, 0x0
    const/4 v2, 0x0
    const/4 v4, 0x1
    const/4 v5, 0x1
    invoke-virtual/range {{v0 .. v5}}, {OCCUPANCY}->markCells(IIIIZ)V
    return-void
.end method
"""
    db.write_text(java_code)
    kt.write_text(kotlin_code)


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
