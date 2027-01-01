"""Append Gaussian Splatting and Orbit to Personal v6's Studio picker and LC1 designs."""
from pathlib import Path
import sys


STUDIO = Path("smali_classes11/app/lawnchair/studio")
ART = "Lapp/lawnchair/studio/Art;"
CANVAS = "Lapp/lawnchair/studio/StudioCanvasKt;"
DESIGN = "Lapp/lawnchair/studio/Design;"
TEXT = "(ILandroidx/compose/runtime/Composer;I)Ljava/lang/String;"
STRING = "Landroidx/compose/ui/res/StringResources_androidKt;->stringResource" + TEXT


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Expected one v6 selector match for {old!r}")
    return text.replace(old, new)


def append_pattern(text):
    # Keep the ordinals of all saved patterns. The Kotlin metadata string
    # table gains entries 11 (SPLATS) and 12 (ORBIT). The module moves to 13.
    text = once(text, r"\u0008\n\u0008\u0086", r"\u0008\u000c\u0008\u0086")
    text = once(text, r"j\u0002\u0008\n\u00a8\u0006\u000b",
                r"j\u0002\u0008\nj\u0002\u0008\u000bj\u0002\u0008\u000c\u00a8\u0006\r")
    text = once(text, '        "DOODLE",', '        "DOODLE",\n        "SPLATS",\n        "ORBIT",')
    text = once(text, "# direct methods",
                f".field public static final enum SPLATS:{ART}\n\n"
                f".field public static final enum ORBIT:{ART}\n\n# direct methods")
    text = once(text, ".locals 7", ".locals 9")
    text = once(text, "filled-new-array/range {v0 .. v6}, [" + ART,
                f"sget-object v7, {ART}->SPLATS:{ART}\n"
                f"    sget-object v8, {ART}->ORBIT:{ART}\n"
                "    filled-new-array/range {v0 .. v8}, [" + ART)
    init = f"    sput-object v0, {ART}->DOODLE:{ART}"
    return once(text, init, init + f"""

    new-instance v0, {ART}
    const-string v1, "SPLATS"
    const/4 v2, 0x7
    invoke-direct {{v0, v1, v2}}, {ART}-><init>(Ljava/lang/String;I)V
    sput-object v0, {ART}->SPLATS:{ART}

    new-instance v0, {ART}
    const-string v1, "ORBIT"
    const/16 v2, 0x8
    invoke-direct {{v0, v1, v2}}, {ART}-><init>(Ljava/lang/String;I)V
    sput-object v0, {ART}->ORBIT:{ART}""")


# The kit preserves the original binary resources. Negative IDs are local
# to Studio and are resolved before reaching Android's resource lookup.
# Only the thumbnail and its width measurement use the two-line title.
LABELS = r"""
.method private static studioTileLabel(ILandroidx/compose/runtime/Composer;I)Ljava/lang/String;
    .locals 1
    const/4 v0, -0x1
    if-ne p0, v0, :normal
    const-string v0, "Gaussian\nSplatting 3D"
    return-object v0
    :normal
    invoke-static {p0, p1, p2}, Lapp/lawnchair/studio/StudioCanvasKt;->studioLabel(ILandroidx/compose/runtime/Composer;I)Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method

.method public static studioLabel(ILandroidx/compose/runtime/Composer;I)Ljava/lang/String;
    .locals 2
    const/4 v0, -0x1
    if-ne p0, v0, :localized
    const-string v0, "Gaussian Splatting 3D"
    return-object v0
    :localized
    if-gez p0, :normal
    const/4 v0, -0x4
    if-lt p0, v0, :normal
    invoke-static {}, Landroidx/compose/ui/platform/AndroidCompositionLocals_androidKt;->getLocalConfiguration()Landroidx/compose/runtime/ProvidableCompositionLocal;
    move-result-object v0
    invoke-interface {p1, v0}, Landroidx/compose/runtime/Composer;->consume(Landroidx/compose/runtime/CompositionLocal;)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Landroid/content/res/Configuration;
    invoke-virtual {v0}, Landroid/content/res/Configuration;->getLocales()Landroid/os/LocaleList;
    move-result-object v0
    const/4 v1, 0x0
    invoke-virtual {v0, v1}, Landroid/os/LocaleList;->get(I)Ljava/util/Locale;
    move-result-object v0
    if-eqz v0, :english
    invoke-virtual {v0}, Ljava/util/Locale;->getLanguage()Ljava/lang/String;
    move-result-object v0
    const-string v1, "es"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :english
    const/4 v0, -0x2
    if-ne p0, v0, :orbit_es
    const-string v0, "Inclina el móvil para ver el relieve simulado a partir de tu foto o sus colores."
    return-object v0
    :orbit_es
    const/4 v0, -0x3
    if-ne p0, v0, :orbit_note_es
    const-string v0, "Órbita 3D"
    return-object v0
    :orbit_note_es
    const-string v0, "Inclina el móvil para explorar un planeta con anillos en 3D."
    return-object v0
    :english
    const/4 v0, -0x2
    if-ne p0, v0, :orbit_en
    const-string v0, "Tilt your phone to see simulated depth based on your photo or its colors."
    return-object v0
    :orbit_en
    const/4 v0, -0x3
    if-ne p0, v0, :orbit_note_en
    const-string v0, "Orbit 3D"
    return-object v0
    :orbit_note_en
    const-string v0, "Tilt your phone to explore a ringed planet in 3D."
    return-object v0
    :normal
    invoke-static {p0, p1, p2}, Landroidx/compose/ui/res/StringResources_androidKt;->stringResource(ILandroidx/compose/runtime/Composer;I)Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method
"""


