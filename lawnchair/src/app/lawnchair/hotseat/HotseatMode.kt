package app.lawnchair.hotseat

import android.content.Context
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import app.lawnchair.util.isPackageInstalledAndEnabled
import com.android.launcher3.R

sealed class HotseatMode(
    @StringRes val nameResourceId: Int,
    @LayoutRes val layoutResourceId: Int,
) {
    companion object {
        fun fromString(value: String): HotseatMode = when (value) {
            "disabled" -> DisabledHotseat
            "pill" -> PillHotseat
            "google_search" -> GoogleSearchHotseat
            "widgets" -> WidgetHotseat
            else -> LawnchairHotseat
        }

        /**
         * @return The list of all hot seat modes.
         */
        fun values() = listOf(
            DisabledHotseat,
            LawnchairHotseat,
            PillHotseat,
            GoogleSearchHotseat,
            WidgetHotseat,
        )
    }

    abstract fun isAvailable(context: Context): Boolean
}

object LawnchairHotseat : HotseatMode(
    nameResourceId = R.string.dock_mode_lawnchair_full,
    layoutResourceId = R.layout.search_container_hotseat,
) {
    override fun toString() = "lawnchair"
    override fun isAvailable(context: Context): Boolean = true
}

object PillHotseat : HotseatMode(
    nameResourceId = R.string.dock_mode_search_pill,
    layoutResourceId = R.layout.search_container_hotseat,
) {
    override fun toString() = "pill"
    override fun isAvailable(context: Context): Boolean = true
}

object GoogleSearchHotseat : HotseatMode(
    nameResourceId = R.string.hotseat_mode_google_search,
    layoutResourceId = R.layout.search_container_hotseat_google_search,
) {
    override fun toString(): String = "google_search"

    override fun isAvailable(context: Context): Boolean = context.packageManager.isPackageInstalledAndEnabled("com.google.android.googlequicksearchbox")
}

object DisabledHotseat : HotseatMode(
    nameResourceId = R.string.hotseat_mode_disabled,
    layoutResourceId = R.layout.empty_view,
) {
    override fun toString(): String = "disabled"

    override fun isAvailable(context: Context): Boolean = true
}

object WidgetHotseat : HotseatMode(
    nameResourceId = R.string.dock_widget_mode,
    layoutResourceId = R.layout.dock_widget_row,
) {
    override fun toString() = "widgets"
    override fun isAvailable(context: Context) = true
}
