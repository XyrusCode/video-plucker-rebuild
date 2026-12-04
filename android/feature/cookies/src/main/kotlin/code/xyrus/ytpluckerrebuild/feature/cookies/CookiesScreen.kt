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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcTextField
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme

@Composable
fun CookiesScreen(
    state: CookiesState,
    onEvent: (CookiesEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    var showAddDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OcSpacing.gutter)
            .padding(bottom = OcSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Spacer(Modifier.height(OcSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OcIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                tint = c.iconMuted,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cookies",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textBase,
                )
                Text(
                    text = "Per-platform login and cookie import",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }
        }

        OcCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Log in or import a cookies.txt file per platform so yt-dlp can download age-restricted or private content.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(OcSpacing.lg),
            )
        }

        if (!state.browserOptIn) {
            OcCard(modifier = Modifier.fillMaxWidth(), borderColor = c.warning.border) {
                Text(
                    text = "Browser is disabled — WebView logins are unavailable. " +
                        "Enable the browser in Settings to log in, or use Import with a cookies.txt file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.warning.fg,
                    modifier = Modifier.padding(OcSpacing.lg),
                )
            }
        }

        OcCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(OcSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TikTok web fallback",
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.textBase,
                    )
                    Text(
                        text = "Use yt-dlp web_fallback for TikTok when the mobile API path is blocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                    )
                }
                Spacer(Modifier.width(OcSpacing.md))
                Switch(
                    checked = state.tiktokWebFallback,
                    onCheckedChange = { onEvent(CookiesEvent.SetTiktokWebFallback(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = c.onAccent,
                        checkedTrackColor = c.bgAccent,
                    ),
                    modifier = Modifier.testTag("tiktok_web_fallback"),
                )
            }
        }

        state.platforms.forEach { platform ->
            PlatformCookieRow(
                platform = platform,
                browserEnabled = state.browserOptIn,
                onLogin = { onEvent(CookiesEvent.LoginRequested(platform.key)) },
                onImport = { onEvent(CookiesEvent.ImportRequested(platform.key)) },
                onClear = { onEvent(CookiesEvent.ClearPlatform(platform.key)) },
                onRemove = { onEvent(CookiesEvent.RemoveCustomDomain(platform.key)) },
                onLoginDisabledTap = {
                    Toast.makeText(
                        context,
                        "Browser is disabled — enable it in Settings to log in, or use Import.",
                        Toast.LENGTH_LONG,
                    ).show()
                },
            )
        }

        OcButton(
            text = "Add custom site",
            onClick = { showAddDialog = true },
            variant = OcButtonVariant.Secondary,
            leadingIcon = Icons.Outlined.Add,
            modifier = Modifier.fillMaxWidth().testTag("add_custom_site"),
        )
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
    val c = OcTheme.colors
    val hasAnyCookies = platform.hasCookieFile || platform.loggedIn
    val statusText = when {
        platform.loggedIn -> "Logged in via WebView"
        platform.hasCookieFile -> "Cookie file loaded"
        else -> "No cookies"
    }
    val statusColor = if (hasAnyCookies) c.success.fg else c.textMuted

    OcCard(
        modifier = Modifier.fillMaxWidth().testTag("cookie_row_${platform.key}"),
        borderColor = if (hasAnyCookies) c.success.border else c.borderBase,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(OcSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(platform.colorArgb)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = platform.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.textBase,
                    )
                    if (platform.isCustom) {
                        Spacer(Modifier.width(OcSpacing.sm))
                        Text(
                            text = "custom",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                    }
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                )
            }

            if (hasAnyCookies) {
                OcButton(
                    text = "Clear",
                    onClick = onClear,
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                )
                if (platform.isCustom) {
                    OcIconButton(
                        icon = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove ${platform.displayName}",
                        onClick = onRemove,
                        tint = c.danger.fg,
                    )
                }
            } else {
                if (platform.loginUrl != null) {
                    if (browserEnabled) {
                        OcButton(
                            text = "Login",
                            onClick = onLogin,
                            variant = OcButtonVariant.Secondary,
                            compact = true,
                        )
                    } else {
                        OcButton(
                            text = "Login",
                            onClick = onLoginDisabledTap,
                            variant = OcButtonVariant.Secondary,
                            compact = true,
                        )
                    }
                    Spacer(Modifier.width(OcSpacing.xs))
                }
                OcButton(
                    text = "Import",
                    onClick = onImport,
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun AddCustomSiteDialog(
    onDismiss: () -> Unit,
    onAdd: (domain: String) -> Unit,
) {
    val c = OcTheme.colors
    var domain by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgBase,
        title = { Text("Add custom site", color = c.textBase) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                Text(
                    text = "Enter the site domain (e.g. vk.ru). You will then pick a cookies.txt file exported from your browser.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
                OcTextField(
                    value = domain,
                    onValueChange = {
                        domain = it
                        error = null
                    },
                    label = "Domain",
                    placeholder = "vk.ru",
                    error = error,
                )
            }
        },
        confirmButton = {
            OcButton(
                text = "Next – pick cookie file",
                onClick = {
                    val cleaned = CookiesViewModel.normalizeDomain(domain)
                    if (cleaned.isBlank() || !cleaned.contains(".")) {
                        error = "Enter a valid domain"
                    } else {
                        onAdd(cleaned)
                    }
                },
                compact = true,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textMuted)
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
    val c = OcTheme.colors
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
                .background(c.bgBase)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                OcIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    tint = c.iconMuted,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textBase,
                    modifier = Modifier.weight(1f),
                )
                OcButton(
                    text = "Save cookies",
                    onClick = {
                        val domains = (listOf(cookieDomain) + extraDomains).distinct()
                        val cookies = domains
                            .mapNotNull { CookieManager.getInstance().getCookie(it) }
                            .filter { it.isNotBlank() }
                            .joinToString("; ")
                        if (cookies.isBlank()) {
                            Toast.makeText(context, "No cookies found. Did you complete the login?", Toast.LENGTH_SHORT).show()
                        } else if (platformKey == "twitter" &&
                            !cookies.contains("auth_token") && !cookies.contains("ct0")
                        ) {
                            Toast.makeText(
                                context,
                                "X login looks incomplete — finish signing in, then Save again.",
                                Toast.LENGTH_LONG,
                            ).show()
                        } else {
                            onSave(cookies)
                        }
                    },
                    compact = true,
                    modifier = Modifier.padding(end = OcSpacing.sm),
                )
            }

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
                        color = c.bgAccent,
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
