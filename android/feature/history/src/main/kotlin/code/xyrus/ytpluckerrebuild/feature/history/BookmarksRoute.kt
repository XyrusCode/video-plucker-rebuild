package code.xyrus.ytpluckerrebuild.feature.history

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.mvi.CollectEffect
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

@Composable
fun BookmarksRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: BookmarksViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.onEvent(BookmarksEvent.RefreshOnce) }

    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
        delay(2_500)
        viewModel.onEvent(BookmarksEvent.ConsumeNotice)
    }

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is BookmarksEffect.OpenUrl -> {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effect.url)))
                }.onFailure {
                    Toast.makeText(context, "Couldn't open link", Toast.LENGTH_SHORT).show()
                }
            }
            is BookmarksEffect.ShowMessage -> {
                Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    BookmarksScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        modifier = modifier.testTag("bookmarks_screen"),
    )
}
