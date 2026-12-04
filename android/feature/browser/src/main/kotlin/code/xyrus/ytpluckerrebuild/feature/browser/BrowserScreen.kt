package code.xyrus.ytpluckerrebuild.feature.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import code.xyrus.ytpluckerrebuild.core.domain.model.SUPPORTED_PLATFORMS
import code.xyrus.ytpluckerrebuild.core.domain.model.isWebUrl
import code.xyrus.ytpluckerrebuild.core.domain.model.webFallbackFromAppLink
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcTextField
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme

/** Ignore scroll jitter below this, so the bars don't flicker on a twitchy finger. */
private const val SCROLL_HIDE_THRESHOLD_PX = 8

/**
 * A desktop Chrome user agent for VK. The mobile VK login pushes visitors into the native app and
 * hides the classic email/password + QR flows; the desktop layout keeps them.
 */
internal const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/124.0.0.0 Safari/537.36"

/** True for any host that belongs to VK (vk.com / id.vk.com / vk.ru / vkvideo.ru). */
internal fun isVkHost(url: String): Boolean = isVkHostUrl(url)

/** Compose hands back whatever Context wraps the Activity, so unwrap rather than cast. */
internal fun Context.findActivity(): Activity? {
    var context: Context? = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    state: BrowserState,
    onEvent: (BrowserEvent) -> Unit,
    webViewHandle: BrowserWebViewHandle,
    onBack: () -> Unit,
    onOpenCookies: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val context = LocalContext.current
    val chromeVisible = remember { mutableStateOf(true) }
    val defaultUserAgent = remember(context) { WebSettings.getDefaultUserAgent(context) }
    val currentUrlRef = remember { mutableStateOf(state.currentUrl) }
    currentUrlRef.value = state.currentUrl
    val vkConsentGivenRef = remember { mutableStateOf(state.vkConsentGiven) }
    vkConsentGivenRef.value = state.vkConsentGiven
    var pendingMediaRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val request = pendingMediaRequest
        pendingMediaRequest = null
        if (granted) request?.grant(request.resources) else request?.deny()
    }

    fun applyUaForUrl(webView: WebView, url: String) {
        val desired = if (isVkHost(url)) DESKTOP_USER_AGENT else defaultUserAgent
        if (webView.settings.userAgentString != desired) {
            webView.settings.userAgentString = desired
        }
    }

    BackHandler {
        val webView = webViewHandle.webView
        if (webView != null && webView.canGoBack()) {
            webView.goBack()
        } else {
            onBack()
        }
    }

    // Restore the current page when the WebView is recreated after composition changes, unless a
    // fresh load was just requested (the WebView will be null/url-null in that case).
    LaunchedEffect(webViewHandle.webViewState.value) {
        val webView = webViewHandle.webViewState.value ?: return@LaunchedEffect
        val pending = webViewHandle.pendingUrl
        if (pending != null) {
            webViewHandle.pendingUrl = null
            if (isVkHost(pending) && !vkConsentGivenRef.value) {
                onEvent(BrowserEvent.VkNavigationBlocked(pending))
                return@LaunchedEffect
            }
            applyUaForUrl(webView, pending)
            webView.loadUrl(pending)
            return@LaunchedEffect
        }
        val restore = state.currentUrl.takeIf { it.isNotEmpty() && webView.url == null } ?: return@LaunchedEffect
        if (isVkHost(restore) && !vkConsentGivenRef.value) {
            onEvent(BrowserEvent.VkNavigationBlocked(restore))
            return@LaunchedEffect
        }
        applyUaForUrl(webView, restore)
        webView.loadUrl(restore)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bgBase)
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BrowserTopBar(
                state = state,
                onEvent = onEvent,
                onBack = onBack,
                onSaveCookies = {
                    val current = state.currentUrl
                    val cookies = runCatching { CookieManager.getInstance().getCookie(current) }.getOrNull()
                    onEvent(BrowserEvent.SaveSiteCookies(url = current, cookieString = cookies))
                },
            )

            if (state.loading) {
                LinearProgressIndicator(
                    progress = { state.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = c.bgAccent,
                    trackColor = c.layer02,
                )
            }

            AnimatedVisibility(visible = chromeVisible.value && state.hasPage) {
                BrowserPlatformRow(
                    onPickPlatform = { url -> onEvent(BrowserEvent.OpenUrl(url)) },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            setBackgroundColor(android.graphics.Color.parseColor("#0E0E0E"))
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    onEvent(BrowserEvent.ProgressChanged(newProgress))
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) onEvent(BrowserEvent.PageTitleChanged(title))
                                }

                                /**
                                 * QR / two-step sign-in flows ask the WebView for the camera. Grant
                                 * once the runtime CAMERA permission is held; otherwise request it.
                                 */
                                override fun onPermissionRequest(request: PermissionRequest) {
                                    val wantsMedia = request.resources.any {
                                        it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                                            it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                    }
                                    if (!wantsMedia) {
                                        request.deny()
                                        return
                                    }
                                    val activity = ctx.findActivity()
                                    if (activity == null || ContextCompat.checkSelfPermission(
                                            activity,
                                            Manifest.permission.CAMERA,
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        request.grant(request.resources)
                                    } else {
                                        pendingMediaRequest = request
                                        permissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                /**
                                 * Sites push visitors at their native app with custom schemes. Keep
                                 * every non-web scheme out of the WebView and follow the real page
                                 * the link smuggles along when there is one.
                                 */
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    if (!isWebUrl(url)) {
                                        webFallbackFromAppLink(url)?.let { view?.loadUrl(it) }
                                        return true
                                    }
                                    if (isVkHost(url) && !vkConsentGivenRef.value) {
                                        onEvent(BrowserEvent.VkNavigationBlocked(url))
                                        return true
                                    }
                                    if (view != null) applyUaForUrl(view, url)
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (url != null) {
                                        val targetView = view ?: webViewHandle.webView
                                        if (targetView != null) applyUaForUrl(targetView, url)
                                        onEvent(BrowserEvent.PageStarted(url))
                                    }
                                    chromeVisible.value = true
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    if (url != null) {
                                        onEvent(
                                            BrowserEvent.NavigationStateChanged(
                                                canGoBack = view?.canGoBack() == true,
                                                canGoForward = view?.canGoForward() == true,
                                            ),
                                        )
                                        // Keep the address/flag in sync for SPA navigations.
                                        if (url != currentUrlRef.value) {
                                            onEvent(BrowserEvent.PageNavigated(url))
                                        }
                                    }
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    onEvent(
                                        BrowserEvent.PageFinished(
                                            url = url,
                                            canGoBack = view.canGoBack(),
                                            canGoForward = view.canGoForward(),
                                            title = view.title,
                                        ),
                                    )
                                    view.evaluateJavascript(
                                        "(function(){if(window.__vpChrome)return;window.__vpChrome=true;" +
                                            "var lastY=window.scrollY||0;function emit(){var y=window.scrollY||" +
                                            "document.documentElement.scrollTop||document.body.scrollTop||0;" +
                                            "var dy=y-lastY;lastY=y;try{VpChrome.onScroll(dy,y<=0);}catch(e){}}" +
                                            "window.addEventListener('scroll',emit,{passive:true});" +
                                            "document.addEventListener('scroll',emit,{passive:true,capture:true});" +
                                            "var tY=null;document.addEventListener('touchstart',function(e){tY=" +
                                            "e.touches[0].clientY;},{passive:true});document.addEventListener(" +
                                            "'touchmove',function(e){if(tY==null)return;var dy=tY-e.touches[0].clientY;" +
                                            "tY=e.touches[0].clientY;try{VpChrome.onScroll(dy,(window.scrollY||0)<=0&&dy<0);}" +
                                            "catch(e){}},{passive:true});})();",
                                        null,
                                    )
                                }
                            }
                            addJavascriptInterface(
                                object {
                                    @android.webkit.JavascriptInterface
                                    fun onScroll(dy: Int, atTop: Boolean) {
                                        post {
                                            when {
                                                atTop -> chromeVisible.value = true
                                                dy > SCROLL_HIDE_THRESHOLD_PX -> chromeVisible.value = false
                                                dy < -SCROLL_HIDE_THRESHOLD_PX -> chromeVisible.value = true
                                            }
                                        }
                                    }
                                },
                                "VpChrome",
                            )
                            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                                val dy = scrollY - oldScrollY
                                when {
                                    scrollY <= 0 -> chromeVisible.value = true
                                    dy > SCROLL_HIDE_THRESHOLD_PX -> chromeVisible.value = false
                                    dy < -SCROLL_HIDE_THRESHOLD_PX -> chromeVisible.value = true
                                }
                            }
                            webViewHandle.webViewState.value = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { webView ->
                        webViewHandle.webViewState.value = null
                        webView.stopLoading()
                        webView.destroy()
                    },
                )

                if (!state.hasPage) {
                    BrowserLanding(
                        onPick = { url -> onEvent(BrowserEvent.OpenUrl(url)) },
                    )
                }
            }
        }

        if (state.isVideoPage) {
            FloatingActionButton(
                onClick = { onEvent(BrowserEvent.PluckCurrent) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = OcSpacing.lg),
                containerColor = c.bgAccent,
                contentColor = c.onAccent,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Pluck this video",
                )
            }
        }
    }

    state.pendingVkUrl?.let { vkUrl ->
        val host = runCatching { Uri.parse(vkUrl).host }.getOrNull() ?: "this site"
        AlertDialog(
            onDismissRequest = { onEvent(BrowserEvent.VkConsentDismissed) },
            containerColor = c.layer01,
            title = { Text("Adult Content Notice", color = c.textBase) },
            text = {
                Text(
                    "This site may contain adult content and requires you to be 18 or older. " +
                        "Open $host anyway?",
                    color = c.textMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(BrowserEvent.VkConsentAccepted) }) {
                    Text("Open anyway", color = c.textAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(BrowserEvent.VkConsentDismissed) }) {
                    Text("Cancel", color = c.textMuted)
                }
            },
        )
    }
}

