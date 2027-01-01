"""Add Enter-to-open to Personal v6's app drawer and taskbar search."""
from pathlib import Path
import sys

root = Path(sys.argv[1])
controller = 'Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;'
folder = root / 'smali_classes17/com/android/launcher3/allapps/search'
target = folder / 'AllAppsSearchBarController.smali'
changes = {}


def replace(text, before, after):
    if text.count(before) != 1:
        raise ValueError(f'Unexpected search code, expected exactly one {before!r}')
    return text.replace(before, after)


def method(text, signature):
    start = text.index('.method public ' + signature)
    end = text.index('.end method', start)
    return text[start:end]


# A new query invalidates both the previous result set and any Enter waiting
# for a layout. Leave search algorithms, ordering and visibility rules alone.
s = target.read_text()
s = replace(s, '# interfaces\n', '''# interfaces
.implements Ljava/lang/Runnable;
.implements Landroid/view/View$OnKeyListener;
''')
s = replace(s, '# instance fields\n', '''# instance fields
.field private mResultsReady:Z
.field private mSubmitDeadline:J
''')
listener = '    invoke-virtual {v0, p0}, Lcom/android/launcher3/ExtendedEditText;->setOnEditorActionListener(Landroid/widget/TextView$OnEditorActionListener;)V'
s = replace(s, listener, listener + '''
    invoke-virtual {v0, p0}, Landroid/view/View;->setOnKeyListener(Landroid/view/View$OnKeyListener;)V''')
trim = '    invoke-static {p1}, Lcom/android/launcher3/Utilities;->trim(Ljava/lang/CharSequence;)Ljava/lang/String;'
s = replace(s, trim, '    invoke-virtual {p0}, ' + controller + '->invalidateResults()V\n' + trim)

