package code.xyrus.ytpluckerrebuild.feature.browser

import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.model.platformForHost
import code.xyrus.ytpluckerrebuild.core.domain.model.platformForVideoUrl
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import java.net.URI

class BrowserViewModel(
    private val preferences: AppPreferences,
) : BaseViewModel<BrowserState, BrowserEvent, BrowserEffect>(BrowserState()) {

    override fun onEvent(event: BrowserEvent) {
        when (event) {
            is BrowserEvent.InputChanged -> updateState { it.copy(inputUrl = event.value) }
            BrowserEvent.UrlSubmitted -> submitUrl(currentState.inputUrl)
            is BrowserEvent.OpenUrl -> submitUrl(event.url)
            is BrowserEvent.PageStarted -> onPageStarted(event.url)
            is BrowserEvent.PageNavigated -> onPageNavigated(event.url)
            is BrowserEvent.PageFinished -> onPageFinished(event.url, event.canGoBack, event.canGoForward, event.title)
            is BrowserEvent.ProgressChanged -> updateState { it.copy(progress = event.progress.coerceIn(0, 100)) }
            is BrowserEvent.NavigationStateChanged -> updateState {
                it.copy(canGoBack = event.canGoBack, canGoForward = event.canGoForward)
            }
            is BrowserEvent.PageTitleChanged -> updateState { it.copy(pageTitle = event.title) }
            is BrowserEvent.PageError -> updateState { it.copy(error = event.message, loading = false) }
            BrowserEvent.GoBack -> sendEffect(BrowserEffect.NavigateBack)
            BrowserEvent.GoForward -> sendEffect(BrowserEffect.NavigateForward)
            BrowserEvent.Reload -> sendEffect(BrowserEffect.Reload)
            BrowserEvent.PluckCurrent -> pluckCurrent()
            is BrowserEvent.SaveSiteCookies -> saveSiteCookies(event.url, event.cookieString)
            BrowserEvent.DismissError -> updateState { it.copy(error = null) }
            BrowserEvent.VkConsentAccepted -> acceptVkConsent()
            BrowserEvent.VkConsentDismissed -> updateState { it.copy(pendingVkUrl = null) }
            is BrowserEvent.VkNavigationBlocked -> {
                if (!currentState.vkConsentGiven) updateState { it.copy(pendingVkUrl = event.url) }
            }
        }
    }

    private fun submitUrl(input: String) {
        val url = normalizeInput(input) ?: return
        updateState { it.copy(inputUrl = url, error = null) }
        if (isVkHostUrl(url) && !currentState.vkConsentGiven) {
            updateState { it.copy(pendingVkUrl = url) }
            return
        }
        sendEffect(BrowserEffect.LoadUrl(url))
    }

    private fun acceptVkConsent() {
        val url = currentState.pendingVkUrl ?: return
        updateState { it.copy(vkConsentGiven = true, pendingVkUrl = null) }
        sendEffect(BrowserEffect.LoadUrl(url))
    }

    private fun onPageStarted(url: String) {
        updateState {
            it.copy(
                currentUrl = url,
                inputUrl = url,
                loading = true,
                progress = 0,
                isVideoPage = platformForVideoUrl(url) != null,
                error = null,
            )
        }
    }

    private fun onPageNavigated(url: String) {
        updateState {
            it.copy(
                currentUrl = url,
                inputUrl = url,
                isVideoPage = platformForVideoUrl(url) != null,
            )
        }
    }

    private fun onPageFinished(
        url: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
        title: String?,
    ) {
        updateState {
            it.copy(
                currentUrl = url,
                inputUrl = url,
                loading = false,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                pageTitle = title?.takeIf(String::isNotBlank) ?: it.pageTitle,
                isVideoPage = platformForVideoUrl(url) != null,
            )
        }
    }

    private fun pluckCurrent() {
        val url = currentState.currentUrl.trim()
        if (url.isEmpty()) return
        sendEffect(BrowserEffect.PrefillPluck(url))
    }

    private fun saveSiteCookies(url: String, cookieString: String?) {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase()
        if (host.isNullOrBlank()) {
            sendEffect(BrowserEffect.ShowMessage("Open a site first to save its cookies"))
            return
        }
        val platform = platformForHost(host)
        if (platform == null) {
            sendEffect(BrowserEffect.ShowMessage("No cookie profile matches this site"))
            return
        }
        if (!platform.webLoginSuffices) {
            sendEffect(
                BrowserEffect.ShowMessage(
                    "${platform.name} needs an imported cookies.txt: Settings \u2192 Cookies \u2192 Import",
                ),
            )
            return
        }
        if (cookieString.isNullOrBlank()) {
            sendEffect(BrowserEffect.ShowMessage("No cookies found — log in to the site first"))
            return
        }
        preferences.setCookies(platform.cookieKey, cookieString)
        sendEffect(BrowserEffect.ShowMessage("Saved cookies for ${platform.name}"))
    }

    private fun normalizeInput(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            "https://$trimmed"
        } else {
            trimmed
        }
    }
}

internal fun isVkHostUrl(url: String): Boolean {
    val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
    return host == "vk.com" || host.endsWith(".vk.com") ||
        host == "vk.ru" || host.endsWith(".vk.ru") ||
        host == "vkvideo.ru" || host.endsWith(".vkvideo.ru")
}