@Composable
private fun BrowserTopBar(
    state: BrowserState,
    onEvent: (BrowserEvent) -> Unit,
    onBack: () -> Unit,
    onSaveCookies: () -> Unit,
) {
    val c = OcTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bgBase)
            .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            OcIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = "Close browser",
                onClick = onBack,
                tint = c.iconMuted,
            )
            OcIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                onClick = { onEvent(BrowserEvent.GoBack) },
                enabled = state.canGoBack,
                tint = if (state.canGoBack) c.iconBase else c.iconMuted,
            )
            OcIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Forward",
                onClick = { onEvent(BrowserEvent.GoForward) },
                enabled = state.canGoForward,
                tint = if (state.canGoForward) c.iconBase else c.iconMuted,
            )
            OcTextField(
                value = state.inputUrl,
                onValueChange = { onEvent(BrowserEvent.InputChanged(it)) },
                placeholder = "Paste URL or search...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            OcIconButton(
                icon = Icons.Outlined.Search,
                contentDescription = "Go",
                onClick = { onEvent(BrowserEvent.UrlSubmitted) },
                tint = c.iconMuted,
            )
            OcIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "Reload",
                onClick = { onEvent(BrowserEvent.Reload) },
                tint = c.iconMuted,
            )
            OcIconButton(
                icon = Icons.Outlined.Cookie,
                contentDescription = "Save site cookies",
                onClick = onSaveCookies,
                tint = c.iconMuted,
            )
        }
        if (state.pageTitle.isNotBlank() && state.hasPage) {
            Text(
                text = state.pageTitle,
                style = MaterialTheme.typography.labelSmall,
                color = c.textFaint,
                maxLines = 1,
            )
        }
        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = c.danger.fg,
            )
        }
    }
}

@Composable
private fun BrowserPlatformRow(onPickPlatform: (String) -> Unit) {
    val c = OcTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            SUPPORTED_PLATFORMS.forEach { platform ->
                val color = Color(platform.argb)
                TextButton(
                    onClick = { onPickPlatform(platform.homeUrl) },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = platform.name,
                        fontWeight = FontWeight.SemiBold,
                        color = color,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        HorizontalDivider(color = c.borderMuted)
    }
}

@Composable
private fun BrowserLanding(onPick: (String) -> Unit) {
    val c = OcTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgBase)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OcSpacing.xl, vertical = OcSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(OcSpacing.md))
        Text(
            text = "Where to?",
            style = MaterialTheme.typography.headlineSmall,
            color = c.textBase,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Open a site, browse to a video, then tap the pluck button that appears.",
            color = c.textMuted,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(OcSpacing.xs))
        SUPPORTED_PLATFORMS.forEach { platform ->
            val color = Color(platform.argb)
            OcCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onPick(platform.homeUrl) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(color, RoundedCornerShape(999.dp)),
                    )
                    Text(
                        text = "Open ${platform.name}",
                        fontWeight = FontWeight.SemiBold,
                        color = c.textBase,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}
