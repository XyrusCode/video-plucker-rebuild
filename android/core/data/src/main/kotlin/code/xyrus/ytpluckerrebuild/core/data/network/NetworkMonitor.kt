package code.xyrus.ytpluckerrebuild.core.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
enum class NetworkStatus {
    /** A network is up and has been validated end-to-end by the system. */
    ONLINE,

    /** No network, or one without a real route out (the Wi-Fi-out-for-a-second case). */
    OFFLINE,
}

/**
 * Tells the download runner whether the device can actually reach the internet right now.
 *
 * The distinction that matters is `VALIDATED`, not merely "connected": when a Wi-Fi link drops
 * without the user noticing, Android frequently keeps reporting the interface as connected while
 * it has no route out. Waiting on `VALIDATED` is what lets a download hold through a one-second
 * dropout and pick straight back up, instead of failing the way it used to.
 *
 * Requires `ACCESS_NETWORK_STATE` (already declared in the manifest). The callback is registered
 * for the lifetime of [start]/[stop] — the service owns it, so an idle app holds nothing.
 */
class NetworkMonitor(context: Context) {

    private val connectivity =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    private val _status = MutableStateFlow(probe())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private var callback: ConnectivityManager.NetworkCallback? = null

    val isOnline: Boolean get() = _status.value == NetworkStatus.ONLINE

    /** Idempotent. Re-probes immediately so a caller that starts and waits never misses a state. */
    fun start() {
        if (callback != null) return
        _status.value = probe()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // A network arriving is not yet a usable one; wait for capabilities to be validated.
                _status.value = probe()
            }

            override fun onLost(network: Network) {
                _status.value = probe()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                _status.value = classify(networkCapabilities)
            }
            // onUnavailable is deliberately not overridden: it only exists from API 26, and
            // onCapabilitiesChanged already covers every transition we care about.
        }
        callback = cb
        runCatching { connectivity?.registerDefaultNetworkCallback(cb) }
            .onFailure { Log.w(TAG, "Network callback registration failed", it) }
    }

    fun stop() {
        callback?.let { cb -> runCatching { connectivity?.unregisterNetworkCallback(cb) } }
        callback = null
    }

    private fun probe(): NetworkStatus {
        val active = runCatching { connectivity?.activeNetwork }.getOrNull() ?: return NetworkStatus.OFFLINE
        val caps = runCatching { connectivity?.getNetworkCapabilities(active) }.getOrNull()
            ?: return NetworkStatus.OFFLINE
        return classify(caps)
    }

    private fun classify(caps: NetworkCapabilities): NetworkStatus {
        val usable = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return if (usable) NetworkStatus.ONLINE else NetworkStatus.OFFLINE
    }

    private companion object {
        const val TAG = "NetworkMonitor"
    }
}
