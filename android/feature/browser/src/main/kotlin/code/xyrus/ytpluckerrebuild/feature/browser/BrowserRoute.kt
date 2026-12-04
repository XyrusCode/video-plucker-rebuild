package code.xyrus.ytpluckerrebuild.feature.browser

import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import org.koin.androidx.compose.koinViewModel

internal class BrowserWebViewHandle {
    val webViewState = mutableStateOf<WebView?>(null)
    val webView: WebView? get() = webViewState.value
    var pendingUrl: String? = null
}

@Composable
fun BrowserRoute(
    onBack: () -> Unit,
    onOpenCookies: () -> Unit,
    onPrefillPluck: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: BrowserViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val webViewHandle = remember { BrowserWebViewHandle() }

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is BrowserEffect.LoadUrl -> {
                val webView = webViewHandle.webView
                if (webView == null) {
                    webViewHandle.pendingUrl = effect.url
                    return@CollectEffect
                }
                webViewHandle.pendingUrl = null
                val desired = if (isVkHostUrl(effect.url)) {
                    DESKTOP_USER_AGENT
                } else {
                    WebSettings.getDefaultUserAgent(context)
                }
                if (webView.settings.userAgentString != desired) {
                    webView.settings.userAgentString = desired
                }
                webView.loadUrl(effect.url)
            }
            BrowserEffect.NavigateBack -> webViewHandle.webView?.goBack()
            BrowserEffect.NavigateForward -> webViewHandle.webView?.goForward()
            BrowserEffect.Reload -> webViewHandle.webView?.reload()
            is BrowserEffect.ShowMessage -> {
                Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
            is BrowserEffect.PrefillPluck -> onPrefillPluck(effect.url)
        }
    }

    BrowserScreen(
        state = state,
        onEvent = viewModel::onEvent,
        webViewHandle = webViewHandle,
        onBack = onBack,
        onOpenCookies = onOpenCookies,
        modifier = modifier.testTag("browser_screen"),
    )
}
