package code.xyrus.ytpluckerrebuild.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import code.xyrus.ytpluckerrebuild.feature.settings.resources.Res
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_export_done
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_done
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_reset_done
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    downloadPreferences: DownloadPreferencesUi? = null,
    onSetDefaultQuality: (String) -> Unit = {},
    onSetMaxConcurrentDownloads: (Int) -> Unit = {},
    onSetAutoResume: (Boolean) -> Unit = {},
    onSetTiktokFallback: (Boolean) -> Unit = {},
    storageUsedBytes: Long = -1,
    storageFreeBytes: Long = -1,
) {
    val viewModel: SettingsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notificationPermission = rememberNotificationPermissionState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resetDone = stringResource(Res.string.settings_reset_done)
    val exportDone = stringResource(Res.string.settings_export_done)
    val importDone = stringResource(Res.string.settings_import_done)

    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri: Uri? ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult
        val wrote = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(json.toByteArray())
            } ?: error("Could not open file")
        }
        scope.launch {
            snackbarHostState.showSnackbar(
                wrote.fold(onSuccess = { exportDone }, onFailure = { it.message ?: "Export failed" }),
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (json.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar("Could not read the selected file.") }
            return@rememberLauncherForActivityResult
        }
        viewModel.onEvent(SettingsEvent.ImportDumpLoaded(json))
    }

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            SettingsEffect.ResetDone -> snackbarHostState.showSnackbar(resetDone)
            is SettingsEffect.ExportDump -> {
                pendingExportJson = effect.json
                exportLauncher.launch(effect.suggestedName)
            }
            is SettingsEffect.ImportFinished -> {
                snackbarHostState.showSnackbar("$importDone ${effect.result.describe()}")
            }
            is SettingsEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
        }
    }

    SettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        notificationPermission = notificationPermission,
        snackbarHostState = snackbarHostState,
        onExport = { viewModel.onEvent(SettingsEvent.ExportDumpRequested) },
        onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        modifier = modifier.testTag("settings_screen"),
        downloadPreferences = downloadPreferences,
        onSetDefaultQuality = onSetDefaultQuality,
        onSetMaxConcurrentDownloads = onSetMaxConcurrentDownloads,
        onSetAutoResume = onSetAutoResume,
        onSetTiktokFallback = onSetTiktokFallback,
        storageUsedBytes = storageUsedBytes,
        storageFreeBytes = storageFreeBytes,
    )
}
