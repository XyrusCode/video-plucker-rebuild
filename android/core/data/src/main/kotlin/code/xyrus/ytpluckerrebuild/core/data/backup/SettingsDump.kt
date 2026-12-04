package code.xyrus.ytpluckerrebuild.core.data.backup

import android.content.Context
import android.content.SharedPreferences
import code.xyrus.ytpluckerrebuild.core.data.download.DownloadLedger
import code.xyrus.ytpluckerrebuild.core.data.download.LedgerCodec
import code.xyrus.ytpluckerrebuild.core.data.download.QueueStore
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
/**
 * Portable dump of everything an uninstall/reinstall cycle would otherwise destroy:
 * settings flags, per-site login cookies (WebView + imported cookies.txt contents),
 * and the persistent download queue.
 *
 * The dump contains live session cookies — treat the exported file like a password.
 *
 * Schema:
 * {
 *   "dumpVersion": 1,
 *   "appVersion": "6.4.2",
 *   "exportedAt": <epoch ms>,
 *   "prefs": { prefKey: value, ... },          // whitelisted keys only
 *   "cookieFiles": { "youtube.txt": "...", ... },
 *   "queue": [ QueuedItem... ]
 * }
 */
object SettingsDump {

    private const val DUMP_VERSION = 3

    /** Exact pref keys carried in a dump. */
    private val PREF_KEYS_EXACT = setOf(
        "browser_opt_in",
        "anime_opt_in",
        "bookmarks_opt_in",
        "terms_accepted",
        "walkthrough_seen",
        "auto_update",
        "auto_download",
        "auto_resume_downloads",
        "last_update_check",
        "custom_platform_keys",
    )

    private val PREF_KEY_PREFIXES = listOf("cookies_")

    fun create(context: Context): JSONObject {
        val sp = prefs(context)
        val all: Map<String, *> = sp.all

        val prefsJson = JSONObject()
        for ((key, value) in all) {
            if (!shouldCarry(key)) continue
            when (value) {
                is Set<*> -> prefsJson.put(key, JSONArray(value))
                else -> prefsJson.put(key, value)
            }
        }

        // Only files this app still has registered as a platform's cookies.
        //
        // "Clear cookie files" removes the cookie_file_<key> prefs but leaves the files on
        // disk, so a plain directory listing would export logins the user asked to forget and
        // a restore would hand them back. A file with no pref is not in use by anything.
        val cookieFiles = JSONObject()
        for (key in all.keys) {
            if (!key.startsWith("cookie_file_")) continue
            val path = all[key] as? String ?: continue
            val file = File(path)
            if (!file.isFile) continue
            val contents = try {
                file.readText()
            } catch (e: Exception) {
                continue
            }
            cookieFiles.put(file.name, contents)
        }

        val queueJson = JSONArray()
        QueueStore.current(context).forEach { item ->
            queueJson.put(
                JSONObject().apply {
                    put("itemId", item.itemId)
                    put("url", item.url)
                    put("quality", item.quality.id)
                    put("title", item.title)
                    put("thumbnailUrl", item.thumbnailUrl ?: "")
                    put("addedAt", item.addedAt)
                    put("videoId", item.videoId ?: "")
                },
            )
        }

        return JSONObject().apply {
            put("dumpVersion", DUMP_VERSION)
            put(
                "appVersion",
                context.packageManager
                    .getPackageInfo(context.packageName, 0).versionName ?: "",
            )
            put("exportedAt", System.currentTimeMillis())
            put("sourcePlatform", "android")
            put("prefs", prefsJson)
            put("cookieFiles", cookieFiles)
            put("queue", queueJson)
            put("ledger", LedgerCodec.toJson(DownloadLedger.current(context)))
        }
    }

