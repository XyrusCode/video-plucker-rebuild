package code.xyrus.ytpluckerrebuild.feature.pluck

import android.widget.Toast
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import org.koin.androidx.compose.koinViewModel

@Composable
fun PluckRoute(
    onOpenSettings: () -> Unit,
    onOpenCookies: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: PluckViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Re-read parked jobs and queue when returning to the screen (notification actions can mutate).
    LaunchedEffect(Unit) { viewModel.onEvent(PluckEvent.Refresh) }

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is PluckEffect.ShowMessage -> {
                Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
            is PluckEffect.OpenUrl -> {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(effect.url),
                        ),
                    )
                }
            }
        }
    }

    PluckScreen(
        state = state,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        onOpenSettings = onOpenSettings,
        onOpenCookies = onOpenCookies,
        modifier = modifier.testTag("pluck_screen"),
    )
}
