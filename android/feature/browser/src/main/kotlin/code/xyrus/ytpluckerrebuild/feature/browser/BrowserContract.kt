package code.xyrus.ytpluckerrebuild.feature.browser

data class BrowserState(
    val inputUrl: String = "",
    val currentUrl: String = "",
    val pageTitle: String = "",
    val loading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isVideoPage: Boolean = false,
    val error: String? = null,
    val vkConsentGiven: Boolean = false,
    val pendingVkUrl: String? = null,
) {
    val hasPage: Boolean get() = currentUrl.isNotEmpty()
}

sealed interface BrowserEvent {
    data class InputChanged(val value: String) : BrowserEvent
    data object UrlSubmitted : BrowserEvent
    data class OpenUrl(val url: String) : BrowserEvent
    data class PageStarted(val url: String) : BrowserEvent
    data class PageNavigated(val url: String) : BrowserEvent
    data class PageFinished(
        val url: String,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        val title: String?,
    ) : BrowserEvent
    data class ProgressChanged(val progress: Int) : BrowserEvent
    data class NavigationStateChanged(val canGoBack: Boolean, val canGoForward: Boolean) : BrowserEvent
    data class PageTitleChanged(val title: String) : BrowserEvent
    data class PageError(val message: String?) : BrowserEvent
    data object GoBack : BrowserEvent
    data object GoForward : BrowserEvent
    data object Reload : BrowserEvent
    data object PluckCurrent : BrowserEvent
    data class SaveSiteCookies(val url: String, val cookieString: String?) : BrowserEvent
    data object DismissError : BrowserEvent
    data object VkConsentAccepted : BrowserEvent
    data object VkConsentDismissed : BrowserEvent
    data class VkNavigationBlocked(val url: String) : BrowserEvent
}

sealed interface BrowserEffect {
    data class LoadUrl(val url: String) : BrowserEffect
    data object NavigateBack : BrowserEffect
    data object NavigateForward : BrowserEffect
    data object Reload : BrowserEffect
    data class ShowMessage(val message: String) : BrowserEffect
    data class PrefillPluck(val url: String) : BrowserEffect
}
