package code.xyrus.ytpluckerrebuild

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.domain.AppLock
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.platform.DeviceAuthResult
import code.xyrus.ytpluckerrebuild.core.ui.platform.rememberDeviceAuthenticator
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme
import code.xyrus.ytpluckerrebuild.core.ui.theme.isDark
import code.xyrus.ytpluckerrebuild.feature.settings.SettingsRoute
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** The two destinations of the minimal shell. */
private enum class Route { Home, Settings }

/**
 * Root of the app: applies the theme, gates the content behind the app lock and switches between
 * the home placeholder and Settings. A full navigation graph arrives with the downloader features.
 */
@Composable
fun VideoPluckerApp(modifier: Modifier = Modifier) {
    val settingsRepository: SettingsRepository = koinInject()
    val appLock: AppLock = koinInject()
    val settings by settingsRepository.settings.collectAsStateWithLifecycle()
    val locked by appLock.locked.collectAsStateWithLifecycle()

    OcTheme(darkTheme = settings.theme.isDark()) {
        Box(modifier.fillMaxSize().background(OcTheme.colors.bgBase)) {
            var route by rememberSaveable { mutableStateOf(Route.Home) }
            when (route) {
                Route.Home -> HomeScreen(onOpenSettings = { route = Route.Settings })
                Route.Settings -> SettingsRoute(onBack = { route = Route.Home })
            }
            if (locked) LockOverlay(appLock)
        }
    }
}

@Composable
private fun HomeScreen(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(OcSpacing.gutter).testTag("home_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineSmall,
            color = OcTheme.colors.textBase,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = OcTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = OcSpacing.sm),
        )
        OcButton(
            text = stringResource(R.string.home_settings),
            onClick = onOpenSettings,
            variant = OcButtonVariant.Secondary,
            modifier = Modifier.padding(top = OcSpacing.xl).testTag("open_settings"),
        )
    }
}

@Composable
private fun LockOverlay(appLock: AppLock) {
    val authenticator = rememberDeviceAuthenticator()
    val scope = rememberCoroutineScope()
    val promptTitle = stringResource(R.string.lock_prompt_title)
    val promptSubtitle = stringResource(R.string.lock_prompt_subtitle)
    var prompting by remember { mutableStateOf(false) }

    suspend fun prompt() {
        if (prompting) return
        prompting = true
        appLock.authenticating(true)
        val result = authenticator.authenticate(promptTitle, promptSubtitle)
        appLock.authenticating(false)
        prompting = false
        if (result == DeviceAuthResult.Success) appLock.unlock()
    }

    LaunchedEffect(Unit) { prompt() }

    Column(
        modifier = Modifier.fillMaxSize().background(OcTheme.colors.bgBase).testTag("lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.lock_title),
            style = MaterialTheme.typography.titleLarge,
            color = OcTheme.colors.textBase,
        )
        Text(
            text = stringResource(R.string.lock_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = OcTheme.colors.textMuted,
            modifier = Modifier.padding(top = OcSpacing.sm),
        )
        OcButton(
            text = stringResource(R.string.lock_unlock),
            onClick = { scope.launch { prompt() } },
            modifier = Modifier.padding(top = OcSpacing.lg).testTag("unlock_button"),
        )
    }
}
