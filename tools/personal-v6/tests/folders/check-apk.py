"""Check that the folder hooks survive DEX assembly, signing and packaging."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile


def ordered(code, name, *steps):
    _, found, rest = code.partition(name + ":(")
    assert found, name
    body = rest.split("      catches ", 1)[0]
    for step in steps:
        _, found, body = body.partition(step)
        assert found, (name, step)


def check(apk, tmp):
    tool = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"

    def dump(index):
        dex = apk.extract(f"classes{index}.dex", tmp)
        return subprocess.check_output([tool, "-d", dex], encoding="utf-8", errors="replace")

    code = dump(5)
    ordered(code, "ItemClickHandler.onClickFolderIcon", ".isDestroyed:", ".launchCoverApp:",
            "Folder;.animateOpen:")
    assert "RadialFolder;.tryOpen:" not in code
    code = dump(7)
    ordered(code, "Workspace.addToExistingFolderIfNecessary", "LargeFolderDrop;.outside:",
            ".mAddToExistingFolderOnDrop:", "NestedFolders;.drop:", ".deferDragViewCleanupPostAnimation:", ".acceptDrop:")
    ordered(code, "Workspace.removeItemsByMatcher", "NestedPanel;.prune:", ".getContents:")
    ordered(code, "DeleteDropTarget.supportsDrop", "NestedFolders;.containsFolder:", "return ")
    ordered(code, "BubbleTextView.setNestedIcon", ".setIcon:")
    code = dump(9)
    ordered(code, "LauncherAccessibilityDelegate.performAction", "FolderInfo;", ".container:", "return ", ".moveToWorkspace:")
    code = dump(16)
    ordered(code, "WorkspaceItemProcessor.finalizeData", ".commitDeleted:", "NestedModel;.link:", ".processFolderItems:")
    assert "NestedModel;.copyBranch:" in code and "NestedModel;.migrationKey:" in code
    code = dump(17)
    ordered(code, "FolderPagedView.createNewView", "FolderInfo;", ".folder_application:",
            "NestedFolders;.bind:", "AppPairInfo;", ".setOnFocusChangeListener:")
    ordered(code, "PreviewItemManager.setDrawable", "NestedFolders;.badge:", ".drawable:", ".setBounds:", ".setCallback:")
    ordered(code, "Folder.replaceFolderWithFinalItem", "NestedFolders;.containsFolder:", "return-void", ".isInAppDrawer:")
    ordered(code, "ExpandedFolderPreview.<init>", "FolderLook;.large:", "if-eqz", "LargeFolderPanel;.<init>")
    ordered(code, "ExpandedFolderPreview$Page.draw", "LargeFolderGrid;.drawSlot:", ".sizeAt:", "LargeFolderPanel;.badges:")
    ordered(code, "ExpandedFolderPreview.trackTouch", "RadialFolder;.intercept:", ".clearPress:", ".itemAt:")
    ordered(code, "ExpandedFolderPreview.itemAt", "RadialFolder;.itemAt:", ".appAt:")
    ordered(code, "ExpandedFolderPreview.dispose", "RadialFolder;.dispose:", ".releaseGesture:")
    ordered(code, "ExpandedFolderPreview.updateDrawables", "RadialFolder;.update:", ".update:")
    ordered(code, "ExpandedFolderPreview.owns", "RadialFolder;.owns:", ".owns:")
    ordered(code, "ExpandedFolderPreview.releaseGesture", "RadialFolder;.release:", ".mTracking:")
    ordered(code, "ExpandedFolderPreview.draw", "LargeFolderPanel;.draw:", "LargeFolderPanel;.wheel:",
            "goto/16", "ExpandedFolderPreview$Page;.draw:", "LargeFolderDrop;.highlight:")
    ordered(code, "ExpandedFolderGrid.appAt", ".indexAt:", ".mLargeGrid:", "if-eqz", "return ")
    ordered(code, "FolderIcon.updateDotInfo", "LargeFolderPanel;.reset:", "LargeFolderPanel;.record:")
    code = dump(18)
    ordered(code, "FolderLongPress.startLongPressAction", "FolderResize;.dragItem:",
            "if-eqz", ".action_resize:", ".clickListener:", ".editableDock:", ".dock_edit_title:",
            "FolderOptions;.title:", "FolderOptions;.<init>", ".v5_widgets:", "#int 4 ",
            "FolderOptions;.<init>", "NestedFolders;.label:", ".ic_folder:", ".IGNORE:",
            "NestedFolders;.<init>", "OptionItem;.<init>", ".homeLocked:", ".home_screen_unlock:",
            "OptionsPopupView;.show:", ".deep_shortcuts_start_drag_threshold:")
    ordered(code, "FolderLongPress.editableDock", ".container:", ".isAttachedToWindow:",
            ".isWorkspaceLocked:", "DockEditor;.canEdit$lawnchair:")
    ordered(code, "FolderLongPress.onLongClick", ".homeLocked:", "if-eqz", "OptionsPopupView;.$r8$")
    ordered(code, "FolderLongPress$startLongPressAction$1.onPreDragEnd", ".setIconVisible:",
            "if-eqz", ".close:", ".setVisibility:")
    for index, tab in enumerate((0, 4)):
        ordered(code, f"FolderLongPress.bindFooter$lambda${index}", f"#int {tab} ",
                "FolderOptions;.<init>", "FolderOptions;.onLongClick:")
    ordered(code, "FolderResize.dragItem", ".canEdit:", "if-nez", "return-object")
    ordered(code, "FolderResize.dragItem$lambda$0", ".post:")
    ordered(code, "FolderResize.dragItem$lambda$0$0", ".canEdit:", "if-eqz",
            "FolderResizeFrame;.<init>", "FolderResizeFrame;.show:")
    ordered(code, "FolderResize.fits", ".canEdit:", "if-eqz", ".placement:", "if-eqz")
    ordered(code, "FolderResize.resizeTo", ".canEdit:", "if-eqz", ".placement:", "if-eqz", ".resize:")
    ordered(code, "FolderResize.resize", ".canEdit:", ".canPlace:", ".modifyItemInDatabase:",
            ".markCellsAsOccupiedForView:", ".onItemsChanged:")
    ordered(code, "FolderCoverModeGestureListener.onSwipeTop", ".isDestroyed:",
            "Folder;.animateOpen:")
    assert "RadialFolder;.tryOpen:" not in code
    code = dump(25)
    ordered(code, "NestedFolders.drop", "NestedModel;.canNest:", ".removeWorkspaceItem:",
            ".modifyItemInDatabase:", ".notifyItemModified:", ".onItemsChanged:")
    ordered(code, "NestedFolders.extract", ".findCellForSpan:", ".modifyItemInDatabase:",
            ".removeFolderContent:", ".inflateAndBindItemWithAnimation:")
    ordered(code, "NestedPanel.goBack", ".dismiss:", ".remove:", ".render:")
    ordered(code, "FolderOptions.onLongClick", ".closeAllOpenViews:", "FolderSession;.<init>",
            "FolderSession;.editable:", "FolderOptions$Editor;.<init>", ".show:")
    for page in ("size", "style", "background", "decorations", "widgets"):
        ordered(code, "FolderOptions$Editor.render", "FolderSample;.showTab:", f"Editor;.{page}:")
    ordered(code, "FolderOptions$Editor.pick", "FolderSession;.editable:", ".available:",
            "DockWidgetPickerActivity$Companion;.open$lawnchair:")
    ordered(code, "FolderSession.apply", ".editable:", "FolderResize;.resizeTo:", ".setTitle:",
            ".onTitleChanged:", ".reapplyItemInfo:", ".option:", "StudioStore;.setDecor:",
            "SurfaceEffects;.save:", ".onItemsChanged:")
    assert "RadialFolder;.tryOpen:" not in code and "RadialFolder$WheelPlate" not in code
    assert "Apertura circular" not in code and "Circular opening" not in code
    ordered(code, "RadialFolder.intercept", ".isTouchExplorationEnabled:", "OrbitLayout;.onRing:",
            "OrbitWheel;.begin:", ".disallow:", "OrbitWheel;.move:", "OrbitWheel;.dragged:",
            ".turn:", "OrbitWheel;.release:", ".settle:")
    ordered(code, "RadialFolder.itemAt", ".slotAt:", "OrbitWheel;.item:", ".get:", "WorkspaceItemInfo;")
    ordered(code, "RadialFolder.turn", ".setPosition:", "OrbitWheel;.angle:", ".setRotation:", ".bind:", ".invalidate:")
    ordered(code, "RadialFolder.settle", ".areAnimatorsEnabled:", "OrbitWheel;.duration:",
            ".addUpdateListener:", "ValueAnimator;.start:")
    ordered(code, "RadialFolder.stop", "ValueAnimator;.cancel:")
    ordered(code, "LargeFolderPanel.draw", ".hub:", "RadialFolder;.draw:")
    ordered(code, "LargeFolderPanel.badges", ".drawSlot:", "RadialFolder;.index:", ".opacity:", "DotRenderer;.draw:")


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as apk, tempfile.TemporaryDirectory() as tmp:
        check(apk, tmp)
    print("Folder style, drawing, touch, swipe, rotation and inertia verified")
