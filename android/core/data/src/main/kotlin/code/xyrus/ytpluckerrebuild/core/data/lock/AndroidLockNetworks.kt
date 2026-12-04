package code.xyrus.ytpluckerrebuild.core.data.lock

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The current Wi-Fi name from [WifiManager]; it needs the location permission. */
internal class AndroidLockNetworks(private val context: Context) : LockNetworks {

    // WifiManager.connectionInfo is deprecated but still the simplest read of the current SSID;
    // the system returns "<unknown ssid>" without the fine location permission or with location off.
    @Suppress("DEPRECATION")
    override suspend fun currentName(): String? = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return@withContext null
        }
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java) ?: return@withContext null
        wifi.connectionInfo?.ssid
            ?.removeSurrounding("\"")
            ?.takeIf { it.isNotBlank() && it != WifiManager.UNKNOWN_SSID && it != "<unknown ssid>" }
    }
}
