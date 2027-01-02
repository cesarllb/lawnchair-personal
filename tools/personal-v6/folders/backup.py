"""Route the stock backup screen through the extended snapshot and stock restore transaction."""
from pathlib import Path
import sys

root = Path(sys.argv[1]) / 'smali_classes15/app/lawnchair/backup'
owner = 'Lapp/lawnchair/backup/LawnchairBackup'
personal = 'Lapp/lawnchair/personal/PersonalBackup;'
studio = 'Lapp/lawnchair/personal/StudioBackup;'
ctx = 'Landroid/content/Context;'
file = 'Ljava/io/File;'
mapping = 'Ljava/util/Map;'
manager = 'Landroid/app/WallpaperManager;'


def edit(suffix, before, after, method=None):
    path = root / ('LawnchairBackup' + suffix + '.smali')
    text = path.read_text()
    first = text.index('.method public final ' + method + '(') if method else 0
    last = text.index('.end method', first) if method else len(text)
    if text.count(before, first, last) != 1:
        raise ValueError(f'Unexpected {suffix} {method}: {before}')
    path.write_text(text[:first] + text[first:last].replace(before, after) + text[last:])


# The same map is used at extraction time and by the cold-start swap and rollback.
edit('$Companion', '    return-object v0', f'''    if-eqz p2, :base_files
    invoke-static {{p1, v0}}, {personal}->destinations({ctx}{mapping}){mapping}
    move-result-object v0
    :base_files
    return-object v0''', 'getFiles')

create = '$Companion$create$2'
drawable = 'Landroid/graphics/drawable/Drawable;'
edit(create, f'invoke-virtual {{v3}}, {manager}->getDrawable(){drawable}',
     f'invoke-static {{v5}}, {studio}->drawable({ctx}){drawable}')
# Keep the native stream's try/finally and its register lifetimes. The native loop
# has nothing left to copy once write has streamed and discarded the snapshots.
loop = '    invoke-interface {v0}, Ljava/util/Map;->entrySet()Ljava/util/Set;'
edit(create, loop, f'''    move-object/from16 v3, p0
    iget v3, v3, {owner}{create};->$contents:I
    invoke-static {{v5, v0, v3, v10}}, {personal}->write({ctx}{mapping}ILjava/util/zip/ZipOutputStream;)V
    invoke-static {{}}, Ljava/util/Collections;->emptyMap(){mapping}
    move-result-object v0
{loop}''')

edit('', '# instance fields', '# instance fields\n.field public personalContents:I')
mask = '    and-int v9, v1, v6'
edit('', mask, mask + f'\n    iput v9, v0, {owner};->personalContents:I', 'restore')
copy = '$restore$3$1'
open_file = '    invoke-direct {v1, v2}, Ljava/io/FileOutputStream;-><init>(Ljava/io/File;)V'
edit(copy, open_file, f'    invoke-static {{v2}}, {personal}->checkNew({file})V\n' + open_file)
edit(copy, 'invoke-static {v0, v4, v5, v6, v7}, Lkotlin/io/ByteStreamsKt;->copyTo$default(Ljava/io/InputStream;Ljava/io/OutputStream;IILjava/lang/Object;)J',
     f'invoke-static {{v0, v4}}, {personal}->copy(Ljava/io/InputStream;Ljava/io/OutputStream;)J')

edit('$restore$4', f'''    invoke-static {{v1}}, {manager}->getInstance({ctx}){manager}

    move-result-object v1

    .line 97
    .local v1, "wallpaperManager":{manager}''', '    .line 97')
edit('$restore$4', f'invoke-virtual {{v1, v2}}, {manager}->setBitmap(Landroid/graphics/Bitmap;)V',
     f'invoke-static {{v1, v2}}, {studio}->setWallpaper({ctx}Landroid/graphics/Bitmap;)V')

# No ready marker if validation, migration, or a provider lookup failed.
info = '    new-instance v0, Ljava/io/FileOutputStream;'
edit('$restore$5', info, f'''    iget-object v0, p0, {owner}$restore$5;->this$0:{owner};
    iget v1, v0, {owner};->personalContents:I
    invoke-static {{v0}}, {owner};->access$getContext$p({owner};){ctx}
    move-result-object v0
    iget-object v2, p0, {owner}$restore$5;->$stagingDir:{file}
    invoke-static {{v0, v2, v1}}, {personal}->prepare({ctx}{file}I)V
{info}''')
