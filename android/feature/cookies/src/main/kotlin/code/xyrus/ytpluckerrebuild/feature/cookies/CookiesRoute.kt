package code.xyrus.ytpluckerrebuild.feature.cookies

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

@Composable
fun CookiesRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: CookiesViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImportKey by remember { mutableStateOf<String?>(null) }
    var loginTarget by remember { mutableStateOf<CookiesEffect.OpenLogin?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val key = pendingImportKey ?: return@rememberLauncherForActivityResult
        pendingImportKey = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payload = withContext(Dispatchers.IO) { context.readCookieImport(uri) } ?: return@launch
            viewModel.onEvent(CookiesEvent.ImportCookieFile(key = key, fileName = payload.first, bytes = payload.second))
        }
    }

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is CookiesEffect.OpenLogin -> loginTarget = effect
            is CookiesEffect.LaunchFilePicker -> {
                pendingImportKey = effect.key
                importLauncher.launch(arrayOf("text/plain", "*/*"))
            }
            is CookiesEffect.ShowMessage -> {
                Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    CookiesScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        modifier = modifier.testTag("cookies_screen"),
    )

    val target = loginTarget
    if (target != null) {
        LoginWebViewDialog(
            title = stringResource(R.string.cookies_login_title, target.displayName),
            platformKey = target.key,
            loginUrl = target.loginUrl,
            cookieDomain = target.cookieDomain,
            extraDomains = target.extraDomains,
            onSave = { cookies ->
                viewModel.onEvent(CookiesEvent.SaveLoginCookies(target.key, cookies))
                loginTarget = null
            },
            onDismiss = { loginTarget = null },
        )
    }
}

private fun Context.readCookieImport(uri: Uri): Pair<String?, ByteArray>? = runCatching {
    val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
    }
    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
    name to bytes
}.getOrNull()
