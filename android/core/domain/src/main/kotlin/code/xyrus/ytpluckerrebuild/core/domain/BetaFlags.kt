package code.xyrus.ytpluckerrebuild.core.domain

import kotlinx.coroutines.flow.StateFlow

data class BetaFlagsState(
    val browserOptIn: Boolean = false,
    val browserOptInAllowed: Boolean = true,
    val browserForceEnabled: Boolean = false,
    val animeOptIn: Boolean = false,
    val animeOptInAllowed: Boolean = true,
    val bookmarksOptIn: Boolean = true,
    val ready: Boolean = true,
)

interface BetaFlagsRepository {
    val state: StateFlow<BetaFlagsState>
    fun setBrowserOptIn(enabled: Boolean)
    fun setAnimeOptIn(enabled: Boolean)
    fun setBookmarksOptIn(enabled: Boolean)
}
