"""Offer Phone favorites through the native swipe-up recognizer (DEX 9)."""
from pathlib import Path
import sys

LISTENER = "smali_classes9/app/lawnchair/gestures/IconGestureListener.smali"
PHONE = "Lapp/lawnchair/personal/PhoneFavorites;"
PEEK = "Lapp/lawnchair/peek/PeekWidgets;"
VIEW = "Landroid/view/View;"
CHECK = f"{PHONE}->swipeEnabled({VIEW})Z"
SHOW = f"{PHONE}->showSwipe({VIEW})Z"


def once(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f"Unexpected icon gesture code at {old}")
    return source.replace(old, new)


def patch(source):
    for method in ("public final hasAnyGestureConfigured", "private final hasGestureConfigured",
                   "private final handleGesture"):
        start = source.index(".method " + method + "(")
        end = source.index(".end method", start)
        body = source[start:end]
        dispatch = method.endswith(" handleGesture")
        view = "v3" if dispatch else "v1"
        widget = (f"    invoke-virtual {{v0, {view}}}, {PEEK}->hasSwipeWidget({VIEW})Z"
                  "\n\n    move-result v0")
        if ":personal_swipe" in body or (not method.startswith("public")
                                         and "->SWIPE_UP:" not in body[:body.index(widget)]):
            raise ValueError(f"Unexpected swipe-up branch in {method}")
        if dispatch:
            # v4 is free on the native SWIPE_UP branch. Keep the user's choice
            # across the original animation and haptic, even with a saved widget.
            point = widget + "\n\n    if-eqz v0, :cond_0"
            play = f"    invoke-virtual {{v0, v2, v3}}, {PEEK}->showForIcon(Lcom/android/launcher3/Launcher;{VIEW})V"
            if ".locals 9" not in body or "v4" in body[body.index(widget):body.index(play)]:
                raise ValueError("Unexpected swipe-up registers")
            body = once(body, point, f"""    invoke-static {{v3}}, {CHECK}
    move-result v4
    if-nez v4, :personal_swipe
{point}
    :personal_swipe""")
            # Consume a recognized swipe even if the profile disappears while
            # opening favorites. Never reveal a dormant widget or click the app.
            body = once(body, play, f"""    if-eqz v4, :personal_widget
    invoke-static {{v3}}, {SHOW}
    return v1
    :personal_widget
    invoke-static {{v2, v3}}, Lapp/lawnchair/personal/WidgetWindow;->showForIcon(Lcom/android/launcher3/Launcher;{VIEW})V""")
        else:
            # Vertical global gestures and the drawer already ask this listener
            # about configured icon swipes before intercepting the DOWN event.
            body = once(body, widget, widget + f"""
    if-nez v0, :personal_swipe
    invoke-static {{v1}}, {CHECK}
    move-result v0
    :personal_swipe""")
        source = source[:start] + body + source[end:]
    return source


def apply(root):
    listener = root / LISTENER
    listener.write_text(patch(listener.read_text()))


if __name__ == "__main__":
    apply(Path(sys.argv[1]))
