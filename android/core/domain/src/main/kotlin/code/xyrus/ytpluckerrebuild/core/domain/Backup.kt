package code.xyrus.ytpluckerrebuild.core.domain

data class BackupRestoreResult(
    val prefsKeys: Int,
    val cookieFiles: Int,
    val queueItems: Int,
    val skippedQueueItems: Int = 0,
    val ledgerEntries: Int = 0,
    val rejected: String? = null,
) {
    fun describe(): String = when {
        rejected != null -> "Nothing was restored: $rejected."
        else -> buildString {
            append("Restored $prefsKeys setting(s), $cookieFiles cookie set(s) and $queueItems queued item(s).")
            if (ledgerEntries > 0) append(" Merged $ledgerEntries download record(s).")
            if (skippedQueueItems > 0) append(" $skippedQueueItems queue row(s) were unreadable and left out.")
        }
    }
}

interface AppBackupService {
    fun exportJson(): String
    fun importJson(json: String): BackupRestoreResult
    fun suggestedFileName(versionName: String?): String
}
