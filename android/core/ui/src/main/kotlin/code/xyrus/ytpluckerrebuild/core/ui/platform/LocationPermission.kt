package code.xyrus.ytpluckerrebuild.core.ui.platform

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Asks for the location permission the system requires to tell the Wi-Fi network name. */
@Stable
fun interface LocationPermission {
    /** Calls [onResult] with whether it is granted, asking the user first when it is not yet. */
    fun request(onResult: (Boolean) -> Unit)
}

val wifiNameSupported: Boolean = true

@Composable
fun rememberLocationPermission(): LocationPermission {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        pending[0]?.invoke(results[Manifest.permission.ACCESS_FINE_LOCATION] == true)
        pending[0] = null
    }
    return remember(context, launcher) {
        LocationPermission { onResult ->
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                onResult(true)
            } else {
                pending[0] = onResult
                // Android 12 and later grant the precise location only when the approximate one is asked too.
                launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }
    }
}
