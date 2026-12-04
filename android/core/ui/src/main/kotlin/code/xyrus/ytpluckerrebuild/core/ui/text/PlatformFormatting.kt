package code.xyrus.ytpluckerrebuild.core.ui.text

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.text.NumberFormat

/** Integer with the grouping separators of the current locale, e.g. `19,952` or `19.952`. */
fun formatInteger(value: Long): String = NumberFormat.getIntegerInstance().format(value)

/** Abbreviated localized relative time at minute resolution, e.g. "5 min ago". */
internal fun formatRelativeTime(timestamp: Long, now: Long): String = DateUtils.getRelativeTimeSpanString(
    timestamp,
    now,
    DateUtils.MINUTE_IN_MILLIS,
    DateUtils.FORMAT_ABBREV_RELATIVE,
).toString()

/** Short localized file size, e.g. "1.2 MB", as the platform shows it. */
@Composable
fun formatFileSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)
