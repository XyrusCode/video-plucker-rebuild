package code.xyrus.ytpluckerrebuild.core.data.prefs

import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsRepository
import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class BetaFlagsRepositoryImpl(
    private val prefs: AppPreferences,
    private val featureFlags: FeatureFlags,
    scope: CoroutineScope,
) : BetaFlagsRepository {

    private val _state = MutableStateFlow(read())
    override val state: StateFlow<BetaFlagsState> = _state.asStateFlow()

    init {
        scope.launch { prefs.browserOptIn.collectLatest { _state.value = read() } }
        scope.launch { prefs.animeOptIn.collectLatest { _state.value = read() } }
        scope.launch { prefs.bookmarksOptIn.collectLatest { _state.value = read() } }
        scope.launch { featureFlags.state.collectLatest { _state.value = read() } }
    }

    private fun read(): BetaFlagsState {
        val flags = featureFlags.state.value
        return BetaFlagsState(
            browserOptIn = prefs.browserOptIn.value,
            browserOptInAllowed = flags.browserOptInAllowed,
            browserForceEnabled = flags.browserForceEnabled,
            animeOptIn = prefs.animeOptIn.value,
            animeOptInAllowed = flags.animeOptInAllowed,
            bookmarksOptIn = prefs.bookmarksOptIn.value,
            ready = flags.ready,
        )
    }

    override fun setBrowserOptIn(enabled: Boolean) {
        prefs.setBrowserOptIn(enabled)
    }

    override fun setAnimeOptIn(enabled: Boolean) {
        prefs.setAnimeOptIn(enabled)
    }

    override fun setBookmarksOptIn(enabled: Boolean) {
        prefs.setBookmarksOptIn(enabled)
    }
}
