package app.lawnchair.hotseat

import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState

/** Observe embedded widget touches without taking ordinary taps away from the provider. */
class DockBarHold(private val launcher: Launcher, private val bar: View) {
    private var tracking = false
    private var handled = false

    private val detector = GestureDetector(
        launcher,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true

            override fun onLongPress(e: MotionEvent) {
                if (!tracking || !bar.isShown || !bar.hasWindowFocus() || !DockEditor.canEdit(launcher) ||
                    !launcher.isInState(LauncherState.NORMAL) || AbstractFloatingView.getTopOpenView(launcher) != null
                ) return
                handled = true
                val cancel = MotionEvent.obtain(e)
                try {
                    cancel.action = MotionEvent.ACTION_CANCEL
                    cancel.offsetLocation(-bar.x, -bar.y)
                    bar.dispatchTouchEvent(cancel)
                } finally {
                    cancel.recycle()
                }
                bar.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                DockEditor.show(launcher)
            }
        },
    )

    fun observe(event: MotionEvent, onBar: Boolean): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            tracking = onBar
            handled = false
        }
        if (!tracking) return false
        detector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            tracking = false
        }
        return handled
    }
}
