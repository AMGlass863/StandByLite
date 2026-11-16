package app.standbylite.core

import android.app.Activity
import android.os.Build
import android.view.WindowManager

/** Lets the app appear on top of the lock screen. The phone stays locked. */
@Suppress("DEPRECATION")
fun applyShowOverLock(activity: Activity, on: Boolean) {
    if (Build.VERSION.SDK_INT >= 27) {
        activity.setShowWhenLocked(on)
    } else {
        if (on) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
    }
}