    /**
     * Restores a dump into prefs + cookie files + queue. Returns counts so the caller
     * can confirm what happened. In-memory preference flows refresh on next launch,
     * so callers should prompt for a restart afterwards.
     */
    fun restore(context: Context, json: JSONObject): RestoreResult {
        // Refuse a dump from a newer format outright. Reading one is safe today because every
        // unknown key is dropped, but "safe" is not a property a format can keep by accident:
        // the day a v3 renames a key, this is the line that stops the restore.
        val dumpVersion = json.optInt("dumpVersion", 1)
        if (dumpVersion > DUMP_VERSION) {
            return RestoreResult(0, 0, 0, rejected = "dump format v$dumpVersion, this app reads up to v$DUMP_VERSION")
        }

        val editor = prefs(context).edit()

        val carried = restorablePrefs(json.optJSONObject("prefs") ?: JSONObject())
        carried.forEach { (key, value) -> editor.putValue(key, value) }
        editor.apply()

        // cookie_file_<key> is written in its own commit because it can only be built after the
        // file exists, which is after the prefs above have already landed. That is fine: the
        // pref is derived from the file we just wrote, never carried over from the source device,
        // so there is no stale path to commit early.
        val cookieEditor = prefs(context).edit()
        var restoredCookieFiles = 0
        val dir = File(context.filesDir, "cookies")
        dir.mkdirs()
        val cookieFiles = json.optJSONObject("cookieFiles") ?: JSONObject()
        for (name in cookieFiles.keys()) {
            if (!isSafeCookieFileName(name)) continue
            val contents = runCatching { cookieFiles.getString(name) }.getOrNull() ?: continue
            val target = File(dir, name)
            val wrote = runCatching { target.writeText(contents) }.isSuccess
            if (!wrote) continue
            restoredCookieFiles++
            cookieKeyForFileName(name)?.let { key ->
                // Only cookie_file_<key>. cookie_original_name_<key> is deliberately left alone:
                // it records the file the user picked, which is not the name we wrote here, and
                // CookieResolver falls back to it when the stored path is gone.
                cookieEditor.putString(AppPreferences.cookieFileKey(key), target.absolutePath)
            }
        }
        cookieEditor.apply()

        // One malformed entry must not abandon the rest. The old loop called getString
        // unguarded, so a dump with a queue row missing itemId or url threw after prefs and
        // cookies were already committed, and the caller reported a plain failure.
        var restoredQueueItems = 0
        var skippedQueueItems = 0
        val queueJson = json.optJSONArray("queue") ?: JSONArray()
        val items = buildList {
            for (i in 0 until queueJson.length()) {
                val o = queueJson.optJSONObject(i)
                val itemId = o?.optString("itemId").orEmpty()
                val url = o?.optString("url").orEmpty()
                if (itemId.isEmpty() || url.isEmpty()) {
                    skippedQueueItems++
                    continue
                }
                add(
                    QueuedItem(
                        itemId = itemId,
                        url = url,
                        quality = Quality.fromId(o.optString("quality")),
                        title = o.optString("title").ifEmpty { url },
                        thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotEmpty() },
                        addedAt = o.optLong("addedAt", 0L),
                        videoId = o.optString("videoId").takeIf { it.isNotEmpty() },
                    ),
                )
                restoredQueueItems++
            }
        }
        // Merge, never replace: a dump must not delete downloads the user still has parked.
        QueueStore.merge(context, items)

        // Absent ledger = nothing to add. It never clears the local ledger.
        val ledger = LedgerCodec.fromJson(json.optJSONArray("ledger"))
        DownloadLedger.merge(context, ledger)

