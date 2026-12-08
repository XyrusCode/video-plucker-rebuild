package code.xyrus.ytpluckerrebuild.feature.anime

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import org.koin.androidx.compose.koinViewModel

@Composable
fun AnimeRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: AnimeViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val handleBack: () -> Unit = {
        if (state.showDetail) {
            viewModel.onEvent(AnimeEvent.Back)
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is AnimeEffect.ShowMessage -> {
                Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    AnimeScreen(
        state = state,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        onBack = handleBack,
        modifier = modifier.testTag("anime_screen"),
    )
}
