"""Restore child folder references without accepting generic folder drops."""
from pathlib import Path
import sys

MODEL = 'Lcom/android/launcher3/model/'
PROCESSOR = MODEL + 'WorkspaceItemProcessor;'
GRID = MODEL + 'GridSizeMigrationDBController;'
READER = GRID[:-1] + '$DbReader;'
DB = 'Landroid/database/sqlite/SQLiteDatabase;'
CURSOR = 'Landroid/database/Cursor;'
STRING = 'Ljava/lang/String;'
VALUES = 'Landroid/content/ContentValues;'
HELPER = 'Lapp/lawnchair/personal/NestedModel;'

# Empty, user-created nested folders can still carry a title, styling or widgets.
# Do not remove these on an unrelated uninstall, or remove their children on a
# later load if the original parent is temporarily unavailable.
EMPTY = 'itemType = 2 AND container < 0 AND _id NOT IN (SELECT container FROM favorites)'
ORPHANS = 'container >= 0 AND itemType != 2 AND container NOT IN (SELECT _id FROM favorites)'


def once(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f"Unexpected model instruction: {old}")
    return source.replace(old, new)


def patch_method(source, signature, change):
    start = source.index('.method ' + signature)
    end = source.index('.end method', start)
    return source[:start] + change(source[start:end]) + source[end:]


def processor(source):
    # Reuse the existing rank read for both app pairs and folders.
    restore = f'invoke-direct {{p0, v1}}, {PROCESSOR}->restoreDesktopSpan({MODEL}data/ItemInfo;)V'
    source = once(source, restore + '\n\n    goto :goto_1', restore)
    sort = f'invoke-direct {{p0}}, {PROCESSOR}->processFolderItems()V'
    return once(source, sort, f'''iget-object v1, p0, {PROCESSOR}->loadedItems:Lcom/android/launcher3/util/IntSparseArrayMap;
    invoke-virtual {{p2}}, {MODEL}ModelDbController;->getDb(){DB}
    move-result-object v2
    invoke-static {{v1, v2}}, {HELPER}->link(Landroid/util/SparseArray;{DB})V
    {sort}''')


def cleanup(source):
    source = once(source, 'itemType = 2 AND _id NOT IN (SELECT container FROM favorites)', EMPTY)
    return once(source, 'container >= 0 AND container NOT IN (SELECT _id FROM favorites)', ORPHANS)


def reader(method):
    # Preserve the direct-child set, which both grid placement algorithms use.
    method = once(method, 'filled-new-array {v0, v1}, [Ljava/lang/String;', '''const-string v2, "itemType"
    const-string v3, "title"
    const-string v4, "options"
    filled-new-array {v0, v1, v2, v3, v4}, [Ljava/lang/String;''')
    return once(method, f'invoke-interface {{v0, v4}}, {CURSOR}->getString(I){STRING}',
                f'''iget-object v4, p0, {READER}->mDb:{DB}
    iget-object v5, p0, {READER}->mTableName:{STRING}
    invoke-static {{v4, v5, v0}}, {HELPER}->migrationKey({DB}{STRING}{CURSOR}){STRING}''')


def copy(method):
    # p4 is reused for the cursor. v8 is dead after the query and is never
    # overwritten by the loop. v0 holds the new id returned to the caller.
    method = once(method, 'move-result-object p4', '''move-result-object v7
    move-object v8, p4
    move-object p4, v7''')
    insert = f'invoke-virtual {{v3, p5, v4, v1}}, {DB}->insert({STRING}{STRING}{VALUES})J'
    return once(method, insert, f'''{insert}
    if-nez p1, :goto_1
    move-object v2, p0
    move-object v3, v1
    move v4, p2
    move-object v5, v8
    move-object v6, p5
    move-object v7, p6
    invoke-static/range {{v2 .. v7}}, {HELPER}->copyBranch({MODEL}DatabaseHelper;{VALUES}I{STRING}{STRING}Ljava/util/List;)V''')


def migration(source):
    source = patch_method(source, 'private static copyEntryAndUpdate(' + MODEL
                          + 'DatabaseHelper;' + MODEL + 'DbEntry;II', copy)
    return patch_method(source, 'static removeEntryFromDb(', lambda m: once(
        m, 'move-result-object v0',
        f'move-result-object v0\n    invoke-static {{p1, v0}}, {HELPER}->migrationRemoval({STRING}{STRING}){STRING}\n    move-result-object v0'))


def apply(root):
    model = Path(root) / 'smali_classes16/com/android/launcher3/model'
    changes = {
        'WorkspaceItemProcessor': processor,
        'ModelDbController': cleanup,
        'GridSizeMigrationDBController$DbReader':
            lambda s: patch_method(s, 'private getFolderItemsCount(', reader),
        'GridSizeMigrationDBController': migration,
    }
    for name, patch in changes.items():
        file = model / (name + '.smali')
        file.write_text(patch(file.read_text()))


if __name__ == '__main__':
    apply(sys.argv[1])
