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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import code.xyrus.ytpluckerrebuild.core.domain.model.SUPPORTED_PLATFORMS
import code.xyrus.ytpluckerrebuild.core.domain.model.isWebUrl
import code.xyrus.ytpluckerrebuild.core.domain.model.webFallbackFromAppLink
import code.xyrus.ytpluckerrebuild.core.ui.components.VpBrandLockup
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonSize
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpDivider
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFab
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFilterChip
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpLeadingMark
import code.xyrus.ytpluckerrebuild.core.ui.components.VpProgressBar
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTextField
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpColors
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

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
    val c = VpTheme.colors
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
            .background(c.canvas)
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
                VpProgressBar(
                    progress = state.progress / 100f,
                    modifier = Modifier.fillMaxWidth(),
                    height = 2.dp,
                    trackColor = c.surfaceSunken,
                    animated = false,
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
                            setBackgroundColor(c.canvas.toArgb())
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
            VpFab(
                icon = Icons.Outlined.Download,
                contentDescription = stringResource(R.string.browser_pluck),
                onClick = { onEvent(BrowserEvent.PluckCurrent) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(VpSpacing.lg),
                testTag = "browser_pluck",
            )
        }
    }

    state.pendingVkUrl?.let { vkUrl ->
        val host = runCatching { Uri.parse(vkUrl).host }.getOrNull() ?: "this site"
        AlertDialog(
            onDismissRequest = { onEvent(BrowserEvent.VkConsentDismissed) },
            containerColor = c.surfaceRaised,
            title = { Text(stringResource(R.string.browser_vk_title), color = c.textPrimary) },
            text = {
                Text(
                    stringResource(R.string.browser_vk_body, host),
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(BrowserEvent.VkConsentAccepted) }) {
                    Text(stringResource(R.string.browser_open_anyway), color = c.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(BrowserEvent.VkConsentDismissed) }) {
                    Text(stringResource(R.string.browser_cancel), color = c.textSecondary)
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
    val c = VpTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surfaceSunken),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = VpSpacing.gutter, end = VpSpacing.xs, top = VpSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpBrandLockup(
                title = stringResource(R.string.browser_brand),
                modifier = Modifier.weight(1f),
            )
            VpIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.browser_close),
                onClick = onBack,
                tint = c.iconMuted,
                testTag = "browser_close",
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VpSpacing.gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
        ) {
            VpTextField(
                value = state.inputUrl,
                onValueChange = { onEvent(BrowserEvent.InputChanged(it)) },
                placeholder = stringResource(R.string.browser_url_placeholder),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onEvent(BrowserEvent.UrlSubmitted) }),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.weight(1f).testTag("browser_address"),
            )
            VpButton(
                text = stringResource(R.string.browser_go),
                onClick = { onEvent(BrowserEvent.UrlSubmitted) },
                size = VpButtonSize.Compact,
                leadingIcon = Icons.Outlined.Search,
                testTag = "browser_go",
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VpSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.browser_back),
                onClick = { onEvent(BrowserEvent.GoBack) },
                enabled = state.canGoBack,
                tint = if (state.canGoBack) c.icon else c.iconMuted,
                testTag = "browser_back",
            )
            VpIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = stringResource(R.string.browser_forward),
                onClick = { onEvent(BrowserEvent.GoForward) },
                enabled = state.canGoForward,
                tint = if (state.canGoForward) c.icon else c.iconMuted,
                testTag = "browser_forward",
            )
            VpIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.browser_reload),
                onClick = { onEvent(BrowserEvent.Reload) },
                tint = c.iconMuted,
                testTag = "browser_reload",
            )
            VpIconButton(
                icon = Icons.Outlined.Cookie,
                contentDescription = stringResource(R.string.browser_cookies),
                onClick = onSaveCookies,
                tint = c.iconMuted,
                testTag = "browser_cookies",
            )
            Text(
                text = state.pageTitle,
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f).padding(end = VpSpacing.sm),
            )
        }
        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = c.danger.fg,
                modifier = Modifier.padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.xs),
            )
        }
        VpDivider()
    }
}

@Composable
private fun BrowserPlatformRow(onPickPlatform: (String) -> Unit) {
    Column(modifier = Modifier.background(VpTheme.colors.surfaceSunken)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SUPPORTED_PLATFORMS.forEach { platform ->
                VpFilterChip(
                    text = platform.name,
                    selected = false,
                    onClick = { onPickPlatform(platform.homeUrl) },
                )
            }
        }
        VpDivider()
    }
}

@Composable
private fun BrowserLanding(onPick: (String) -> Unit) {
    val c = VpTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .verticalScroll(rememberScrollState())
            .padding(vertical = VpSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
    ) {
        VpCard(modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(VpSpacing.lg),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                VpLeadingMark(color = c.accent, icon = Icons.Outlined.Language)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.browser_landing_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = c.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.browser_landing_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                    )
                }
            }
        }
        VpSectionHeader(title = stringResource(R.string.browser_quick_sites))
        SUPPORTED_PLATFORMS.forEach { platform ->
            VpCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter),
                onClick = { onPick(platform.homeUrl) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(VpSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
                ) {
                    VpLeadingMark(color = platformAccent(c, platform.name), icon = Icons.Outlined.Language)
                    Text(
                        text = platform.name,
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = c.iconMuted,
                    )
                }
            }
        }
    }
}

/** Brand-ish tile tint per quick site, drawn from the semantic token set. */
private fun platformAccent(c: VpColors, name: String): Color = when {
    name.startsWith("YouTube") -> c.danger.fg
    name.startsWith("X") -> c.accent
    name.startsWith("TikTok") -> c.secondary
    name.startsWith("Instagram") -> c.tertiary
    name.startsWith("Facebook") -> c.info.fg
    name.startsWith("Reddit") -> c.danger.fg
    name.startsWith("VK") -> c.info.fg
    else -> c.accent
}
