"""Check the compiled search mode, labels and UI guards in a Personal APK."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


def method(code, name):
    _, found, rest = code.partition(name + ":(")
    assert found, name
    return rest.split("      catches ", 1)[0]


def check_modes(code):
    companion = "app.lawnchair.hotseat.HotseatMode$Companion."
    entries = method(code, companion + "values")
    assert re.findall(r"/hotseat/(\w+)Hotseat;\.INSTANCE:", entries) == [
        "Disabled", "Lawnchair", "Pill", "Quick", "GoogleSearch", "Widget",
    ]
    assert re.findall(r"const/4 v\d, #int (\d)", entries) == list("6012345")
    assert entries.count("aput-object") == 6
    decode = method(code, companion + "fromString")
    assert decode.index('"pill"') < decode.index("/PillHotseat;.INSTANCE:") < decode.index("sparse-switch")
    assert '"pill"' in method(code, "app.lawnchair.hotseat.PillHotseat.toString")
    assert decode.index('"quick"') < decode.index("/QuickHotseat;.INSTANCE:") < decode.index("sparse-switch")
    assert '"quick"' in method(code, "app.lawnchair.hotseat.QuickHotseat.toString")
    for name in ["Pill", "Quick", "Lawnchair"]:
        assert ".search_container_hotseat:I" in method(code, f"app.lawnchair.hotseat.{name}Hotseat.<init>")


def check_picker(code):
    owner = "app.lawnchair.ui.preferences.components.search.DockSearchPreferencesKt."
    title = method(code, owner + "HotseatModePreference$lambda$0$0$0")
    for label in ["Píldora de búsqueda", "Search pill", "Barra grande · Lawnchair", "Full bar · Lawnchair",
                  "Barra de accesos", "Shortcut bar"]:
        assert label in title, label
    # The extra wide preview must be hidden. Keep the provider group visible
    # and ensure the conditional skips the style group, including its title.
    row = method(code, owner + "DockSearchPreference$lambda$1")
    quick = row.split("instance-of v2, v1, Lapp/lawnchair/hotseat/QuickHotseat;")[1]
    quick, row = quick.split("instance-of v2, v1, Lapp/lawnchair/hotseat/PillHotseat;")
    assert quick.index(".startReplaceGroup:") < quick.index(".quickSettings:")
    assert "const/4 v1, #int 1" in quick and "const/4 v8, #int 0" in quick
    assert "const/16 v38, #int 0" in quick
    end = re.search(r"goto ([0-9a-f]+)", quick)[1]
    assert ".endReplaceGroup:" in row.split("|" + end + ":")[1].splitlines()[0]
    factory = method(code, owner + "quickSettings")
    assert factory.index("QuickBar;.settings:") < factory.index(".AndroidView:")
    assert ".fillMaxWidth:" in factory
    assert "QuickBar;.modeLabel:" in method(code, owner + "HotseatModePreference")
    preview = re.search(r"if-nez v38, ([0-9a-f]+)", row)[1]
    assert "|" + preview + ": const/16 v30, #int 0" in row
    pill = row.split("if-eqz v38, ")[1]
    branch = pill.split("|" + pill.split()[0] + ":")[0]
    assert "const/4 v8, #int 1" in branch and "const/16 v34, #int 0" in branch
    settings = method(code, owner + "DockSearchPreference$lambda$1$0$2")
    provider, style = settings.split("move-object/from16 v0, v40\n", 1)
    assert ".search_bar_settings:I" in provider
    target = re.search(r"if-eqz v0, ([0-9a-f]+)", style)[1]
    skipped, found, tail = style.partition("|" + target + ":")
    assert found and ".style:I" in skipped and ".PreferenceGroup-" in skipped
    assert tail.index(".startReplaceGroup:") < tail.index(".endReplaceGroup:")


def check_inflation(code):
    quick = code.split("instance-of v5, v0, Lapp/lawnchair/hotseat/QuickHotseat;")[1]
    quick, native = quick.split("instance-of v5, v0, Lapp/lawnchair/hotseat/PillHotseat;")
    assert "instance-of v8, v8, Lcom/android/launcher3/Launcher;" in quick
    assert "QuickBar;.<init>:(Landroid/content/Context;Z)V" in quick
    assert ".mQsb:Landroid/view/View;" in quick
    assert "PersonalSearchPill;.<init>:" in native and ".enableQsbOnHotseat:" in native


def check_search(code):
    target = method(code, "LawnQsbLayout.activateQuick")
    assert "AppSearch;.INSTANCE:" in target and ".onFinishInflate$lambda" in target
    assert ".getSearchProvider:" in method(code, "LawnQsbLayout.activatePill")


def check_shortcuts(code):
    assert "Tap any icon to edit the bar" not in code
    assert "QuickBarSummary;.describe:" in method(code, "QuickBarSettings.update")
    assert "QuickBarSettings$PreviewTap;.<init>:" in method(code, "QuickBar.attachEditor")
    touch = method(code, "QuickBarSettings$PreviewTap.onTouch")
    assert "QuickShortcuts;.edit:" in touch and "QuickShortcuts;.open:" not in touch
    assert ".getGlobalVisibleRect:" in method(code, "QuickBarSettings$PreviewTap.hit")
    google = method(code, "QuickShortcuts.google")
    assert google.index("Google;.createSearchIntent:") < google.index("Google;.createWebsiteIntent:")
    assert google.count(".startActivity:") == 2 and ".activateQuick:" not in google
    assert google.count(".setFlags:") == 2
    edit = method(code, "QuickShortcuts.edit")
    assert edit.index(".editable:") < edit.index("QuickEditor;.<init>:") < edit.index("QuickEditor;.present:")
    assert "PersonalPopup;.search:" in method(code, "QuickPicker.<init>")
    assert "QuickSystem;.list:" in method(code, "QuickPicker.load")
    assert "QuickPicker;.show:" in method(code, "QuickEditor.pick")
    assert "QuickWidgets;.configure:" in method(code, "QuickEditor.pick")
    move = method(code, "QuickEditor.move")
    assert move.index(".select:") < move.index(".moveTo:") < move.index(".refresh:")
    assert "QuickReorder;.<init>:" in method(code, "QuickEditor.bar")
    gesture = method(code, "QuickReorder.onTouchEvent")
    assert ".hit:" in gesture and ".reset:" in gesture and ".performClick:" in gesture
    assert "QuickReorder$Drop;.move:" in gesture and ".shift:" in gesture
    assert "QuickGrid;.shifted:" in method(code, "QuickReorder.shift")
    assert "QuickDraft;.resize:" in code and "QuickDraft;.count:" in code
    assert "slot_count" in code and "slot_order" in code
    assert "QuickShortcuts;.google:" in method(code, "QuickShortcuts.open")
    assert "QuickShortcuts;.count:" in method(code, "QuickBar$Shortcut.bind")
    assert "Google;.getIcon:" in method(code, "QuickBar$Glyph.reset")
    assert "Google pinned" not in code and "Google stays pinned" not in code
    assert ".nextAlarm:" in method(code, "QuickEditor.select")
    assert ".getNextAlarmClock:" in code and ".getTriggerTime:" in code
    assert "QuickIntents;.open:" in method(code, "QuickEditor.testAlarm")
    assert "QuickDraft;.logical:" in method(code, "QuickShortcuts.logical")
    assert "QuickShortcuts;.logical:" in method(code, "QuickBar$Shortcut.bind")
    assert "QuickShortcuts;.logical:" in method(code, "QuickShortcuts.open")
    clock = method(code, "QuickIntents.alarms")
    assert ".queryIntentActivities:" in clock and ".setClassName:" in clock
    assert "android.intent.action.QUICK_CLOCK" not in code and "android.settings.DATE_SETTINGS" not in code
    dispatch = method(code, "QuickShortcuts.open")
    assert "QuickShortcuts;.launch:" in dispatch
    launch = method(code, "QuickShortcuts.launch")
    assert launch.index(".getUserForSerialNumber:") < launch.index(".startMainActivity:")
    assert ".activateQuick:" in dispatch and "QuickWidgets;.show:" in dispatch
    assert "QuickIntents;.open:" in dispatch and "QuickSystem;.launch:" in launch
    assert "QuickShortcuts;.edit:" in dispatch
    assert "QuickPanels;.controls:" in dispatch
    assert "QuickPanels;.icons:" in method(code, "QuickEditor.chooseIcon")
    controls = method(code, "QuickControl.resolve")
    assert controls.index(".queryIntentActivities:") < controls.index(".setClassName:") < controls.index(".startActivity:")
    assert "QuickControl;.open:" in code and "QuickControl;.available:" in code
    listing = method(code, "QuickSystem.list")
    assert listing.index(".hasShortcutHostPermission:") < listing.index(".getProfiles:")
    assert listing.index(".active:") < listing.index(".getShortcuts:") < listing.index(".isEnabled:")
    assert "QuickAction;.shortcut:" in listing
    resolve = method(code, "QuickSystem.resolve")
    icon = method(code, "QuickSystem.icon")
    assert ".getShortcutBadgedIconDrawable:" in icon and ".getBadgedIcon:" in icon and ".icon:" in resolve
    assert resolve.index(".setPackage:") < resolve.index(".setShortcutIds:") < resolve.index(".getShortcuts:")
    start = method(code, "QuickSystem.launch")
    assert start.index(".getUserForSerialNumber:") < start.index(".active:") < start.index(".startShortcut:")
    assert ".hasShortcutHostPermission:" in start and ".pinShortcuts:" not in code
    assert "QuickSystem;.list:" in code and "QuickSystem;.resolve:" in code
    save = method(code, "QuickShortcuts.save")
    assert save.index(".editable:") < save.index(".unchangedSinceOpen:") < save.index(".putString:") < save.index(".apply:")
    assert save.count(".apply:") == 1 and "QuickDraft;.group:" in save
    assert "QuickDraft;.iconKey:" in save and "QuickDraft;.icon:" in save
    assert ".canEdit$lawnchair:" in method(code, "QuickShortcuts.editable")
    assert ".getBadgedIcon:" in code
    binding = method(code, "QuickBar$Shortcut.bind")
    assert "QuickWidgets;.count:" in binding and "QuickShortcuts;.resolveGroup:" in binding
    assert "QuickShortcuts;.icon:" in binding and "QuickBar$Glyph;.display:" in binding
    assert "QuickDraft;.icon:" in method(code, "QuickEditor.refresh")
    assert "QuickMark;.path:" in method(code, "QuickBar$Glyph.mark")
    assert "QuickDeck;.load:" in code
    provider = method(code, "QuickDeck.load")
    assert provider.index("QuickSystem;.active:") < provider.index(".getApplicationInfo:") < provider.index(".getUserBadgedIcon:")
    assert "QuickDeck;.stack:" in provider and ".startListening:" not in provider
    assert "Canvas;.rotate:" in method(code, "QuickDeck.stack")
    assert "QuickBar$Glyph;.count:" in method(code, "QuickBar$Glyph.onDraw")
    assert "QuickSystem;.active:" in code and ".loadIcon:" in code
    for callback in ["register", "unregister"]:
        assert f".{callback}OnSharedPreferenceChangeListener:" in code


if __name__ == "__main__":
    tool = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        for index, check in [(13, check_modes), (12, check_picker), (7, check_inflation),
                             (18, check_search), (25, check_shortcuts)]:
            dex = apk.extract(f"classes{index}.dex", tmp)
            check(subprocess.check_output([tool, "-d", dex], encoding="utf-8", errors="replace"))
    print("Search modes, preview, system shortcuts, profiles, popup routes and Google fallback verified in DEX 7/12/13/18/25")
