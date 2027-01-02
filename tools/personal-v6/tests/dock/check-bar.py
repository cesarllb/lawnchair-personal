"""Verify the settings row reflects the live order, not hidden or stale widget slots."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

src = Path(__file__).resolve().parents[2] / "dock/java/app/lawnchair/personal"
with TemporaryDirectory() as directory:
    test = Path(directory, "BarTest.java")
    test.write_text('''package app.lawnchair.personal;
import java.util.*;
public class BarTest {
    public static void main(String[] args) {
        Map<String, String> prefs = new HashMap<>();
        prefs.put("slot_order","70123456");
        prefs.put("slot_7","WIDGETS");
        prefs.put("slot_2","WIDGETS");
        prefs.put("slot_1","CLOCK");
        prefs.put("slot_0","ADD");
        prefs.put("slot_count","1");
        QuickDraft draft = new QuickDraft(prefs::get, 0);
        assert QuickBarSummary.describe(draft,true).equals("1 espacio · 1 grupo de widgets");
        draft.resize(4);
        assert QuickBarSummary.describe(draft,false).equals("4 slots · 2 widget groups");
        draft.resize(3);
        draft.select(0); draft.moveTo(2);
        assert QuickBarSummary.describe(draft,true).equals("3 espacios · 1 grupo de widgets");
        draft.resize(2);
        assert QuickBarSummary.describe(draft,false).equals("2 slots · 1 free");
        draft.select(1); draft.moveTo(0);
        draft.resize(1);
        assert QuickBarSummary.describe(draft,true).equals("1 espacio · Orden e iconos");
        assert prefs.get("slot_order").equals("70123456");
    }
}
''')
    run(["javac", "-d", directory, test, *(src / (name + ".java")
        for name in ["QuickBarSummary", "QuickDraft", "QuickAction"])], check=True)
    run(["java", "-ea", "-cp", directory, "app.lawnchair.personal.BarTest"], check=True)
    print("Shortcut summary in two locales: hidden positions, resize, reorder and widget counts OK")
