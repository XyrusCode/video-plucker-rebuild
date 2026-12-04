package code.xyrus.ytpluckerrebuild.core.data.lock

import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository

/**
 * Whether the phone is somewhere the app lock does not ask: on a trusted Wi-Fi network (by name).
 */
internal class LockTrust(
    private val settings: SettingsRepository,
    private val networks: LockNetworks,
) {
    suspend fun trusted(): Boolean {
        val trustedWifi = settings.settings.value.appLockTrustedWifi
        if (trustedWifi.isEmpty()) return false
        val name = networks.currentName() ?: return false
        return name in trustedWifi
    }
}
