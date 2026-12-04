package code.xyrus.ytpluckerrebuild.core.data.update

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import java.io.File
class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (id == -1L) return
        val prefs = context.getSharedPreferences(UpdateChecker.PREFS_NAME, Context.MODE_PRIVATE)
        val pendingId = prefs.getLong(UpdateChecker.KEY_PENDING_DOWNLOAD_ID, -1L)
        if (id != pendingId) return
        val name = prefs.getString(UpdateChecker.KEY_PENDING_DOWNLOAD_NAME, null) ?: return
        val version = prefs.getString(UpdateChecker.KEY_PENDING_DOWNLOAD_VERSION, null) ?: "update"

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(id)
        val cursor = downloadManager.query(query) ?: return
        cursor.use {
            if (!it.moveToFirst()) return
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            if (status != DownloadManager.STATUS_SUCCESSFUL) return
        }

        val file = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "${UpdateChecker.DOWNLOAD_SUBDIR}/$name",
        )
        if (!file.exists()) return

        postInstallNotification(context, file, version)
        prefs.edit()
            .remove(UpdateChecker.KEY_PENDING_DOWNLOAD_ID)
            .remove(UpdateChecker.KEY_PENDING_DOWNLOAD_NAME)
            .remove(UpdateChecker.KEY_PENDING_DOWNLOAD_VERSION)
            .apply()
    }

    private fun postInstallNotification(context: Context, file: File, version: String) {
        val channelId = "app_updates"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "App updates",
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            notificationManager.createNotificationChannel(channel)
        }
        val installIntent = UpdateChecker.installIntentForFile(context, file)
        val pending = PendingIntent.getActivity(
            context,
            version.hashCode(),
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = android.app.Notification.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Update ready")
            .setContentText("Tap to install Video Plucker $version")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(UPDATE_READY_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val UPDATE_READY_NOTIFICATION_ID = 4102
    }
}