# Mirror the Java controller in the fork. The search result container clears
# the highlight even when DiffUtil reuses the first bound view. Resolve an
# attached app at submit time and click it through the existing launcher UI.
editor = method(s, 'onEditorAction(Landroid/widget/TextView;ILandroid/view/KeyEvent;)Z')
s = replace(s, editor, '''.method public invalidateResults()V
    .locals 2
    const/4 v0, 0x0
    iput-boolean v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mResultsReady:Z
    const-wide/16 v0, 0x0
    iput-wide v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mSubmitDeadline:J
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mInput:Lcom/android/launcher3/ExtendedEditText;
    invoke-virtual {v0, p0}, Landroid/view/View;->removeCallbacks(Ljava/lang/Runnable;)Z
    return-void
.end method

.method public acceptSearchResults(Ljava/lang/String;)Z
    .locals 2
    if-eqz p1, :reject
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mInput:Lcom/android/launcher3/ExtendedEditText;
    invoke-virtual {v0}, Landroid/widget/TextView;->getText()Ljava/lang/CharSequence;
    move-result-object v0
    invoke-static {v0}, Lcom/android/launcher3/Utilities;->trim(Ljava/lang/CharSequence;)Ljava/lang/String;
    move-result-object v0
    invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :reject
    const/4 v1, 0x0
    invoke-virtual {p1}, Ljava/lang/String;->isEmpty()Z
    move-result v0
    if-nez v0, :set_ready
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mQuery:Ljava/lang/String;
    invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    :set_ready
    iput-boolean v1, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mResultsReady:Z
    const/4 v0, 0x1
    return v0
    :reject
    const/4 v0, 0x0
    return v0
.end method

.method public onKey(Landroid/view/View;ILandroid/view/KeyEvent;)Z
    .locals 2
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mInput:Lcom/android/launcher3/ExtendedEditText;
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1, p3}, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->onEditorAction(Landroid/widget/TextView;ILandroid/view/KeyEvent;)Z
    move-result v0
    return v0
.end method

.method public onEditorAction(Landroid/widget/TextView;ILandroid/view/KeyEvent;)Z
    .locals 4
    if-eqz p3, :ime
    invoke-virtual {p3}, Landroid/view/KeyEvent;->getKeyCode()I
    move-result v0
    const/16 v1, 0x42
    if-eq v0, v1, :enter
    const/16 v1, 0xa0
    if-ne v0, v1, :ignore
    :enter
    invoke-virtual {p3}, Landroid/view/KeyEvent;->hasNoModifiers()Z
    move-result v0
    if-eqz v0, :ignore
    invoke-virtual {p3}, Landroid/view/KeyEvent;->getAction()I
    move-result v0
    if-nez v0, :handled
    invoke-virtual {p3}, Landroid/view/KeyEvent;->getRepeatCount()I
    move-result v0
    if-nez v0, :handled
    invoke-virtual {p3}, Landroid/view/KeyEvent;->isCanceled()Z
    move-result v0
    if-nez v0, :handled
    goto :submit
    :ime
    const/4 v0, 0x3
    if-eq p2, v0, :submit
    const/4 v0, 0x2
    if-eq p2, v0, :submit
    const/4 v0, 0x6
    if-ne p2, v0, :ignore
    :submit
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mInput:Lcom/android/launcher3/ExtendedEditText;
    if-ne p1, v0, :ignore
    iget-object v1, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mQuery:Ljava/lang/String;
    invoke-static {v1}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z
    move-result v1
    if-nez v1, :ignore
    invoke-virtual {v0}, Landroid/view/View;->isFocused()Z
    move-result v1
    if-eqz v1, :ignore
    invoke-virtual {v0, p0}, Landroid/view/View;->removeCallbacks(Ljava/lang/Runnable;)Z
    invoke-static {}, Landroid/os/SystemClock;->uptimeMillis()J
    move-result-wide v0
    const-wide/16 v2, 0x1f4
    add-long/2addr v0, v2
    iput-wide v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mSubmitDeadline:J
    invoke-virtual {p0}, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->run()V
    :handled
    const/4 v0, 0x1
    return v0
    :ignore
    const/4 v0, 0x0
    return v0
.end method

.method public run()V
    .locals 11
    invoke-static {}, Landroid/os/SystemClock;->uptimeMillis()J
    move-result-wide v0
    iget-wide v2, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mSubmitDeadline:J
    cmp-long v4, v0, v2
    if-gez v4, :done
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mInput:Lcom/android/launcher3/ExtendedEditText;
    invoke-virtual {v0}, Landroid/view/View;->isFocused()Z
    move-result v1
    if-eqz v1, :done
    invoke-virtual {v0}, Landroid/view/View;->hasWindowFocus()Z
    move-result v1
    if-eqz v1, :done
    invoke-virtual {v0}, Landroid/view/View;->isShown()Z
    move-result v1
    if-eqz v1, :done
    invoke-virtual {v0}, Landroid/widget/TextView;->getText()Ljava/lang/CharSequence;
    move-result-object v1
    invoke-static {v1}, Lcom/android/launcher3/Utilities;->trim(Ljava/lang/CharSequence;)Ljava/lang/String;
    move-result-object v1
    iget-object v2, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mQuery:Ljava/lang/String;
    invoke-virtual {v1, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :done
    iget-object v1, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mLauncher:Lcom/android/launcher3/views/ActivityContext;
    invoke-interface {v1}, Lcom/android/launcher3/views/ActivityContext;->getAppsView()Lcom/android/launcher3/allapps/ActivityAllAppsContainerView;
    move-result-object v1
    if-eqz v1, :done
    iget-object v2, v1, Lcom/android/launcher3/allapps/ActivityAllAppsContainerView;->mSearchRecyclerView:Lcom/android/launcher3/allapps/SearchRecyclerView;
    if-eqz v2, :done
    iget-boolean v3, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mResultsReady:Z
    if-eqz v3, :wait
    invoke-virtual {v2}, Landroidx/recyclerview/widget/RecyclerView;->hasPendingAdapterUpdates()Z
    move-result v3
    if-nez v3, :wait
    invoke-virtual {v2}, Landroid/view/View;->isShown()Z
    move-result v3
    if-eqz v3, :wait
    invoke-virtual {v2}, Landroid/view/ViewGroup;->getChildCount()I
    move-result v3
    if-nez v3, :find_app
    :wait
    invoke-virtual {v0, p0}, Landroid/view/View;->postOnAnimation(Ljava/lang/Runnable;)V
    return-void

    :find_app
    invoke-virtual {v1}, Lcom/android/launcher3/allapps/ActivityAllAppsContainerView;->getMainAdapterProvider()Lcom/android/launcher3/allapps/search/SearchAdapterProvider;
    move-result-object v1
    invoke-virtual {v1}, Lcom/android/launcher3/allapps/search/SearchAdapterProvider;->getHighlightedItem()Landroid/view/View;
    move-result-object v1
    const/4 v3, 0x0
    const v4, 0x7fffffff
    new-instance v5, Landroid/graphics/Rect;
    invoke-direct {v5}, Landroid/graphics/Rect;-><init>()V
    const/4 v6, 0x0
    const/4 v10, 0x0
    :scan
    invoke-virtual {v2}, Landroid/view/ViewGroup;->getChildCount()I
    move-result v7
    if-ge v6, v7, :launch
    invoke-virtual {v2, v6}, Landroid/view/ViewGroup;->getChildAt(I)Landroid/view/View;
    move-result-object v7
    invoke-virtual {v2, v7}, Landroidx/recyclerview/widget/RecyclerView;->getChildAdapterPosition(Landroid/view/View;)I
    move-result v8
    if-ltz v8, :next
    invoke-virtual {v7}, Landroid/view/View;->getTag()Ljava/lang/Object;
    move-result-object v9
    instance-of v0, v9, Lcom/android/launcher3/model/data/AppInfo;
    if-eqz v0, :next
    check-cast v9, Lcom/android/launcher3/model/data/AppInfo;
    invoke-virtual {v9}, Lcom/android/launcher3/model/data/AppInfo;->getIntent()Landroid/content/Intent;
    move-result-object v9
    if-eqz v9, :next
    invoke-virtual {v7}, Landroid/view/View;->isEnabled()Z
    move-result v9
    if-eqz v9, :next
    invoke-virtual {v7}, Landroid/view/View;->isClickable()Z
    move-result v9
    if-eqz v9, :next
    invoke-virtual {v7}, Landroid/view/View;->isShown()Z
    move-result v9
    if-eqz v9, :next
    invoke-virtual {v7, v5}, Landroid/view/View;->getGlobalVisibleRect(Landroid/graphics/Rect;)Z
    move-result v9
    if-eqz v9, :next
    invoke-virtual {v7}, Landroid/view/View;->getAlpha()F
    move-result v9
    const/4 v0, 0x0
    cmpg-float v9, v9, v0
    if-gtz v9, :visible
    const/4 v10, 0x1
    goto :next
    :visible
    if-ne v7, v1, :position
    move-object v3, v7
    goto :launch
    :position
    if-ge v8, v4, :next
    move-object v3, v7
    move v4, v8
    :next
    add-int/lit8 v6, v6, 0x1
    goto :scan
    :launch
    if-nez v3, :finish
    if-eqz v10, :finish
    iget-object v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mInput:Lcom/android/launcher3/ExtendedEditText;
    invoke-virtual {v0, p0}, Landroid/view/View;->postOnAnimation(Ljava/lang/Runnable;)V
    return-void
    :finish
    const-wide/16 v0, 0x0
    iput-wide v0, p0, Lcom/android/launcher3/allapps/search/AllAppsSearchBarController;->mSubmitDeadline:J
    if-eqz v3, :done
    invoke-virtual {v3}, Landroid/view/View;->performClick()Z
    :done
    return-void
''')
changes[target] = s

