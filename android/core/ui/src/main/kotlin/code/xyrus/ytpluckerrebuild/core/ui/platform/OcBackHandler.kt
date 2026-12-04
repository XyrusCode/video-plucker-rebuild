package code.xyrus.ytpluckerrebuild.core.ui.platform

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/** Intercepts the system back action while [enabled]. */
@Composable
fun OcBackHandler(enabled: Boolean = true, onBack: () -> Unit) = BackHandler(enabled = enabled, onBack = onBack)
