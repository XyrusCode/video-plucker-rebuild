package code.xyrus.ytpluckerrebuild.core.data.history

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.edit
import code.xyrus.ytpluckerrebuild.core.data.download.MediaExporter
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadedFile
object HistoryStore {

    private val collections = listOf(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
    )

    private fun dismissedPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences("history_dismissed", Context.MODE_PRIVATE)

    private fun dismissedSet(context: Context): Set<String> =
        dismissedPrefs(context).getStringSet(DISMISSED_KEY, emptySet()) ?: emptySet()

    fun list(context: Context): List<DownloadedFile> {
        val dismissed = dismissedSet(context)
        val out = ArrayList<DownloadedFile>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
        )
        val (selection, args) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" to arrayOf("%${MediaExporter.ALBUM}%")
        } else {
            @Suppress("DEPRECATION")
            val dataCol = MediaStore.MediaColumns.DATA
            "$dataCol LIKE ?" to arrayOf("%${MediaExporter.ALBUM}%")
        }
        for (collection in collections) {
            runCatching {
                context.contentResolver.query(collection, projection, selection, args, null)?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                    while (c.moveToNext()) {
                        val id = c.getLong(idCol)
                        val uri = android.content.ContentUris.withAppendedId(collection, id)
                        if (uri.toString() in dismissed) continue
                        out += DownloadedFile(
                            uri = uri,
                            name = c.getString(nameCol) ?: "(unknown)",
                            mime = c.getString(mimeCol) ?: "application/octet-stream",
                            sizeBytes = c.getLong(sizeCol),
                            dateAddedSec = c.getLong(dateCol),
                        )
                    }
                }
            }
        }
        return out.sortedByDescending { it.dateAddedSec }
    }

    /**
     * Display names of every file this app has published, dismissed or not. A dismissed row only
     * hides it from the history list; the file is still in the gallery, so the duplicate check
     * must still see it.
     */
    fun displayNames(context: Context): List<String> {
        val names = ArrayList<String>()
        val (selection, args) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" to arrayOf("%${MediaExporter.ALBUM}%")
        } else {
            @Suppress("DEPRECATION")
            val dataCol = MediaStore.MediaColumns.DATA
            "$dataCol LIKE ?" to arrayOf("%${MediaExporter.ALBUM}%")
        }
        for (collection in collections) {
            runCatching {
                context.contentResolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                    selection,
                    args,
                    null,
                )?.use { c ->
                    val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    while (c.moveToNext()) c.getString(nameCol)?.let { names += it }
                }
            }
        }
        return names
    }

    fun dismiss(context: Context, uri: Uri) {
        val prefs = dismissedPrefs(context)
        val current = prefs.getStringSet(DISMISSED_KEY, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(uri.toString())
        prefs.edit { putStringSet(DISMISSED_KEY, current) }
    }

    fun dismissAll(context: Context) {
        val prefs = dismissedPrefs(context)
        val allUris = mutableSetOf<String>()
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val (selection, args) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" to arrayOf("%${MediaExporter.ALBUM}%")
        } else {
            @Suppress("DEPRECATION")
            val dataCol = MediaStore.MediaColumns.DATA
            "$dataCol LIKE ?" to arrayOf("%${MediaExporter.ALBUM}%")
        }
        for (collection in collections) {
            runCatching {
                context.contentResolver.query(collection, projection, selection, args, null)?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    while (c.moveToNext()) {
                        allUris.add(android.content.ContentUris.withAppendedId(collection, c.getLong(idCol)).toString())
                    }
                }
            }
        }
        prefs.edit { putStringSet(DISMISSED_KEY, allUris) }
    }

    /**
     * The gallery row for a file with this display name, or null when the file is gone from
     * the device. Used by History to wire Open/Share for log entries whose file is still present.
     */
    fun findByName(context: Context, displayName: String): DownloadedFile? {
        val (selection, args) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?" to
                arrayOf("%${MediaExporter.ALBUM}%", displayName)
        } else {
            @Suppress("DEPRECATION")
            val dataCol = MediaStore.MediaColumns.DATA
            "$dataCol LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?" to
                arrayOf("%${MediaExporter.ALBUM}%", displayName)
        }
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
        )
        for (collection in collections) {
            val match = runCatching {
                context.contentResolver.query(collection, projection, selection, args, null)?.use { c ->
                    if (!c.moveToNext()) null else {
                        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                        DownloadedFile(
                            uri = android.content.ContentUris.withAppendedId(collection, id),
                            name = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)) ?: "(unknown)",
                            mime = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)) ?: "application/octet-stream",
                            sizeBytes = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)),
                            dateAddedSec = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)),
                        )
                    }
                }
            }.getOrNull()
            if (match != null) return match
        }
        return null
    }

    fun openIntent(item: DownloadedFile): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(item.uri, item.mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Offers [file] to the system share sheet.
     *
     * No FileProvider is involved: the row already holds a `content://media/...` URI that
     * this app inserted, so handing it straight to another app only needs the read grant.
     *
     * The grant goes on the chooser as well as the send. The chooser runs in the system UI's
     * process and passes its own flags to whichever app the user picks; on the older
     * ResolverActivity path a grant that exists only on the send is not forwarded, and the
     * receiving app gets a permission denial instead of the file.
     */
    fun shareIntent(file: DownloadedFile): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = file.mime
            putExtra(Intent.EXTRA_STREAM, file.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, null).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private const val DISMISSED_KEY = "dismissed_uris"
}
