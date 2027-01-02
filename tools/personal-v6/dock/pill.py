"""Construct the search pill in the existing hotseat and reuse v6's normal actions."""
from pathlib import Path
import sys


root = Path(sys.argv[1])
host = root / "smali_classes7/com/android/launcher3/Hotseat.smali"
search = root / "smali_classes18/app/lawnchair/qsb/LawnQsbLayout.smali"
HOTSEAT = "Lcom/android/launcher3/Hotseat;"
PILL = "Lapp/lawnchair/personal/PersonalSearchPill;"
QSB = "Lapp/lawnchair/qsb/LawnQsbLayout;"
COMPANION = "Lapp/lawnchair/qsb/LawnQsbLayout$Companion;"
PROVIDER = "Lapp/lawnchair/qsb/providers/QsbSearchProvider;"
PREFS = "Lapp/lawnchair/preferences2/PreferenceManager2;"
CONTEXT = "Landroid/content/Context;"
LAUNCHER = "Lcom/android/launcher3/Launcher;"
# v0 is the resolved mode, including the disabled dock and unavailable provider
# fallback. Keep the native inflation path byte-for-byte for all other modes.
marker = "    invoke-static {}, Lcom/android/launcher3/Flags;->enableQsbOnHotseat()Z"
text = host.read_text()
if text.count(marker) != 1 or text.count("    .line 186\n    :goto_0") != 1:
    raise ValueError("Unexpected Hotseat inflation")
text = text.replace(marker, f"""    instance-of v5, v0, Lapp/lawnchair/hotseat/QuickHotseat;
    if-eqz v5, :try_pill
    new-instance v5, Lapp/lawnchair/personal/QuickBar;
    iget-object v8, p0, {HOTSEAT}->mActivity:Lcom/android/launcher3/views/ActivityContext;
    instance-of v8, v8, {LAUNCHER}
    invoke-direct {{v5, p1, v8}}, Lapp/lawnchair/personal/QuickBar;-><init>({CONTEXT}Z)V
    iput-object v5, p0, {HOTSEAT}->mQsb:Landroid/view/View;
    goto :goto_0
    :try_pill
    instance-of v5, v0, Lapp/lawnchair/hotseat/PillHotseat;
    if-eqz v5, :native_qsb
    new-instance v5, {PILL}
    sget v6, Lcom/android/launcher3/R$string;->dock_edit_search:I
    sget v7, Lcom/android/launcher3/R$string;->dock_edit_title:I
    iget-object v8, p0, {HOTSEAT}->mActivity:Lcom/android/launcher3/views/ActivityContext;
    instance-of v8, v8, {LAUNCHER}
    invoke-direct {{v5, p1, v6, v7, v8}}, {PILL}-><init>({CONTEXT}IIZ)V
    iput-object v5, p0, {HOTSEAT}->mQsb:Landroid/view/View;
    goto :goto_0
    :native_qsb
""" + marker)

# Resolve the current provider on each tap, so changing it doesn't need a new
# View. Use the same coroutine and the same hidden-bar guard as the wide bar.
bar = search.read_text()
tap = f"onFinishInflate$lambda$0$0$0$0$5$0({CONTEXT}{PREFS}{PROVIDER})Lkotlin/Unit;"
if bar.count(".method private static final " + tap) != 1 or "activatePill(" in bar:
    raise ValueError("Unexpected LawnQsbLayout search action")
bar += f"""
.method public static final activateQuick({CONTEXT})V
    .locals 2
    invoke-static {{p0}}, {PREFS}->getInstance({CONTEXT}){PREFS}
    move-result-object v0
    sget-object v1, Lapp/lawnchair/qsb/providers/AppSearch;->INSTANCE:Lapp/lawnchair/qsb/providers/AppSearch;
    invoke-static {{p0, v0, v1}}, {QSB}->{tap}
    return-void
.end method

.method public static final activatePill({CONTEXT}Z)V
    .locals 3
    if-eqz p1, :search
    invoke-static {{p0}}, Lapp/lawnchair/LawnchairLauncherKt;->getLauncher({CONTEXT})Lapp/lawnchair/LawnchairLauncher;
    move-result-object v0
    invoke-static {{v0}}, Lapp/lawnchair/hotseat/DockEditor;->show({LAUNCHER})V
    return-void
    :search
    invoke-static {{p0}}, {PREFS}->getInstance({CONTEXT}){PREFS}
    move-result-object v0
    sget-object v1, {QSB}->Companion:{COMPANION}
    invoke-virtual {{v1, p0, v0}}, {COMPANION}->getSearchProvider({CONTEXT}{PREFS}){PROVIDER}
    move-result-object v2
    invoke-static {{p0, v0, v2}}, {QSB}->{tap}
    return-void
.end method
"""
host.write_text(text)
search.write_text(bar)
