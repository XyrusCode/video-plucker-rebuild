package code.xyrus.ytpluckerrebuild.core.data.prefs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
/**
 * Feature flags. The old app backed these with Firebase Remote Config; the rebuild keeps the
 * same API shape with local defaults until a remote-config provider is wired. No FCM/silent-
 * update flags are carried over.
 */
class FeatureFlags {

    private val _state = MutableStateFlow(
        FeatureState(
            browserForceEnabled = DEFAULT_BROWSER_ENABLED,
            browserOptInAllowed = DEFAULT_BROWSER_OPT_IN_ALLOWED,
            animeOptInAllowed = DEFAULT_ANIME_OPT_IN_ALLOWED,
            ready = true,
        ),
    )
    val state: StateFlow<FeatureState> = _state.asStateFlow()

    val browserForceEnabled: Boolean
        get() = _state.value.browserForceEnabled
    val browserOptInAllowed: Boolean
        get() = _state.value.browserOptInAllowed

    val animeOptInAllowed: Boolean
        get() = _state.value.animeOptInAllowed

    data class FeatureState(
        val browserForceEnabled: Boolean = DEFAULT_BROWSER_ENABLED,
        val browserOptInAllowed: Boolean = DEFAULT_BROWSER_OPT_IN_ALLOWED,
        val animeOptInAllowed: Boolean = DEFAULT_ANIME_OPT_IN_ALLOWED,
        val ready: Boolean = false,
    )

    companion object {
        fun disabled(): FeatureFlags = FeatureFlags()

        private const val DEFAULT_BROWSER_ENABLED = false
        private const val DEFAULT_BROWSER_OPT_IN_ALLOWED = true
        private const val DEFAULT_ANIME_OPT_IN_ALLOWED = true
    }
}
