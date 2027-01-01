"""Keep saved preferences but skip their effects when the target is inactive."""
from pathlib import Path
import sys


VISUAL = "Lapp/lawnchair/ui/preferences/visual/"
COMPOSER = "Landroidx/compose/runtime/Composer;"
PREFS = "Lapp/lawnchair/preferences2/PreferenceManager2;"
PREF = "Lcom/patrykmichalik/opto/core/PreferenceImpl;"
STATE = "Lapp/lawnchair/SearchBarStateHandler;"
APPS = "Lcom/android/launcher3/allapps/ActivityAllAppsContainerView;"
TAP = "LawnQsbLayout$onFinishInflate$1$1$1$1$actions$1$1$1"


def once(text, marker, replacement):
    if text.count(marker) != 1:
        raise ValueError(f"Unexpected Personal v6 code at {marker!r}")
    return text.replace(marker, replacement)


def experimental(text):
    # LauncherRootView only sets up legacy wallpaper blur when home.mode == 0.
    # Read the same observable style as Drawer and Folder preferences, so the
    # branch updates on return from SurfaceEditor. Each gets its own slot group.
    start = "    .line 95\n    if-eqz v1, :cond_2"
    end = """    invoke-static {}, Landroidx/compose/runtime/ComposerKt;->isTraceInProgress()Z

    move-result v4

    if-eqz v4, :cond_6"""
    native = text[text.index(start):text.index(end, text.index(start))]
    if "->wallpaper_blur:I" not in native or native.count("->ExpandAndShrink(") != 2:
        raise ValueError("Unexpected experimental wallpaper controls")
    branch = f"""    sget-object v3, {VISUAL}SurfaceEffects;->INSTANCE:{VISUAL}SurfaceEffects;
    const-string v4, "home"
    const/16 v5, 0x36
    invoke-virtual {{v3, v4, v9, v5}}, {VISUAL}SurfaceEffects;->current(Ljava/lang/String;{COMPOSER}I){VISUAL}Finish;
    move-result-object v3
    invoke-virtual {{v3}}, {VISUAL}Finish;->getMode()I
    move-result v3
    if-eqz v3, :home_native_blur

    const v3, 0x2c81b6e1
    invoke-interface {{v9, v3}}, {COMPOSER}->startReplaceGroup(I)V
    const/4 v5, 0x6
    invoke-static {{v4, v9, v5}}, {VISUAL}IllustrationKt;->EffectLink(Ljava/lang/String;{COMPOSER}I)V
    goto/16 :home_blur_done

    :home_native_blur
    const v3, 0x2c81b6e2
    invoke-interface {{v9, v3}}, {COMPOSER}->startReplaceGroup(I)V
{native}    :home_blur_done
    invoke-interface {{v9}}, {COMPOSER}->endReplaceGroup()V

"""
    return once(text, native, branch)


def skip_hidden(reg, owner, target):
    # Reuse the same cached DataStore read as ActivityAllAppsContainerView.
    return f"""
    iget-object {reg}, p0, {owner}:{PREFS}
    invoke-virtual {{{reg}}}, {PREFS}->getHideAppDrawerSearchBar(){PREF}
    move-result-object {reg}
    invoke-static {{{reg}}}, Lapp/lawnchair/preferences2/PreferenceCacheExtensionsKt;->firstCached({PREF})Ljava/lang/Object;
    move-result-object {reg}
    check-cast {reg}, Ljava/lang/Boolean;
    invoke-virtual {{{reg}}}, Ljava/lang/Boolean;->booleanValue()Z
    move-result {reg}
    if-nez {reg}, {target}"""


def keyboard(text):
    # Gate only automatic keyboard entry, animated and non-animated. Keep
    # manual search, focus changes and keyboard dismissal paths untouched.
    for prefix, end in [("    const/4 v1, 0x0\n\n", ":cond_2"), ("", ":cond_0")]:
        marker = f"    iget-boolean v0, p0, {STATE}->autoShowKeyboard:Z\n\n{prefix}    if-eqz v0, {end}"
        text = once(text, marker, marker + skip_hidden("v0", STATE + "->preferenceManager2", end))
    return text


def header(text):
    # With profile tabs, updateHeaderScroll still runs even with no search box.
    marker = "    if-eqz v8, :cond_a\n\n    .line 938"
    guard = f"""    if-eqz v8, :cond_a
    invoke-direct {{p0}}, {APPS}->isAppDrawerSearchBarHidden()Z
    move-result v8
    if-nez v8, :cond_a

    .line 938"""
    return once(text, marker, guard)


def shortcut(text):
    # When matching the dock's actions was enabled before hiding drawer
    # search, use the user's normal provider instead of focusing a GONE view.
    marker = "    if-eqz v1, :cond_2\n\n    .line 110"
    if "->getMatchHotseatQsbStyle()" not in text or ":cond_2\n    iget-object v1, p0," not in text:
        raise ValueError("Unexpected dock search provider branch")
    owner = f"Lapp/lawnchair/qsb/{TAP};->$prefs2"
    return once(text, marker, "    if-eqz v1, :cond_2" +
                skip_hidden("v1", owner, ":cond_2") + "\n\n    .line 110")


def apply(root):
    paths = {
        "smali_classes14/app/lawnchair/ui/preferences/destinations/ExperimentalFeaturesPreferencesKt.smali": experimental,
        "smali_classes17/app/lawnchair/SearchBarStateHandler.smali": keyboard,
        "smali_classes17/com/android/launcher3/allapps/ActivityAllAppsContainerView.smali": header,
        f"smali_classes18/app/lawnchair/qsb/{TAP}.smali": shortcut,
    }
    changes = {root / path: patch((root / path).read_text()) for path, patch in paths.items()}
    for file, text in changes.items():
        file.write_text(text)
        print("Home preferences:", file.relative_to(root))


if __name__ == "__main__":
    apply(Path(sys.argv[1]))