# Guard both the regular drawer and the taskbar callback before the original
# view touches its adapter. Zero-state search still accepts an empty query.
for file, field, exit_label in [
    (root / 'smali_classes13/app/lawnchair/allapps/AllAppsSearchInput.smali',
     'searchBarController', ':cond_2'),
    (folder / 'AppsSearchContainerLayout.smali', 'mSearchBarController', ':cond_0'),
]:
    s = file.read_text()
    owner = s.splitlines()[0].split()[-1]
    get_controller = f'    iget-object v0, p0, {owner}->{field}:{controller}'
    callback = method(s, 'onSearchResult(Ljava/lang/String;Ljava/util/ArrayList;)V')
    guard = '    if-eqz p2, ' + exit_label
    patched = replace(callback, guard, guard + '\n' + get_controller + f'''
    invoke-virtual {{v0, p1}}, {controller}->acceptSearchResults(Ljava/lang/String;)Z
    move-result v0
    if-eqz v0, {exit_label}''')
    s = replace(s, callback, patched)
    clear = method(s, 'clearSearchResult()V')
    start = clear.index('    .line ')
    s = replace(s, clear, clear[:start] + get_controller + '\n'
                + f'    invoke-virtual {{v0}}, {controller}->invalidateResults()V\n' + clear[start:])
    changes[file] = s

for path, text in changes.items():
    path.write_text(text)
    print('Search:', path.relative_to(root))
