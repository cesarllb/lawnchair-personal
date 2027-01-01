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
        "Disabled", "Lawnchair", "Pill", "GoogleSearch", "Widget",
    ]
    assert re.findall(r"const/4 v\d, #int (\d)", entries) == list("501234")
    assert entries.count("aput-object") == 5
    decode = method(code, companion + "fromString")
    assert decode.index('"pill"') < decode.index("/PillHotseat;.INSTANCE:") < decode.index("sparse-switch")
    assert '"pill"' in method(code, "app.lawnchair.hotseat.PillHotseat.toString")
    for name in ["Pill", "Lawnchair"]:
        assert ".search_container_hotseat:I" in method(code, f"app.lawnchair.hotseat.{name}Hotseat.<init>")


def check_picker(code):
    owner = "app.lawnchair.ui.preferences.components.search.DockSearchPreferencesKt."
    title = method(code, owner + "HotseatModePreference$lambda$0$0$0")
    for label in ["Píldora de búsqueda", "Search pill", "Barra grande · Lawnchair", "Full bar · Lawnchair"]:
        assert label in title, label
    # The extra wide preview must be hidden. Keep the provider group visible
    # and ensure the conditional skips the style group, including its title.
    row = method(code, owner + "DockSearchPreference$lambda$1")
    row = row.split("instance-of v2, v1, Lapp/lawnchair/hotseat/PillHotseat;")[1]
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


if __name__ == "__main__":
    tool = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        for index, check in [(13, check_modes), (12, check_picker)]:
            dex = apk.extract(f"classes{index}.dex", tmp)
            check(subprocess.check_output([tool, "-d", dex], encoding="utf-8", errors="replace"))
    print("Search modes, labels, preview and style guards verified in DEX 12 and 13")
