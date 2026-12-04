package code.xyrus.ytpluckerrebuild.feature.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import code.xyrus.ytpluckerrebuild.feature.settings.resources.Res
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_reset_done
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notificationPermission = rememberNotificationPermissionState()
    val snackbarHostState = remember { SnackbarHostState() }
    val resetDone = stringResource(Res.string.settings_reset_done)

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            SettingsEffect.ResetDone -> snackbarHostState.showSnackbar(resetDone)
        }
    }

    SettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        notificationPermission = notificationPermission,
        snackbarHostState = snackbarHostState,
        modifier = modifier.testTag("settings_screen"),
    )
}
