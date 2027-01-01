"""Check the assembled navigation and save guards. Run with an APK or classes16.dex."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


def disassemble(source):
    tool = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"
    with tempfile.TemporaryDirectory() as tmp:
        if zipfile.is_zipfile(source):
            with zipfile.ZipFile(source) as apk:
                source = apk.extract("classes16.dex", tmp)
        return subprocess.check_output([tool, "-d", source], encoding="utf-8", errors="replace")


def method(dump, name):
    _, found, rest = dump.partition(" app.lawnchair.ui.preferences.visual." + name)
    assert found, name
    return rest.split("      catches ", 1)[0]


def ordered(code, *tokens):
    for token in tokens:
        _, found, code = code.partition(token)
        assert found, token


def check(dump):
    # Dock must open a new activity. Other chips must retain their callback.
    row = method(dump, "SurfaceEditor.Editor$lambda$26:")
    ordered(row, '"dock"', ".equals:", "if-eqz", "IllustrationKt$$ExternalSyntheticLambda0;",
            "goto ", "SurfaceEditor$$ExternalSyntheticLambda11;", ".updateRememberedValue:")
    ordered(method(dump, "IllustrationKt.EffectLink$lambda$0$0:"), "SurfaceEditor$Companion;.show:")
    ordered(method(dump, "SurfaceEditor$Companion.show:(Landroid/content/Context;Ljava/lang/String;)"),
            ".redirectDock:", "if-eqz", "return-void", "new-instance", ".startActivity:")
    ordered(method(dump, "SurfaceEditor.redirectDock:"), '"dock"', ".equals:", "if-eqz",
            "navigation/Dock;.INSTANCE:", "PreferenceActivity;.createIntent:", ".startActivity:")
    ordered(method(dump, "SurfaceEditor.onCreate:"), '"area"', ".getStringExtra:", ".redirectDock:",
            "if-eqz", ".finish:", "return-void", ".setContent$default:")
    assert "redirectDock:" not in method(dump, "SurfaceEditor.onResume:")
    assert '" ↗"' in row + method(dump, "SurfaceEditor.Editor$lambda$26$0$1$0$0$1:")
    assert dump.count("ComposableSingletons$SurfaceEditorKt;.copyLabel:") == 3

    # The Dock guard must jump past all three writes, even for a bulk copy.
    change = method(dump, "SurfaceEditor.Editor$change:")
    guarded = change.split('v9, "dock"', 1)[1]
    target = re.search(r"if-nez v9, ([0-9a-f]+)", guarded)[1]
    skipped, found, rest = guarded.partition("|" + target + ":")
    assert found and skipped.count("aput ") == 3
    ordered(skipped, ".equals:", "if-nez v9,", "if-nez v15,", ".getMode:", ".getOpacity:", ".getRadius:")
    ordered(rest, "move v3, v6", "goto ")
    # Apply must not restore the old dock triple after returning from Dock.
    ordered(method(dump, "SurfaceEditor.Editor$lambda$26$0$0$1$0:"),
            "Map;.put:", "DrawerToggle;.save:", 'v2, "dock"', "{v5, v2}, Ljava/util/Map;.remove:",
            "{v0, v1, v5}, Lapp/lawnchair/ui/preferences/visual/SurfaceEffects;.save:")


if __name__ == "__main__":
    check(disassemble(sys.argv[1]))
    print("Dock navigation, draft and save guards verified in DEX 16")
