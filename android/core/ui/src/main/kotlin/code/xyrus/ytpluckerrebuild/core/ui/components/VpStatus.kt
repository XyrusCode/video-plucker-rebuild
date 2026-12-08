package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpStateColors
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/** Semantic transfer colors for a job state. */
@Composable
@ReadOnlyComposable
fun JobStatus.vpStateColors(): VpStateColors {
    val c = VpTheme.colors
    return when (this) {
        JobStatus.RUNNING -> c.downloading
        JobStatus.QUEUED -> c.queued
        JobStatus.PAUSED -> c.paused
        JobStatus.WAITING_FOR_NETWORK -> c.warning
        JobStatus.COMPLETED -> c.completed
        JobStatus.FAILED -> c.failed
        JobStatus.CANCELLED -> c.queued
    }
}

/** Icon for a job state, for status chips and row leading marks. */
fun JobStatus.vpIcon(): ImageVector = when (this) {
    JobStatus.RUNNING -> Icons.Outlined.Download
    JobStatus.QUEUED -> Icons.Outlined.Schedule
    JobStatus.PAUSED -> Icons.Outlined.Pause
    JobStatus.WAITING_FOR_NETWORK -> Icons.Outlined.WifiOff
    JobStatus.COMPLETED -> Icons.Outlined.CheckCircle
    JobStatus.FAILED -> Icons.Outlined.ErrorOutline
    JobStatus.CANCELLED -> Icons.Outlined.Cancel
}

/** True while a job still occupies the transfer list (not completed, failed or cancelled). */
fun JobStatus.isActiveTransfer(): Boolean = when (this) {
    JobStatus.RUNNING, JobStatus.QUEUED, JobStatus.PAUSED, JobStatus.WAITING_FOR_NETWORK -> true
    JobStatus.COMPLETED, JobStatus.FAILED, JobStatus.CANCELLED -> false
}
