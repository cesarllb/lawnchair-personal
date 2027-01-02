"""Use the selected stack page for clipping and recover missing providers on return."""
from pathlib import Path
import sys

HOST = "Lcom/android/launcher3/widget/LauncherAppWidgetHostView;"
CORNERS = "Lcom/android/launcher3/widget/RoundedCornerEnforcement;"
PAGER = "Lapp/lawnchair/stack/WidgetStackPager;"
HELPER = "Lapp/lawnchair/personal/StackPagerPage;"
VIEW = "Landroid/view/View;"
PENDING = f"{PAGER}->missingPages:Ljava/util/List;"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected stack host code at {old}")
    return text.replace(old, new)


def launcher(text):
    # Use the existing post from onWindowVisibilityChanged. The initial attach
    # already loads the stack, so only an existing pager needs the second path.
    field = f"    iget-object v0, p0, {HOST}->mStackPager:{PAGER}\n\n"
    text = once(text, field + "    if-nez v0, :cond_0", field + f"""    if-eqz v0, :new_stack
    invoke-virtual {{v0}}, {PAGER}->resumePages()V
    return-void
    :new_stack""")
    return once(text, "# direct methods\n", f"""# direct methods
.method static stackRoot({VIEW}){VIEW}
    .locals 1
    instance-of v0, p0, {HOST}
    if-eqz v0, :ordinary
    check-cast p0, {HOST}
    invoke-direct {{p0}}, {HOST}->hasStack()Z
    move-result v0
    if-eqz v0, :ordinary
    invoke-static {{p0}}, {HELPER}->visibleRoot(Landroid/view/ViewGroup;){VIEW}
    move-result-object v0
    return-object v0
    :ordinary
    return-object p0
.end method
""")


def corners(text):
    # A hidden sibling may be the only widget declaring android.R.id.background.
    # Limit both the ID search and the fallback to the visible page. For other
    # widgets v4 is the original host, including the stock first-child fallback.
    signature = f".method public static findBackground({VIEW}){VIEW}\n    .locals "
    text = once(text, signature + "4", signature + "5")
    search = f"    invoke-static {{p0, v0}}, {CORNERS}->findViewsWithId({VIEW}I)Ljava/util/List;"
    text = once(text, search, f"""    invoke-static {{p0}}, {HOST}->stackRoot({VIEW}){VIEW}
    move-result-object v4
    if-nez v4, :page_ready
    return-object v4
    :page_ready
    invoke-static {{v4, v0}}, {CORNERS}->findViewsWithId({VIEW}I)Ljava/util/List;""")
    fallback = "    .line 61\n    :cond_0\n"
    return once(text, fallback, fallback + f"""    if-eq v4, p0, :ordinary
    invoke-static {{v4}}, {CORNERS}->findUndefinedBackground({VIEW}){VIEW}
    move-result-object v1
    return-object v1
    :ordinary
""")


def pager(text):
    # VISIBLE <-> INVISIBLE doesn't normally request layout. Refresh the stock
    # enforced outline on selection-only changes, including swipes and TalkBack.
    selected = f"    invoke-direct {{p0, v0}}, {PAGER}->show(I)V"
    text = once(text, selected, selected + f"""
    iget-object v0, p0, {PAGER}->anchor:{HOST}
    invoke-virtual {{v0}}, {HOST}->requestLayout()V""")

    text = once(text, "# instance fields\n",
                "# instance fields\n.field private missingPages:Ljava/util/List;\n")
    reset = f"    iput-boolean v0, p0, {PAGER}->tracking:Z\n\n    .line 64"
    text = once(text, reset, f"    iput-object v0, p0, {PENDING}\n" + reset)
    # reload(): v2 is the original member list, v1 is this. Both remain live
    # after the loop. Every successful page was inserted before adding its view.
    loaded = f"    invoke-direct {{v1, v0}}, {PAGER}->show(I)V"
    text = once(text, loaded, loaded + f"""
    iget-object v0, v1, {PAGER}->pages:Ljava/util/LinkedHashMap;
    invoke-static {{v2, v0}}, {HELPER}->missing(Ljava/util/List;Ljava/util/Map;)Ljava/util/List;
    move-result-object v0
    iput-object v0, v1, {PENDING}""")
    return once(text, "# virtual methods\n", f"""# virtual methods
.method public final resumePages()V
    .locals 3
    iget-object v2, p0, {PENDING}
    if-eqz v2, :done
    iget-object v0, p0, {PAGER}->anchor:{HOST}
    iget v1, p0, {PAGER}->base:I
    invoke-static {{v0, v1, v2}}, {HELPER}->ready(Landroid/appwidget/AppWidgetHostView;ILjava/util/List;)Z
    move-result v0
    if-eqz v0, :done
    invoke-direct {{p0}}, {PAGER}->reload()V
    :done
    return-void
.end method
""")


def apply(root):
    widgets = root / "smali_classes10/com/android/launcher3/widget"
    stacks = root / "smali_classes12/app/lawnchair/stack"
    changes = [(widgets / "LauncherAppWidgetHostView.smali", launcher),
               (widgets / "RoundedCornerEnforcement.smali", corners),
               (stacks / "WidgetStackPager.smali", pager)]
    patched = [(file, transform(file.read_text())) for file, transform in changes]
    for file, text in patched:
        file.write_text(text)


if __name__ == "__main__":
    apply(Path(sys.argv[1]))
