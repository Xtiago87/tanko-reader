package dev.tiago.tankoreader.ui.reader

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import kotlin.math.min

/**
 * Where "Travar orientação" exists (AGENTS.md §5, decision of Tiago after the visual QA of PR #39).
 *
 * On large screens (smallest width of the display >= 600 dp) Android 16+ ignores orientation
 * requests from apps targeting SDK 36+ (ours targets 37, no opt-out). There the option is hidden
 * and the reader asks for no lock at all: the tablet's own rotation lock does the job. On phones
 * nothing changes. The display size decides, not the window: a tablet in split screen is still a
 * tablet for the system.
 */
object OrientationLockSupport {

    /** Smallest width from which the system ignores orientation requests. */
    const val LARGE_SCREEN_MIN_DP = 600

    fun isAvailable(smallestWidthDp: Int): Boolean = smallestWidthDp < LARGE_SCREEN_MIN_DP

    /** Smallest width in dp of a display of [widthPx] × [heightPx] at [density]. */
    fun smallestWidthDp(widthPx: Int, heightPx: Int, density: Float): Int =
        if (density <= 0f) 0 else (min(widthPx, heightPx) / density).toInt()

    /** Whether the lock can work on the display [activity] is on. */
    fun isAvailable(activity: Activity, configuration: Configuration): Boolean {
        val smallest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = activity.windowManager.maximumWindowMetrics.bounds
            smallestWidthDp(bounds.width(), bounds.height(), activity.resources.displayMetrics.density)
        } else {
            configuration.smallestScreenWidthDp
        }
        return isAvailable(smallest)
    }
}
