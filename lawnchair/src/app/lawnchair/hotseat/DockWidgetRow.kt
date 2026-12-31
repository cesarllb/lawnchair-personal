package app.lawnchair.hotseat

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.AttributeSet
import android.util.Log
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.lifecycleScope
import app.lawnchair.LawnchairLauncher
import app.lawnchair.qsb.providers.AppSearch
import app.lawnchair.qsb.providers.Google
import app.lawnchair.qsb.providers.QsbSearchProvider
import app.lawnchair.resolveIntent
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import com.android.launcher3.views.ActivityContext
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class DockAction(val id: Int, val title: Int, val hint: Int, val provider: QsbSearchProvider) {
    WEB(-1, R.string.search_provider_google, R.string.dock_widget_google_hint, Google),
    APPS(-2, R.string.dock_widget_apps, R.string.dock_widget_apps_hint, AppSearch),
    ;

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}

// Widget IDs belong to this host on this device. Negative IDs identify local search actions.
internal object DockWidgets {
    const val HOST_ID = 1029
    const val SPLIT = "dock_widgets_split"
    const val FIRST = "dock_widget_first"
    const val SECOND = "dock_widget_second"

    fun slots(split: Boolean) = if (split) listOf(FIRST, SECOND) else listOf(FIRST)

    fun label(slot: String, split: Boolean) = when {
        !split -> R.string.dock_widget_wide
        slot == FIRST -> R.string.dock_widget_first
        else -> R.string.dock_widget_second
    }

    fun prefs(context: Context) = LauncherPrefs.getDevicePrefs(context)

    fun info(context: Context, slot: String): AppWidgetProviderInfo? {
        val id = prefs(context).getInt(slot, 0)
        if (id <= 0) return null
        return runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(id) }.getOrNull()
    }

    fun labelForProvider(context: Context, provider: AppWidgetProviderInfo?): CharSequence? =
        runCatching { provider?.loadLabel(context.packageManager)?.takeIf { it.isNotBlank() } }
            .getOrNull() ?: provider?.provider?.packageName

    fun replace(context: Context, host: AppWidgetHost, slot: String, id: Int) {
        val prefs = prefs(context)
        val old = prefs.getInt(slot, 0)
        prefs.edit {
            if (id > 0 || DockAction.fromId(id) != null) putInt(slot, id) else remove(slot)
        }
        if (old > 0 && old != id) release(host, old)
    }

    fun release(host: AppWidgetHost, id: Int) {
        runCatching { host.deleteAppWidgetId(id) }.onFailure { Log.w("DockWidgets", "Could not free widget ID", it) }
    }
}

