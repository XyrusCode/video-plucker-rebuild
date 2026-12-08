package code.xyrus.ytpluckerrebuild.feature.pluck

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun PluckRoute(
    onOpenBookmarks: () -> Unit,
    onOpenCookies: () -> Unit,
    onOpenAnime: () -> Unit,
    prefillUrl: String? = null,
    prefillQualityId: String? = null,
    onPrefillConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: PluckViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Re-read parked jobs and queue when returning to the screen (notification actions can mutate).
    LaunchedEffect(Unit) { viewModel.onEvent(PluckEvent.Refresh) }

    LaunchedEffect(prefillUrl, prefillQualityId) {
        val url = prefillUrl ?: return@LaunchedEffect
        viewModel.onEvent(PluckEvent.Prefill(url = url, qualityId = prefillQualityId ?: ""))
        onPrefillConsumed()
    }

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is PluckEffect.ShowMessage -> {
                scope.launch { snackbarHostState.showSnackbar(effect.message) }
            }
            is PluckEffect.OpenUrl -> {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effect.url)))
                }
            }
        }
    }

    PluckScreen(
        state = state,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        onOpenBookmarks = onOpenBookmarks,
        onOpenCookies = onOpenCookies,
        onOpenAnime = onOpenAnime,
        modifier = modifier.testTag("pluck_screen"),
    )
}