# Use the same initial settings in the shelf preview and when tapped.
# Restore v6's nonzero defaults if the previous style had invisible art.
# The editor, preset loader and LC1 decoder remain free to set any values.
SELECT = """
.method private static selectPattern(Lapp/lawnchair/studio/Design;Lapp/lawnchair/studio/Art;)Lapp/lawnchair/studio/Design;
    .locals 12
    move-object v0, p0
    move-object v1, p1
    const/4 v2, 0x0
    const/4 v3, 0x0
    const/4 v4, 0x0
    const/4 v5, 0x0
    const/4 v6, 0x0
    const/4 v7, 0x0
    const/4 v8, 0x0
    const/4 v9, 0x0
    const/16 v10, 0x1fe
    sget-object v11, Lapp/lawnchair/studio/Art;->SPLATS:Lapp/lawnchair/studio/Art;
    if-eq v1, v11, :animated
    sget-object v11, Lapp/lawnchair/studio/Art;->ORBIT:Lapp/lawnchair/studio/Art;
    if-ne v1, v11, :copy
    :animated
    const/16 v10, 0x9e
    sget-object v7, Lapp/lawnchair/studio/Motion;->DYNAMIC:Lapp/lawnchair/studio/Motion;
    invoke-virtual {v0}, Lapp/lawnchair/studio/Design;->getMovement()I
    move-result v6
    if-gtz v6, :opacity
    const/16 v6, 0x32
    :opacity
    invoke-virtual {v0}, Lapp/lawnchair/studio/Design;->getOpacity()I
    move-result v9
    if-gtz v9, :copy
    const/16 v9, 0x55
    :copy
    const/4 v11, 0x0
    invoke-static/range {v0 .. v11}, Lapp/lawnchair/studio/Design;->copy$default(Lapp/lawnchair/studio/Design;Lapp/lawnchair/studio/Art;IIIIILapp/lawnchair/studio/Motion;ZIILjava/lang/Object;)Lapp/lawnchair/studio/Design;
    move-result-object v0
    return-object v0
.end method
"""


def redirect_label(text, registers, label="studioLabel"):
    invoke = f"invoke-static {{{registers}}}, "
    return once(text, invoke + STRING, invoke + CANVAS + "->" + label + TEXT)


def picker(text):
    # Test identity before the original exhaustive Kotlin when expressions.
    for method, key in (("getTitleRes", -1), ("getNote", -2)):
        pos = text.index(f" final {method}({ART})I")
        marker = "    sget-object v0, Lapp/lawnchair/studio/StudioCanvasKt$WhenMappings;"
        i = text.index(marker, pos, text.index(".end method", pos))
        text = text[:i] + f"""    sget-object v0, {ART}->SPLATS:{ART}
    if-ne p0, v0, :orbit_art
    const/4 v0, {key:#x}
    return v0
    :orbit_art
    sget-object v0, {ART}->ORBIT:{ART}
    if-ne p0, v0, :original_art
    const/4 v0, {key - 2:#x}
    return v0
    :original_art
""" + text[i:]
    text = redirect_label(text, "v1, v11, v2")
    text = redirect_label(text, "v6, v13, v7", "studioTileLabel")
    text = redirect_label(text, "v0, v1, v14", "studioTileLabel")

    call = f"{DESIGN}->copy$default({DESIGN}{ART}IIIIILapp/lawnchair/studio/Motion;ZIILjava/lang/Object;){DESIGN}"
    select = f"{CANVAS}->selectPattern({DESIGN}{ART}){DESIGN}"
    text = once(text, "invoke-static/range {v2 .. v13}, " + call,
                "invoke-static {v2, v3}, " + select)
    # The OFF radio button has its own lambda and must keep the original copy.
    tap = text.index(".method private static final StyleShelf$lambda$3$2$0$0$0$0$0(")
    end = text.index(".end method", tap)
    body = once(text[tap:end], "invoke-static/range {v0 .. v11}, " + call,
                "invoke-static {v0, v1}, " + select)
    return text[:tap] + body + text[end:] + LABELS + SELECT


def apply(root):
    studio = Path(root) / STUDIO
    edits = {}
    for name, edit in (
        ("Art", append_pattern),
        ("StudioCanvasKt", picker),
        ("StudioActivity", lambda s: redirect_label(s, "v2, v7, v3")),
        # Both the note beneath the title and the preset names use StudioNote.
        ("StudioActivityKt", lambda s: redirect_label(s, "v0, v3, v2")),
    ):
        path = studio / (name + ".smali")
        edits[path] = edit(path.read_text())
    for path, contents in edits.items():
        path.write_text(contents)


if __name__ == "__main__":
    apply(sys.argv[1])