class DockWidgetRow(context: Context, attrs: AttributeSet) :
    LinearLayout(context, attrs),
    SharedPreferences.OnSharedPreferenceChangeListener {
    private val prefs = DockWidgets.prefs(context)
    private val activity: ActivityContext? = ActivityContext.lookupContextNoThrow(context)
    private val launcher = activity as? LawnchairLauncher
    private val density = resources.displayMetrics.density
    private val pillFill = Themes.getAttrColor(context, R.attr.qsbFillColor)
    private val pillText = if (ColorUtils.calculateLuminance(pillFill) > 0.4) -14671580 else -920588
    private var host: AppWidgetHost? = null

    private fun dp(value: Int) = (value * density).roundToInt()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        prefs.registerOnSharedPreferenceChangeListener(this)
        bind()
    }

    override fun onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        stopHosting()
        super.onDetachedFromWindow()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        when (key) {
            null, DockWidgets.FIRST, DockWidgets.SECOND, DockWidgets.SPLIT -> bind()
        }
    }

    private fun stopHosting() {
        runCatching { host?.stopListening() }
        host = null
        removeAllViews()
    }

    private fun bind() {
        stopHosting()
        if (launcher != null) {
            host = object : AppWidgetHost(context, DockWidgets.HOST_ID) {
                override fun onProvidersChanged() {
                    post { if (host === this && isAttachedToWindow) bind() }
                }

                override fun onAppWidgetRemoved(appWidgetId: Int) {
                    if (appWidgetId <= 0) return
                    post {
                        prefs.edit {
                            for (slot in DockWidgets.slots(true)) {
                                if (prefs.getInt(slot, 0) == appWidgetId) remove(slot)
                            }
                        }
                    }
                }
            }
            runCatching { host?.startListening() }
                .onFailure { Log.w("DockWidgets", "Could not listen for widget updates", it) }
        }
        val split = prefs.getBoolean(DockWidgets.SPLIT, false)
        DockWidgets.slots(split).forEachIndexed { index, slot ->
            val id = prefs.getInt(slot, 0)
            val provider = DockWidgets.info(context, slot)
            val widget = provider?.let {
                runCatching { host?.createView(context, id, provider) }
                    .onFailure { Log.w("DockWidgets", "Could not show widget", it) }.getOrNull()
            }
            widget?.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
                if (r - l != or - ol || b - t != ob - ot) updateSize(widget)
            }
            val child = widget ?: pill(slot, split, provider, DockAction.fromId(id))
            val params = LayoutParams(0, if (widget == null) dp(48) else LayoutParams.MATCH_PARENT, 1f)
            params.gravity = Gravity.CENTER_VERTICAL
            if (index == 1) params.marginStart = dp(8)
            addView(child, params)
        }
    }

    private fun pill(slot: String, split: Boolean, provider: AppWidgetProviderInfo?, action: DockAction?) =
        TextView(context).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, TypedValue.COMPLEX_UNIT_SP)
            setTextColor(pillText)
            val shape = GradientDrawable().apply {
                setColor(pillFill)
                cornerRadius = dp(24).toFloat()
            }
            background = RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(pillText, 36)), shape, null)
            if (action == null) {
                text = if (launcher == null && provider != null) {
                    DockWidgets.labelForProvider(context, provider)
                } else {
                    "+ " + context.getString(R.string.dock_widget_add)
                }
                contentDescription = context.getString(DockWidgets.label(slot, split)) + ", " + text
                gravity = Gravity.CENTER
                setPaddingRelative(dp(8), 0, dp(8), 0)
                if (launcher != null) setOnClickListener { DockWidgetPickerActivity.open(context, slot) }
            } else {
                setText(action.title)
                contentDescription = context.getString(action.hint)
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                val icon = context.getDrawable(action.provider.icon)?.mutate()?.apply {
                    setBounds(0, 0, dp(22), dp(22))
                    if (action == DockAction.APPS) setTint(pillText)
                }
                setCompoundDrawablesRelative(icon, null, null, null)
                compoundDrawablePadding = dp(9)
                setPaddingRelative(dp(15), 0, dp(10), 0)
                launcher?.let { activity ->
                    setOnClickListener { launchSearch(activity, action) }
                    setOnLongClickListener {
                        DockEditor.show(activity)
                        true
                    }
                }
            }
        }

    private fun launchSearch(activity: LawnchairLauncher, action: DockAction) {
        activity.lifecycleScope.launch {
            if (action == DockAction.APPS) {
                AppSearch.launch(activity, false)
                return@launch
            }
            try {
                if (context.resolveIntent(Google.createSearchIntent()) != null) {
                    Google.launch(activity, false)
                    return@launch
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("DockWidgets", "Google search unavailable, trying browser", e)
            }
            runCatching { activity.startActivity(Google.createWebsiteIntent()) }.onFailure {
                Toast.makeText(context, R.string.dock_widget_no_browser, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateSize(widget: AppWidgetHostView) {
        if (widget.width <= 0 || widget.height <= 0) return
        val w = widget.width / density
        val h = widget.height / density
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                widget.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
            } else {
                widget.updateAppWidgetSize(Bundle(), w.toInt(), h.toInt(), w.toInt(), h.toInt())
            }
        }.onFailure { Log.w("DockWidgets", "Could not send widget dimensions", it) }
    }
}
