package code.xyrus.ytpluckerrebuild.core.ui.platform

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** What the device's screen can do, whatever the size of the app window right now. */
@Immutable
data class ScreenCapabilities(
    /** The screen folds: a foldable, folded or not. */
    val foldable: Boolean,
    /** The app can get a wide window: a tablet, a large screen or an unfolded foldable. */
    val largeScreen: Boolean,
) {
    companion object {
        val Phone = ScreenCapabilities(foldable = false, largeScreen = false)
        val Tablet = ScreenCapabilities(foldable = false, largeScreen = true)
        val Foldable = ScreenCapabilities(foldable = true, largeScreen = true)
    }
}

/** What a platform can read about its screen; [capabilities] decides what they mean. */
data class ScreenSignals(
    /** The device reports a hinge (its angle sensor or the system feature for it). */
    val hinge: Boolean = false,
    /** The smallest width of the screen in its current configuration, in dp. */
    val smallestWidthDp: Int = 0,
    /** The shorter side of the largest window the app can get, in dp. */
    val largestWindowShortSideDp: Int = 0,
)

/** From this width a screen counts as large: where the app shows the chat beside the session list. */
const val LARGE_SCREEN_MIN_DP = 600

/** A hinge makes a foldable, which is a large screen even while folded; otherwise the size decides. */
fun ScreenSignals.capabilities(): ScreenCapabilities = ScreenCapabilities(
    foldable = hinge,
    largeScreen = hinge || smallestWidthDp >= LARGE_SCREEN_MIN_DP || largestWindowShortSideDp >= LARGE_SCREEN_MIN_DP,
)

/**
 * Foldables are told by their hinge (Android 11+), which they report folded or not; large screens
 * by their smallest width or the largest window they allow. The device state API that lists fold
 * postures is a system API, and Jetpack WindowManager is not a dependency, so neither is read.
 */
@Composable
fun rememberScreenCapabilities(): ScreenCapabilities {
    val context = LocalContext.current
    val smallestWidthDp = LocalConfiguration.current.smallestScreenWidthDp
    return remember(context, smallestWidthDp) {
        ScreenSignals(
            hinge = hasHinge(context),
            smallestWidthDp = smallestWidthDp,
            largestWindowShortSideDp = largestWindowShortSideDp(context),
        ).capabilities()
    }
}

private fun hasHinge(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    return runCatching {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE) ||
            context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) != null
    }.getOrDefault(false)
}

/** The shorter side of the largest window the app can get, in dp; 0 before Android 11. */
private fun largestWindowShortSideDp(context: Context): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
    return runCatching {
        val bounds = context.getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds ?: return 0
        (minOf(bounds.width(), bounds.height()) / context.resources.displayMetrics.density).toInt()
    }.getOrDefault(0)
}