        return RestoreResult(
            prefsKeys = carried.size,
            cookieFiles = restoredCookieFiles,
            queueItems = restoredQueueItems,
            skippedQueueItems = skippedQueueItems,
            ledgerEntries = ledger.size,
        )
    }

    data class RestoreResult(
        val prefsKeys: Int,
        val cookieFiles: Int,
        val queueItems: Int,
        val skippedQueueItems: Int = 0,
        val ledgerEntries: Int = 0,
        /** Set when the dump was refused outright; every other field is then zero. */
        val rejected: String? = null,
    ) {
        /** One line the user can act on, rather than a bare "import complete". */
        fun describe(): String = when {
            rejected != null -> "Nothing was restored: $rejected."
            else -> buildString {
                append("Restored $prefsKeys setting(s), $cookieFiles cookie set(s) and $queueItems queued item(s).")
                if (ledgerEntries > 0) append(" Merged $ledgerEntries download record(s).")
                if (skippedQueueItems > 0) append(" $skippedQueueItems queue row(s) were unreadable and left out.")
            }
        }
    }

    fun suggestedFileName(versionName: String?): String =
        "video-plucker-dump-${versionName ?: "backup"}-${System.currentTimeMillis()}.json"

    /**
     * The subset of a dump's `prefs` object that can actually be written back, already coerced to
     * the type SharedPreferences will store.
     *
     * A key is absent from the result if it is not whitelisted, or if its value has a type that
     * has no pref equivalent. Callers report [RestoreResult.prefsKeys] from the size of this map,
     * so a rejected value must not be counted.
     */
    internal fun restorablePrefs(prefsJson: JSONObject): Map<String, Any> {
        val carried = LinkedHashMap<String, Any>()
        for (key in prefsJson.keys()) {
            if (!shouldCarry(key)) continue
            val coerced: Any? = when (val raw = prefsJson.get(key)) {
                is Boolean, is Long, is Int, is String -> raw
                // A dump crossing a JavaScript layer (the desktop app) can round a long
                // through a double, because JSON has one number type. Only last_update_check
                // is a timestamp where that loses precision meaningfully; on any other key a
                // double means the value is malformed rather than 2^53-scale.
                is Double -> if (key == "last_update_check") raw.toLong() else null
                is JSONArray -> raw.toSet()
                else -> null
            }
            if (coerced != null) carried[key] = coerced
        }
        return carried
    }

    /**
     * The platform whose cookies live in [name], or null when no built-in platform claims it.
     *
     * `cookieFiles` is keyed by on-disk filename, which is not the platform key: X is stored as
     * `x.txt` under the key `twitter`. Without this reverse lookup a restored file has no pref
     * pointing at it, so it sits on disk unread.
     *
     * A desktop dump is the case that needs care. The desktop app names its cookie profiles
     * freely and sanitises the name rather than mapping it to a fixed one, so it writes files
     * like `vk_video.txt` for a platform this app calls `vk`. Those do not match a canonical
     * name, so an exact lookup leaves the most common desktop profile unbound.
     *
     * The fallback therefore matches the stem the way the desktop app's own cookie matcher
     * does: a profile whose name starts with a platform key serves that platform, longest key
     * first so `vk_video` cannot be claimed by a shorter prefix. Returns null for a custom
     * platform's file, for which there is genuinely nothing to infer, and the caller leaves
     * that platform's existing pref alone rather than guessing.
     */
    internal fun cookieKeyForFileName(name: String): String? {
        if (!isSafeCookieFileName(name)) return null
        val stem = name.substringBeforeLast('.').lowercase()
        if (stem.isEmpty()) return null

        AppPreferences.COOKIE_FILE_NAMES.entries.firstOrNull { it.value.equals(name, ignoreCase = true) }
            ?.let { return it.key }

        return AppPreferences.BUILT_IN_PLATFORM_KEYS
            .filter { stem.startsWith(it) }
            // Longest key wins, matching settings_cookie_file on the desktop side.
            .maxByOrNull { it.length }
    }

    /** Only flat, sane filenames are accepted back from a dump. */
    private fun isSafeCookieFileName(name: String): Boolean =
        !name.contains('/') && !name.contains('\\') && !name.contains("..")

    private fun shouldCarry(key: String): Boolean =
        key in PREF_KEYS_EXACT || PREF_KEY_PREFIXES.any { key.startsWith(it) }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(AppPreferences.PREFS_NAME, Context.MODE_PRIVATE)

    /** Writes one value produced by [restorablePrefs], which only emits types SharedPreferences stores. */
    private fun SharedPreferences.Editor.putValue(key: String, value: Any) {
        when (value) {
            is Boolean -> putBoolean(key, value)
            is Long -> putLong(key, value)
            is Int -> putInt(key, value)
            // restorablePrefs builds this from JSONArray.toSet(), which drops anything that is
            // not a string, so every element is already one.
            is Set<*> -> putStringSet(key, value.map { it.toString() }.toSet())
            is String -> putString(key, value)
        }
    }

    private fun JSONArray.toSet(): Set<String> =
        (0 until length()).mapNotNull { optString(it, null) }.toSet()
}
