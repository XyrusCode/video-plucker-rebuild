package code.xyrus.ytpluckerrebuild.core.data.history

import android.content.Context
/**
 * Maps a downloaded file name to the original link it came from.
 *
 * MediaStore carries no custom columns, so the History tab cannot show a
 * file's source URL on its own. The mapping is recorded when the finished
 * file is exported and read back by the History row's Copy-link action. Its
 * own prefs file keeps it out of the version-3 backup dump, whose settings
 * block is a fixed schema shared with the desktop app.
 *
 * A file deleted outside the app (or a stream episode, which passes no url)
 * simply leaves an unused key behind.
 */
object HistoryUrlStore {
    private const val PREFS_NAME = "history_urls"

    fun record(context: Context, fileName: String, url: String) {
        if (url.isBlank()) return
        prefs(context).edit().putString(fileName, url).apply()
    }

    fun get(context: Context, fileName: String): String? =
        prefs(context).getString(fileName, null)

    fun remove(context: Context, fileName: String) {
        prefs(context).edit().remove(fileName).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
