"""Verify the native backup hooks and their exact helper signatures in a Personal APK."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

BACKUP = 'app.lawnchair.backup.LawnchairBackup'
PERSONAL = 'app.lawnchair.personal.'
GET_FILES = 'LawnchairBackup$Companion;.getFiles:(Landroid/content/Context;Z)Ljava/util/Map;'


def method(code, name, *steps):
    start = code.index('] ' + name + ':(')
    body = code[start:code.index('      catches ', start)]
    pos = 0
    for step in steps:
        offset = body.find(step, pos)
        assert offset >= 0, (name, step)
        pos = offset + len(step)
    return body


def calls(body, helpers, *targets):
    """Check that each reference resolves to a real public static method in DEX 25."""
    for target in targets:
        owner, name = target.split('.')
        prefix = 'Lapp/lawnchair/personal/' + owner + ';.' + name + ':'
        signatures = re.findall(r'invoke-static(?:/range)? \{[^}]*\}, ' + re.escape(prefix) + r'(\(\S+)', body)
        assert len(signatures) == 1, (target, signatures)
        label = '] ' + PERSONAL + target + ':' + signatures[0] + '\n'
        assert label in helpers, label
        start = helpers.index(label)
        header = helpers[helpers.rindex('      access ', 0, start):start]
        assert 'PUBLIC STATIC' in header, target


def check_restore_routes(code):
    # Extraction, installation and rollback must all use the same destination table.
    restore = method(code, BACKUP + '.restore', GET_FILES, 'Map;.keySet:', 'LawnchairBackup$restore$3$1;.<init>:',
                     '.readZip:', 'LawnchairBackup$restore$5;.<init>:')
    apply = method(code, BACKUP + '$Companion.applyPendingRestore', '"committed"', '"ready"',
                   '.rollBackSwap:', '.gridPreferences:', GET_FILES, 'Map;.entrySet:', '.getValue:',
                   '".restoring"', '".bak"', '.swapDir:', '.renameTo:', '"moved"', '.renameTo:',
                   '"staging_id"', '.rollBackSwap:')
    rollback = method(code, BACKUP + '$Companion.rollBackSwap', GET_FILES, 'Map;.values:',
                      '.getParentFile:', '.copyIntoPlace:')
    for body in (restore, apply, rollback):
        assert body.count(GET_FILES) == 1
        # Check the compiled Kotlin caller supplies the restore flag, not the export flag.
        setup = body[:body.index(GET_FILES)]
        call = re.search(r', (v\d+)\}, Lapp/lawnchair/backup/$', setup)
        assert call and re.search(r'const/4 ' + call[1] + r', #int 1 ', setup), body.splitlines()[0]


def check(code, helpers):
    check_restore_routes(code)
    files = method(code, BACKUP + '$Companion.getFiles', '"launcher.db"', '"com.android.launcher3.prefs.xml"',
                   '"preferences"', '"preferences.preferences_pb"', 'MapsKt;.mapOf:',
                   'if-eqz', 'PersonalBackup;.destinations:', 'move-result-object v0', 'return-object v0')
    calls(files, helpers, 'PersonalBackup.destinations')

    write = method(code, BACKUP + '$Companion$create$2.invokeSuspend', '"info.pb"', 'StudioBackup;.drawable:',
                   '"wallpaper.png"', '"screenshot.png"', GET_FILES, '.$contents:I',
                   'PersonalBackup;.write:', 'Collections;.emptyMap:', 'move-result-object v0',
                   'invoke-interface {v0}, Ljava/util/Map;.entrySet:')
    calls(write, helpers, 'PersonalBackup.write', 'StudioBackup.drawable')
    assert 'WallpaperManager;.getDrawable:' not in write
    # The original write loop remains for native stream cleanup. It iterates
    # an empty map above and cannot write a second unfiltered copy.
    method(code, BACKUP + '.restore', 'and-int ', 'LawnchairBackup;.personalContents:I', GET_FILES)
    extract = method(code, BACKUP + '$restore$3$1.invokeSuspend', 'PersonalBackup;.checkNew:',
                     'FileOutputStream;.<init>:', 'PersonalBackup;.copy:', '.closeFinally:')
    calls(extract, helpers, 'PersonalBackup.checkNew', 'PersonalBackup.copy')
    assert 'ByteStreamsKt;.copyTo$default:' not in extract
    photo = method(code, BACKUP + '$restore$4.invokeSuspend', 'BitmapFactory;.decodeStream:',
                   'StudioBackup;.setWallpaper:')
    calls(photo, helpers, 'StudioBackup.setWallpaper')
    assert 'WallpaperManager;.setBitmap:' not in photo
    ready = method(code, BACKUP + '$restore$5.invokeSuspend', 'LawnchairBackup;.personalContents:I',
                   'PersonalBackup;.prepare:', '"info.pb"', 'BackupInfo;.writeTo:', '.closeFinally:',
                   '"ready"', 'UUID;.randomUUID:', 'FilesKt;.writeText$default:')
    calls(ready, helpers, 'PersonalBackup.prepare')

    # Check the actual destination map, rather than global string constants.
    destinations = method(helpers, PERSONAL + 'PersonalBackup.destinations', '"shared_prefs"',
                          'StudioBackup;.files:', '"personal-v1.list"')
    for entry in ('dock_quick_v1.xml', 'folder_shelf_ui.xml', 'personal-device-v1.xml',
                  'com.android.launcher3.device.prefs.xml'):
        assert f'"{entry}"' in destinations, entry
    calls(destinations, helpers, 'StudioBackup.files')
    export = method(helpers, PERSONAL + 'PersonalBackup.write', 'DeviceBackup;.export:', 'StudioBackup;.files:',
                    'PersonalBackup;.manifest:', 'ZipOutputStream;.putNextEntry:')
    calls(export, helpers, 'DeviceBackup.export', 'StudioBackup.files')
    prepare = method(helpers, PERSONAL + 'PersonalBackup.prepare', 'PersonalBackup;.manifest:',
                     'DeviceBackup;.merge:', 'Files;.move:', 'StudioBackup;.prepare:', 'Files;.delete:')
    calls(prepare, helpers, 'DeviceBackup.merge', 'StudioBackup.prepare')
    method(helpers, PERSONAL + 'StudioBackup.files', '"wallpaper_studio"', '"home_effects_v5"',
           'StudioBackup;.recent:', 'StudioBackup;.history:')
    method(helpers, PERSONAL + 'StudioBackup.setWallpaper', 'WallpaperManager;.setBitmap:',
           'SurfaceEffects;.rememberWallpaper:')
    method(helpers, PERSONAL + 'DeviceBackup.merge', '.getDataDir:', '".bak"', 'DeviceBackup$Bindings;.lookup:')
    method(helpers, PERSONAL + 'DeviceBackup$Bindings.lookup', 'AppWidgetHost;.getAppWidgetIds:',
           'AppWidgetManager;.getAppWidgetInfo:', 'UserManager;.getSerialNumberForUser:')


if __name__ == '__main__':
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        def dump(index):
            path = apk.extract(f'classes{index}.dex', tmp)
            return subprocess.check_output([tool, '-d', path], encoding='utf-8', errors='replace')

        check(dump(15), dump(25))
    print('Backup DEX 15/25 OK: export, bounded staging, device and Studio hooks, ready, install and rollback')
