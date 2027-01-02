"""Arm opt-in app double taps downstream of BubbleTextView's swipe filter (DEX 7)."""
from pathlib import Path
import sys

CELL = 'Lcom/android/launcher3/BubbleTextView;'
PRESS = 'Lcom/android/launcher3/CheckLongPressHelper;'
GESTURE = 'Lapp/lawnchair/personal/DoubleTapGesture;'
EVENT = 'Landroid/view/MotionEvent;'
FIELD = f'{CELL}->mPersonalTap:{GESTURE}'


def once(text, before, after):
    if text.count(before) != 1:
        raise ValueError('Unexpected BubbleTextView code at ' + before)
    return text.replace(before, after)


def apply(root):
    path = root / 'smali_classes7/com/android/launcher3/BubbleTextView.smali'
    text = once(path.read_text(), '# instance fields\n',
                f'# instance fields\n.field private mPersonalTap:{GESTURE}\n')
    cancel = f'    invoke-direct {{p0}}, {CELL}->cancelPersonalTap()V\n'
    sig = f'.method public onTouchEvent({EVENT})Z\n    .locals '
    text = once(text, sig + '2', sig + '3')
    gate = '    .line 710\n    :cond_1\n'
    # Pass every DOWN/MOVE and all unconfigured taps to the stock implementation.
    # Only an accepted UP becomes a CANCEL. This prevents Android's own posted
    # PerformClick, including its sound and accessibility announcement.
    text = once(text, gate, gate + f'''    iget-object v0, p0, {FIELD}
    invoke-static {{p0, p1, v0}}, {GESTURE}->touch(Landroid/view/View;{EVENT}{GESTURE}){GESTURE}
    move-result-object v0
    iput-object v0, p0, {FIELD}
    if-eqz v0, :personal_native
    invoke-virtual {{v0}}, {GESTURE}->consumed()Z
    move-result v0
    if-eqz v0, :personal_native
    invoke-static {{p1}}, {EVENT}->obtain({EVENT}){EVENT}
    move-result-object v0
    const/4 v2, 0x3
    invoke-virtual {{v0, v2}}, {EVENT}->setAction(I)V
    invoke-super {{p0, v0}}, Landroid/widget/TextView;->onTouchEvent({EVENT})Z
    iget-object v2, p0, {CELL}->mLongPressHelper:{PRESS}
    invoke-virtual {{v2, v0}}, {PRESS}->onTouchEvent({EVENT})V
    invoke-virtual {{v0}}, {EVENT}->recycle()V
    return v1
    :personal_native
''')

    for label in ('708', '359'):
        mark = f'    .line {label}\n'
        text = once(text, mark, mark + cancel)
    for method in ('onVisibilityAggregated', 'onWindowFocusChanged'):
        mark = f'    invoke-super {{p0, p1}}, Landroid/widget/TextView;->{method}(Z)V\n'
        text = once(text, mark, mark + '    if-nez p1, :personal_active\n'
                    + cancel + '    :personal_active\n')

    text += f'''
.method private cancelPersonalTap()V
    .locals 1
    iget-object v0, p0, {FIELD}
    if-eqz v0, :done
    invoke-virtual {{v0}}, {GESTURE}->cancel()V
    const/4 v0, 0x0
    iput-object v0, p0, {FIELD}
    :done
    return-void
.end method
'''
    # Long clicks can start from either CheckLongPressHelper or the framework.
    # A keyboard or accessibility click also supersedes a pending finger tap.
    for method, access, result in [('performClick', 'public', 'Z'),
                                   ('performLongClick', 'public', 'Z'),
                                   ('onDetachedFromWindow', 'protected', 'V'),
                                   ('onCancelPendingInputEvents', 'public', 'V')]:
        if f'.method {access} {method}()' in text:
            raise ValueError(method)
        tail = '    move-result v0\n    return v0' if result == 'Z' else '    return-void'
        text += f'''
.method {access} {method}(){result}
    .locals 1
{cancel}    invoke-super {{p0}}, Landroid/widget/TextView;->{method}(){result}
{tail}
.end method
'''
    path.write_text(text)


if __name__ == '__main__':
    apply(Path(sys.argv[1]))
