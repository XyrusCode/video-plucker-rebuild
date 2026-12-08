package code.xyrus.ytpluckerrebuild.feature.cookies

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonSize
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpEmptyState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpLeadingMark
import code.xyrus.ytpluckerrebuild.core.ui.components.VpPillTone
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusPill
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSwitchRow
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTextField
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

@Composable
fun CookiesScreen(
    state: CookiesState,
    onEvent: (CookiesEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    var showAddDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val connected = state.platforms.filter { it.hasCookieFile || it.loggedIn }
    val available = state.platforms.filterNot { it.hasCookieFile || it.loggedIn }

    Column(modifier.fillMaxSize()) {
        VpTopBar(
            title = stringResource(R.string.cookies_title),
            subtitle = stringResource(R.string.cookies_subtitle),
            leading = {
                VpIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cookies_back),
                    onClick = onBack,
                    tint = c.iconMuted,
                    testTag = "cookies_back",
                )
            },
            actions = {
                VpStatusPill(
                    text = stringResource(R.string.cookies_connected_count, connected.size),
                    tone = if (connected.isEmpty()) VpPillTone.Neutral else VpPillTone.Secondary,
                    modifier = Modifier.padding(end = VpSpacing.sm),
                )
            },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VpSpacing.gutter)
                .padding(top = VpSpacing.md, bottom = VpSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            VpCard(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(VpSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
                    verticalAlignment = Alignment.Top,
                ) {
                    VpLeadingMark(color = c.info.fg, icon = Icons.Outlined.Info)
                    Text(
                        text = stringResource(R.string.cookies_intro),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!state.browserOptIn) {
                VpCard(Modifier.fillMaxWidth(), borderColor = c.warning.border, color = c.warning.bg) {
                    Text(
                        text = stringResource(R.string.cookies_browser_disabled),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.warning.fg,
                        modifier = Modifier.padding(VpSpacing.lg),
                    )
                }
            }

            state.lastImportMessage?.let { message ->
                VpCard(Modifier.fillMaxWidth(), borderColor = c.info.border, color = c.info.bg) {
                    Row(
                        modifier = Modifier.padding(start = VpSpacing.md, top = VpSpacing.xs, bottom = VpSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.info.fg,
                            modifier = Modifier.weight(1f),
                        )
                        VpIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cookies_close),
                            onClick = { onEvent(CookiesEvent.DismissMessage) },
                            tint = c.info.fg,
                        )
                    }
                }
            }

            if (state.importInProgress) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                    Text(
                        stringResource(R.string.cookies_importing),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }

            VpCard(Modifier.fillMaxWidth()) {
                VpSwitchRow(
                    title = stringResource(R.string.cookies_tiktok_fallback),
                    subtitle = stringResource(R.string.cookies_tiktok_fallback_desc),
                    checked = state.tiktokWebFallback,
                    onCheckedChange = { onEvent(CookiesEvent.SetTiktokWebFallback(it)) },
                    testTag = "tiktok_web_fallback",
                )
            }

            if (state.platforms.isEmpty()) {
                VpEmptyState(
                    icon = Icons.Outlined.Language,
                    title = stringResource(R.string.cookies_empty_title),
                    message = stringResource(R.string.cookies_empty_body),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (connected.isNotEmpty()) {
                VpSectionHeader(title = stringResource(R.string.cookies_connected))
                connected.forEach { platform ->
                    PlatformCookieRow(
                        platform = platform,
                        browserEnabled = state.browserOptIn,
                        onLogin = { onEvent(CookiesEvent.LoginRequested(platform.key)) },
                        onImport = { onEvent(CookiesEvent.ImportRequested(platform.key)) },
                        onClear = { onEvent(CookiesEvent.ClearPlatform(platform.key)) },
                        onRemove = { onEvent(CookiesEvent.RemoveCustomDomain(platform.key)) },
                        onLoginDisabledTap = {
                            Toast.makeText(context, context.getString(R.string.cookies_login_disabled), Toast.LENGTH_LONG).show()
                        },
                    )
                }
            }

            if (available.isNotEmpty()) {
                VpSectionHeader(title = stringResource(R.string.cookies_available))
                available.forEach { platform ->
                    PlatformCookieRow(
                        platform = platform,
                        browserEnabled = state.browserOptIn,
                        onLogin = { onEvent(CookiesEvent.LoginRequested(platform.key)) },
                        onImport = { onEvent(CookiesEvent.ImportRequested(platform.key)) },
                        onClear = { onEvent(CookiesEvent.ClearPlatform(platform.key)) },
                        onRemove = { onEvent(CookiesEvent.RemoveCustomDomain(platform.key)) },
                        onLoginDisabledTap = {
                            Toast.makeText(context, context.getString(R.string.cookies_login_disabled), Toast.LENGTH_LONG).show()
                        },
                    )
                }
            }

            VpButton(
                text = stringResource(R.string.cookies_add_site),
                onClick = { showAddDialog = true },
                variant = VpButtonVariant.Secondary,
                leadingIcon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth(),
                testTag = "add_custom_site",
            )
        }
    }

    if (showAddDialog) {
        AddCustomSiteDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { domain ->
                showAddDialog = false
                onEvent(CookiesEvent.AddCustomDomain(domain))
            },
        )
    }
}

