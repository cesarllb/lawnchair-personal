package app.lawnchair.hotseat

import android.graphics.Rect
import android.view.View
import android.widget.Toast
import app.lawnchair.LawnchairLauncher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.Dock
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT_PREDICTION
import com.android.launcher3.R
import com.android.launcher3.popup.SystemShortcut

object DockEditor {
    val factory = SystemShortcut.Factory<LawnchairLauncher> { launcher, item, view ->
        if ((item.container != CONTAINER_HOTSEAT && item.container != CONTAINER_HOTSEAT_PREDICTION) ||
            !canEdit(launcher)
        ) {
            return@Factory null
        }
        object : SystemShortcut<LawnchairLauncher>(R.drawable.ic_dock, R.string.dock_edit_title, launcher, item, view, false) {
            override fun onClick(v: View) = show(launcher)
        }
    }

    internal fun canEdit(launcher: Launcher) = !launcher.isFinishing && !launcher.isDestroyed &&
        !PreferenceManager2.getInstance(launcher).lockHomeScreen.firstCached()

    @JvmStatic
    fun tryShowInBounds(launcher: Launcher, x: Float, y: Float): Boolean {
        val dock = launcher.hotseat ?: return false
        if (!dock.isShown || dock.alpha == 0f || !canEdit(launcher)) return false
        if (!PreferenceManager2.getInstance(launcher).isHotseatEnabled.firstCached()) return false
        val bounds = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(dock, bounds)
        if (!bounds.contains(x.toInt(), y.toInt())) return false
        show(launcher)
        return true
    }

    @JvmStatic
    fun show(launcher: Launcher) {
        if (!canEdit(launcher)) {
            Toast.makeText(launcher, R.string.home_screen_locked, Toast.LENGTH_SHORT).show()
            return
        }
        AbstractFloatingView.closeAllOpenViews(launcher)
        launcher.startActivity(PreferenceActivity.createIntent(launcher, Dock))
    }
}
