"""Render the drawer scene on the existing scrim, below the app grid and header."""
from pathlib import Path


SCENE = 'Lapp/lawnchair/personal/DrawerScene;'
APPS = 'Lcom/android/launcher3/allapps/ActivityAllAppsContainerView;'
SCRIM = 'Lcom/android/launcher3/views/ScrimView;'
DRAW = SCENE + '->draw(Landroid/view/View;Landroid/graphics/Canvas;Landroid/graphics/Path;I)V'


def _once(text, marker, replacement):
    if text.count(marker) != 1:
        raise ValueError('Unexpected Personal v6 drawer code at ' + marker)
    return text.replace(marker, replacement)


def apply(root):
    folder = Path(root) / 'smali_classes17/com/android/launcher3/allapps'
    transition = folder / 'AllAppsTransitionController.smali'
    container = folder / 'ActivityAllAppsContainerView.smali'
    progress = transition.read_text()
    content = container.read_text()
    if SCENE in progress or SCENE + '->draw(' in content:
        raise ValueError('Drawer scene hooks already applied')

    # setProgress uses the inverse convention. Reuse Launcher's exact 1 - progress
    # value, including the final zero on close and any reversal during a drag.
    callback = '''    sub-float/2addr v5, p1

    invoke-virtual {v4, v5}, Lcom/android/launcher3/Launcher;->onAllAppsTransition(F)V'''
    progress = _once(progress, callback, callback + f'''
    invoke-static {{v4, v5}}, {SCENE}->transition(Landroid/content/Context;F)V''')

    # This controller runs from ScrimView.onDraw even for transparent backgrounds.
    # Its two exclusive branches already know whether the bottom sheet is visible.
    # v0 = apps, v1 = scrim canvas. v2, v4 and v7 are replaced before the header.
    start = content.index('.method public drawOnScrimWithScaleAndBottomOffset(')
    end = content.index('.end method', start)
    body = content[start:end]
    if 'if-eqz v9, :cond_1' not in body or 'if-eqz v2, :cond_2' not in body:
        raise ValueError('Unexpected drawer panel branching')

    # Sheet. The existing path includes the animated top, scale, corner radii
    # and bottom offset. DrawerScene clips to it before painting. v22 is ARGB.
    sheet = '''    invoke-virtual {v1, v2, v4}, Landroid/graphics/Canvas;->drawPath(Landroid/graphics/Path;Landroid/graphics/Paint;)V

    .line 1684'''
    body = _once(body, sheet, sheet.split('\n')[0] + f'''
    iget-object v4, v0, {APPS}->mScrimView:{SCRIM}
    if-eqz v4, :drawer_sheet_done
    move/from16 v7, v22
    invoke-static {{v4, v1, v2, v7}}, {DRAW}
    :drawer_sheet_done

    .line 1684''')

    # Full screen. The sheet path is stale here. Use the current scrim color
    # and draw over the standard background, before header and category content.
    phone = '''    :cond_1
    move/from16 v19, v2

    move-object/from16 v21, v7

    move/from16 v22, v8'''
    body = _once(body, phone, phone + f'''
    iget-object v4, v0, {APPS}->mScrimView:{SCRIM}
    if-eqz v4, :cond_2
    invoke-virtual {{v4}}, {SCRIM}->getBackgroundColor()I
    move-result v7
    const/4 v2, 0x0
    invoke-static {{v4, v1, v2, v7}}, {DRAW}''')

    transition.write_text(progress)
    container.write_text(content[:start] + body + content[end:])