@Composable
private fun PlatformCookieRow(
    platform: PlatformCookieState,
    browserEnabled: Boolean,
    onLogin: () -> Unit,
    onImport: () -> Unit,
    onClear: () -> Unit,
    onRemove: () -> Unit,
    onLoginDisabledTap: () -> Unit,
) {
    val c = VpTheme.colors
    val hasAnyCookies = platform.hasCookieFile || platform.loggedIn
    val statusText = when {
        platform.loggedIn -> stringResource(R.string.cookies_status_logged_in)
        platform.hasCookieFile -> stringResource(R.string.cookies_status_file)
        else -> stringResource(R.string.cookies_status_none)
    }
    val statusTone = when {
        platform.loggedIn -> VpPillTone.Secondary
        platform.hasCookieFile -> VpPillTone.Primary
        else -> VpPillTone.Neutral
    }

    VpCard(
        modifier = Modifier.fillMaxWidth().testTag("cookie_row_${platform.key}"),
        borderColor = if (hasAnyCookies) c.success.border else c.border,
    ) {
        Column(Modifier.fillMaxWidth().padding(VpSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                VpLeadingMark(
                    color = if (hasAnyCookies) c.success.fg else c.accent,
                    icon = Icons.Outlined.Language,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = platform.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary,
                        )
                        if (platform.isCustom) {
                            Spacer(Modifier.width(VpSpacing.sm))
                            Text(
                                text = stringResource(R.string.cookies_custom),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textTertiary,
                            )
                        }
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasAnyCookies) c.success.fg else c.textSecondary,
                    )
                }
                VpStatusPill(
                    text = if (hasAnyCookies) {
                        stringResource(R.string.cookies_connected)
                    } else {
                        stringResource(R.string.cookies_status_none)
                    },
                    tone = statusTone,
                )
            }
            Spacer(Modifier.height(VpSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasAnyCookies) {
                    VpButton(
                        text = stringResource(R.string.cookies_clear),
                        onClick = onClear,
                        variant = VpButtonVariant.Secondary,
                        size = VpButtonSize.Compact,
                        testTag = "cookie_clear_${platform.key}",
                    )
                    if (platform.isCustom) {
                        VpIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.cookies_remove, platform.displayName),
                            onClick = onRemove,
                            tint = c.danger.fg,
                            testTag = "cookie_remove_${platform.key}",
                        )
                    }
                } else {
                    if (platform.loginUrl != null) {
                        VpButton(
                            text = stringResource(R.string.cookies_login),
                            onClick = if (browserEnabled) onLogin else onLoginDisabledTap,
                            variant = VpButtonVariant.Secondary,
                            size = VpButtonSize.Compact,
                            testTag = "cookie_login_${platform.key}",
                        )
                    }
                    VpButton(
                        text = stringResource(R.string.cookies_import),
                        onClick = onImport,
                        variant = VpButtonVariant.Secondary,
                        size = VpButtonSize.Compact,
                        testTag = "cookie_import_${platform.key}",
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCustomSiteDialog(
    onDismiss: () -> Unit,
    onAdd: (domain: String) -> Unit,
) {
    val c = VpTheme.colors
    var domain by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalid = stringResource(R.string.cookies_domain_error)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        shape = RoundedCornerShape(VpRadius.xxl),
        title = { Text(stringResource(R.string.cookies_add_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                Text(
                    text = stringResource(R.string.cookies_add_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                VpTextField(
                    value = domain,
                    onValueChange = {
                        domain = it
                        error = null
                    },
                    label = stringResource(R.string.cookies_domain),
                    placeholder = stringResource(R.string.cookies_domain_hint),
                    error = error,
                    modifier = Modifier.testTag("custom_site_domain"),
                )
            }
        },
        confirmButton = {
            VpButton(
                text = stringResource(R.string.cookies_next),
                onClick = {
                    val cleaned = CookiesViewModel.normalizeDomain(domain)
                    if (cleaned.isBlank() || !cleaned.contains(".")) {
                        error = invalid
                    } else {
                        onAdd(cleaned)
                    }
                },
                size = VpButtonSize.Compact,
                testTag = "custom_site_next",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cookies_cancel), color = c.textSecondary)
            }
        },
    )
}

@Composable
internal fun LoginWebViewDialog(
    title: String,
    platformKey: String,
    loginUrl: String,
    cookieDomain: String,
    extraDomains: List<String>,
    onSave: (cookies: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val c = VpTheme.colors
    var isLoading by remember { mutableStateOf(true) }
    var pendingMediaRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val request = pendingMediaRequest
        pendingMediaRequest = null
        if (granted) {
            request?.grant(request.resources)
        } else {
            request?.deny()
        }
    }
    val useDesktopUa = remember(loginUrl) { isVkHost(loginUrl) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.canvas),
        ) {
            VpTopBar(
                title = title,
                leading = {
                    VpIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cookies_close),
                        onClick = onDismiss,
                        tint = c.iconMuted,
                    )
                },
                actions = {
                    VpButton(
                        text = stringResource(R.string.cookies_save),
                        onClick = {
                            val domains = (listOf(cookieDomain) + extraDomains).distinct()
                            val cookies = domains
                                .mapNotNull { CookieManager.getInstance().getCookie(it) }
                                .filter { it.isNotBlank() }
                                .joinToString("; ")
                            if (cookies.isBlank()) {
                                Toast.makeText(context, context.getString(R.string.cookies_no_cookies_found), Toast.LENGTH_SHORT).show()
                            } else if (platformKey == "twitter" &&
                                !cookies.contains("auth_token") && !cookies.contains("ct0")
                            ) {
                                Toast.makeText(context, context.getString(R.string.cookies_x_incomplete), Toast.LENGTH_LONG).show()
                            } else {
                                onSave(cookies)
                            }
                        },
                        size = VpButtonSize.Compact,
                        modifier = Modifier.padding(end = VpSpacing.sm),
                    )
                },
            )

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            if (useDesktopUa) settings.userAgentString = DESKTOP_USER_AGENT
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    if (newProgress == 100) isLoading = false
                                }

                                override fun onPermissionRequest(request: PermissionRequest) {
                                    val wantsMedia = request.resources.any {
                                        it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                                            it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                    }
                                    if (!wantsMedia) {
                                        request.deny()
                                        return
                                    }
                                    val activity = context.findActivity()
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
                            loadUrl(loginUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = c.accent,
                    )
                }
            }
        }
    }
}

private fun isVkHost(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
    return host == "vk.com" || host.endsWith(".vk.com") ||
        host == "vk.ru" || host.endsWith(".vk.ru") ||
        host == "vkvideo.ru" || host.endsWith(".vkvideo.ru")
}

private fun android.content.Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
