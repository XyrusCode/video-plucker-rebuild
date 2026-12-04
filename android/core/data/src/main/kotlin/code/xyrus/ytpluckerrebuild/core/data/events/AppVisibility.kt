package code.xyrus.ytpluckerrebuild.core.data.events

import kotlinx.coroutines.flow.Flow

/** Whether any app UI is visible, for work that should pause in the background. */
internal interface AppVisibility {
    val isVisible: Flow<Boolean>
}
