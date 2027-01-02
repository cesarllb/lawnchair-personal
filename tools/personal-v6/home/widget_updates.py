"""Keep workspace widget callbacks in sync across app transitions (DEX 10)."""
from pathlib import Path
import sys

PKG = "Lcom/android/launcher3/widget/"
HOST = PKG + "LauncherAppWidgetHostView;"
HOLDER = PKG + "LauncherWidgetHolder;"
HELPER = "Lapp/lawnchair/personal/WidgetUpdates"
TIMER = f"{HOST}->mWidgetUpdates:{HELPER};"
DEADLINE = f"{HOST}->mDeferUpdatesUntilMillis:J"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected widget code at {old!r}")
    return text.replace(old, new)


def call(action, register="v0"):
    return (f"    iget-object {register}, p0, {TIMER}\n"
            f"    invoke-virtual {{{register}}}, {HELPER};->{action}()V\n")


def host(text):
    text = once(text, "# interfaces\n", f"# interfaces\n.implements {HELPER}$Target;\n")
    text = once(text, "# instance fields\n",
                f"# instance fields\n.field private final mWidgetUpdates:{HELPER};\n")
    init = f"    invoke-direct {{p0, p1}}, {PKG}BaseLauncherAppWidgetHostView;-><init>(Landroid/content/Context;)V"
    text = once(text, init, init + f"""
    new-instance v0, {HELPER};
    invoke-direct {{v0, p0}}, {HELPER};-><init>(Landroid/appwidget/AppWidgetHostView;)V
    iput-object v0, p0, {TIMER}""")

    # Preserve the stock endDeferringUpdates path, including explicit null updates.
    # Never schedule from onViewAdded/onViewRemoved (stack changes also call them).
    update = ".method public updateAppWidget(Landroid/widget/RemoteViews;)V\n    .locals "
    text = once(text, update + "2", update + "3")
    deferred = "    .line 175\n    return-void\n\n    .line 178\n    :cond_2\n"
    text = once(text, deferred, f"""    iget-object v0, p0, {TIMER}
    iget-wide v1, p0, {DEADLINE}
    invoke-virtual {{v0, v1, v2}}, {HELPER};->pending(J)V
""" + deferred + call("cancel"))
    begin = f"    iput-wide v0, p0, {DEADLINE}\n\n    .line 245"
    text = once(text, begin, f"""    iput-wide v0, p0, {DEADLINE}
    iget-object v2, p0, {TIMER}
    invoke-virtual {{v2, v0, v1}}, {HELPER};->extend(J)V
    .line 245""")
    end = ".method public endDeferringUpdates()V\n    .locals 2\n"
    text = once(text, end, end + call("cancel"))

    for attached, action in ((True, "resume"), (False, "pause")):
        flag = (f"    const/4 v0, 0x{int(attached)}\n\n"
                f"    iput-boolean v0, p0, {HOST}->mIsAttachedToWindow:Z\n")
        text = once(text, flag, flag + call(action))
    visibility = f"    invoke-super {{p0, p1}}, {PKG}BaseLauncherAppWidgetHostView;->onWindowVisibilityChanged(I)V\n"
    text = once(text, visibility, visibility + "    if-nez p1, :widget_hidden\n"
                + call("resume") + "    goto :widget_checked\n    :widget_hidden\n"
                + call("pause") + "    :widget_checked\n")

    # A recycled view must not replay an earlier binding's artwork or metadata.
    bind = f"    invoke-super {{p0, p1, p2}}, {PKG}BaseLauncherAppWidgetHostView;->setAppWidget(ILandroid/appwidget/AppWidgetProviderInfo;)V"
    text = once(text, bind, call("cancel") + f"""    const-wide/16 v0, 0x0
    iput-wide v0, p0, {DEADLINE}
    const/4 v0, 0x0
    iput-object v0, p0, {HOST}->mLastRemoteViews:Landroid/widget/RemoteViews;
    iput-boolean v0, p0, {HOST}->mReapplyOnResumeUpdates:Z
""" + bind)
    return text


def holder(text):
    # Keep the atomic flag writes at the original call site. Perform just the
    # decision on UI_HELPER, where LooperExecutor.execute runs start/stop inline.
    source = '.source "LauncherWidgetHolder.java"'
    text = once(text, source, source + f"\n.implements {HELPER}$Listener;")
    start = text.index("    .line 562\n    :goto_0\n", text.index(".method setShouldListenFlag(IZ)V"))
    old = text[start:text.index(".end method", start)]
    for op in ("isListening()Z", "shouldListen(I)Z", "startListening()V", "stopListening()V"):
        if old.count(f"{HOLDER}->{op}") != 1:
            raise ValueError("Unexpected widget listener policy")
    return once(text, old, f"""    :goto_0
    invoke-static {{}}, {PKG}ListenableAppWidgetHost;->getWidgetHolderExecutor()Lcom/android/launcher3/util/LooperExecutor;
    move-result-object v0
    iget-object v1, p0, {HOLDER}->mFlags:Ljava/util/concurrent/atomic/AtomicInteger;
    invoke-static {{v0, v1, p0}}, {HELPER};->reconcile(Ljava/util/concurrent/Executor;Ljava/util/concurrent/atomic/AtomicInteger;{HELPER}$Listener;)V
    return-void
.end method

.method public final wantsWidgetUpdates(I)Z
    .locals 1
    invoke-virtual {{p0, p1}}, {HOLDER}->shouldListen(I)Z
    move-result v0
    return v0
""")


def apply(root):
    folder = root / "smali_classes10/com/android/launcher3/widget"
    view = folder / "LauncherAppWidgetHostView.smali"
    manager = folder / "LauncherWidgetHolder.smali"
    updated_view = host(view.read_text())
    updated_manager = holder(manager.read_text())
    view.write_text(updated_view)
    manager.write_text(updated_manager)


if __name__ == "__main__":
    apply(Path(sys.argv[1]))
