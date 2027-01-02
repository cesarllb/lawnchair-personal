"""Bind the live card renderer to the v6 workspace pager, after stack_pager.py."""
from pathlib import Path
import sys

from stack_pager import HOST, PAGER, VIEW, PENDING, once

DECK = 'Lapp/lawnchair/personal/StackDeck;'
FIELD = f'{PAGER}->deck:{DECK}'
PAGES = f'{PAGER}->pages:Ljava/util/LinkedHashMap;'
SUPER = 'Lcom/android/launcher3/widget/BaseLauncherAppWidgetHostView;'
TOUCH = 'Landroid/view/MotionEvent;'
CANVAS = 'Landroid/graphics/Canvas;'


def host(text):
    text = once(text, '# interfaces\n', '# interfaces\n.implements Lapp/lawnchair/personal/StackDeck$Host;\n')
    draw = f'    invoke-super {{p0, p1}}, {SUPER}->dispatchDraw({CANVAS})V'
    touch = f'    invoke-super {{p0, p1}}, {SUPER}->dispatchTouchEvent({TOUCH})Z'
    lookup = f'''    iget-object v0, p0, {HOST}->mStackPager:{PAGER}
    if-eqz v0, :stock
    iget-object v0, v0, {FIELD}
    if-eqz v0, :stock'''
    text = once(text, draw, f'''{lookup}
    invoke-virtual {{v0, p1}}, {DECK}->draw({CANVAS})V
    return-void
    :stock
{draw}''')
    # Only transform input delivered to RemoteViews. Pager tracking and the
    # original single CANCEL on intercept both keep the unmodified event.
    text = once(text, touch, f'''{lookup}
    invoke-virtual {{v0, p1}}, {DECK}->touch({TOUCH})Z
    move-result v0
    return v0
    :stock
{touch}''')
    visible = '    if-nez p1, :cond_0'
    index = text.index('.method protected onWindowVisibilityChanged(')
    end = text.index('.end method', index)
    body = text[index:end]
    body = once(body, visible, f'''    if-eqz p1, :shown
{lookup}
    invoke-virtual {{v0}}, {DECK}->stop()V
    :stock
    goto :cond_0
    :shown

''')
    text = text[:index] + body + text[end:]
    return text + f'''
.method public final stackVisible({CANVAS})V
    .locals 0
{draw}
    return-void
.end method

.method public final stackHidden({CANVAS}{VIEW}J)V
    .locals 0
    invoke-super {{p0, p1, p2, p3, p4}}, {SUPER}->drawChild({CANVAS}{VIEW}J)Z
    return-void
.end method

.method public final stackTouch({TOUCH})Z
    .locals 1
{touch}
    move-result v0
    return v0
.end method
'''


def pager(text):
    text = once(text, '# instance fields\n', f'# instance fields\n.field public deck:{DECK}\n')
    # Never retain views across a reset. This path is shared by reload and detach.
    reset = f'    iput-object v0, p0, {PENDING}'
    text = once(text, reset, f'''    iget-object v1, p0, {FIELD}
    if-eqz v1, :no_deck
    invoke-virtual {{v1}}, {DECK}->dispose()V
    iput-object v0, p0, {FIELD}
    :no_deck
{reset}''')
    loaded = f'    iput-object v0, v1, {PENDING}'
    text = once(text, loaded, loaded + f'''
    invoke-direct {{v1}}, {PAGER}->buildDeck()V''')
    text = once(text, '# direct methods\n', f'''# direct methods
.method private final buildDeck()V
    .locals 6
    invoke-virtual {{p0}}, {PAGER}->isStacked()Z
    move-result v0
    if-eqz v0, :done
    new-instance v0, {DECK}
    iget-object v1, p0, {PAGER}->anchor:{HOST}
    iget v2, p0, {PAGER}->base:I
    iget v3, p0, {PAGER}->active:I
    iget-object v4, p0, {PAGES}
    iget-object v5, p0, {PAGER}->hiddenRoots:Ljava/util/Set;
    invoke-direct/range {{v0 .. v5}}, {DECK}-><init>(Landroid/appwidget/AppWidgetHostView;IILjava/util/Map;Ljava/util/Set;)V
    iput-object v0, p0, {FIELD}
    :done
    return-void
.end method
''')
    layout = '.method public final onLayout()V\n    .locals 4\n'
    text = once(text, layout, layout + f'''
    iget-object v0, p0, {FIELD}
    if-eqz v0, :layout_pages
    invoke-virtual {{v0}}, {DECK}->layout()V
    :layout_pages
''')
    selected = f'    invoke-direct {{p0, v0}}, {PAGER}->show(I)V'
    text = once(text, selected, selected + f'''
    iget-object v1, p0, {FIELD}
    if-eqz v1, :page_shown
    iget v0, p0, {PAGER}->active:I
    invoke-virtual {{v1, v0}}, {DECK}->selected(I)V
    :page_shown''')

    # Preserve native threshold, RTL, vertical scrolling and long-press handling.
    # A second pointer cancels the drag and can never commit on the final UP.
    a = text.index('.method public final consume(')
    b = text.index('.end method', a)
    body = text[a:b]
    body = once(body, '    :pswitch_0\n    goto/16 :goto_1', '    :pswitch_0\n    goto/16 :pswitch_1')
    body = once(body, '    :goto_1\n', f'''    :goto_1
    iget-object v2, p0, {FIELD}
    if-eqz v2, :tracked
    iget v3, p0, {PAGER}->downX:F
    iget-boolean v4, p0, {PAGER}->swiping:Z
    iget-boolean v5, p0, {PAGER}->tracking:Z
    invoke-virtual {{v2, p1, v3, v4, v5}}, {DECK}->track({TOUCH}FZZ)V
    :tracked
''')
    body = once(body, '    :cond_5\n', f'''    :cond_5
    iget-object v2, p0, {FIELD}
    if-eqz v2, :released
    invoke-virtual {{v2}}, {DECK}->release()V
    :released
''')
    text = text[:a] + body + text[b:]
    # Drop the old incoming-only fade. select() may immediately invoke show(),
    # so capture the source and direction before the preference write.
    select = '    invoke-virtual {v4, v5, v6, v3}, Lapp/lawnchair/stack/WidgetStacks;->select$lawnchair(Landroid/content/Context;II)V'
    a = text.index(select)
    b = text.index('    .line 222\n    :cond_3\n', a)
    if text[a:b].count('->animate()') != 2:
        raise ValueError('Unexpected stack transition')
    return text[:a] + f'''    iget-object v7, p0, {FIELD}
    if-eqz v7, :select_page
    invoke-virtual {{v7, p1}}, {DECK}->turn(Z)V
    :select_page
{select}

''' + text[b:]


def apply(root):
    anchor = root / 'smali_classes10/com/android/launcher3/widget/LauncherAppWidgetHostView.smali'
    stack = root / 'smali_classes12/app/lawnchair/stack/WidgetStackPager.smali'
    patches = [(anchor, host(anchor.read_text())), (stack, pager(stack.read_text()))]
    for path, text in patches:
        path.write_text(text)


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
