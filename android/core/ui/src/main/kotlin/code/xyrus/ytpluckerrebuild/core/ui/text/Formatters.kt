package code.xyrus.ytpluckerrebuild.core.ui.text

/**
 * "m:ss" or "h:mm:ss" for a duration in seconds. One home for every clock label in the app
 * (ETA, media duration, episode length).
 */
fun formatClock(seconds: Long): String {
    val total = seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Human file size: KB below 1 MB, then MB, then GB. Locale-aware decimal separator. */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024
    val gb = mb / 1024
    return when {
        gb >= 1 -> "%.1f GB".format(gb)
        mb >= 1 -> "%.1f MB".format(mb)
        else -> "%.0f KB".format(kb)
    }
}
