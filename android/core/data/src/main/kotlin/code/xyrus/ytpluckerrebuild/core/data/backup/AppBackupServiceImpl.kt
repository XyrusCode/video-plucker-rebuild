package code.xyrus.ytpluckerrebuild.core.data.backup

import android.content.Context
import code.xyrus.ytpluckerrebuild.core.domain.AppBackupService
import code.xyrus.ytpluckerrebuild.core.domain.BackupRestoreResult
import org.json.JSONObject
class AppBackupServiceImpl(private val context: Context) : AppBackupService {
    override fun exportJson(): String = SettingsDump.create(context).toString()

    override fun importJson(json: String): BackupRestoreResult {
        val result = SettingsDump.restore(context, JSONObject(json))
        return BackupRestoreResult(
            prefsKeys = result.prefsKeys,
            cookieFiles = result.cookieFiles,
            queueItems = result.queueItems,
            skippedQueueItems = result.skippedQueueItems,
            ledgerEntries = result.ledgerEntries,
            rejected = result.rejected,
        )
    }

    override fun suggestedFileName(versionName: String?): String = SettingsDump.suggestedFileName(versionName)
}
