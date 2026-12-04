package code.xyrus.ytpluckerrebuild.core.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import code.xyrus.ytpluckerrebuild.core.data.cookies.CookieResolver
import code.xyrus.ytpluckerrebuild.core.data.download.DownloadLedger
import code.xyrus.ytpluckerrebuild.core.data.download.LedgerCodec
import code.xyrus.ytpluckerrebuild.core.data.download.LedgerEntry
import code.xyrus.ytpluckerrebuild.core.data.download.QueueStore
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import java.io.File
/**
 * Integration coverage for [SettingsDump.restore], which is where the whole feature actually
 * happens.
 *
 * The pure helpers around it are covered in [SettingsDumpTest]; what only a real
 * SharedPreferences and a real filesDir can show is whether the restored data is *reachable*.
 * That is the bug this feature was written to fix: the files landed on disk and nothing ever
 * pointed at them, so nothing noticed for as long as nobody restored across devices.
 *
 * Robolectric because restore needs Context, SharedPreferences and a file system.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsDumpRestoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs by lazy {
        context.getSharedPreferences(AppPreferences.PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val cookieDir by lazy { File(context.filesDir, "cookies") }

    @Before
    fun clear() {
        prefs.edit().clear().commit()
        context.getSharedPreferences("download_ledger", Context.MODE_PRIVATE).edit().clear().commit()
        QueueStore.save(context, emptyList())
        cookieDir.deleteRecursively()
    }

    private fun dump(
        prefsJson: JSONObject = JSONObject(),
        cookieFiles: JSONObject = JSONObject(),
        queue: JSONArray = JSONArray(),
        dumpVersion: Int = 2,
    ) = JSONObject().apply {
        put("dumpVersion", dumpVersion)
        put("appVersion", "7.1.0")
        put("exportedAt", 1_790_000_000_000L)
        put("prefs", prefsJson)
        put("cookieFiles", cookieFiles)
        put("queue", queue)
    }

    private fun netscape(host: String) =
        "# Netscape HTTP Cookie File\n$host\tTRUE\t/\tTRUE\t1800000000\tk\tv\n"

    // ---------------------------------------------------------------- cookie binding

    @Test
    fun `binds a restored cookie file to the X platform`() {
        // The whole reason this exists: x.txt lands on disk, and cookie_file_twitter is what
        // CookieResolver reads to find it.
        val result = SettingsDump.restore(
            context,
            dump(cookieFiles = JSONObject().put("x.txt", netscape(".x.com"))),
        )

        assertEquals(1, result.cookieFiles)
        val restored = File(cookieDir, "x.txt")
        assertTrue("x.txt was not written", restored.exists())

        val bound = prefs.getString(AppPreferences.cookieFileKey("twitter"), null)
        assertNotNull("no cookie_file_twitter was written", bound)
        assertEquals(restored.absolutePath, bound)
    }

    @Test
    fun `binds a desktop profile name to its platform`() {
        // The desktop app names its profiles freely. vk_video.txt does not match any
        // canonical filename, so an exact-match lookup leaves it unbound and unusable.
        SettingsDump.restore(
            context,
            dump(cookieFiles = JSONObject().put("vk_video.txt", netscape(".vk.com"))),
        )

        assertNotNull(
            "vk_video.txt was not bound to a platform",
            prefs.getString(AppPreferences.cookieFileKey("vk"), null),
        )
    }

    @Test
    fun `leaves the users original filename alone`() {
        // cookie_original_name_<key> is the fallback CookieResolver reaches for when the
        // stored path is gone, and it records the file the user picked. That is not the name
        // we wrote, and overwriting it destroys a value the restore cannot reproduce.
        SettingsDump.restore(
            context,
            dump(cookieFiles = JSONObject().put("x.txt", netscape(".x.com"))),
        )

        assertNull(
            "restore invented an original filename",
            prefs.getString(AppPreferences.cookieOriginalNameKey("twitter"), null),
        )
    }

    @Test
    fun `does not trust a cookie file path carried in the dump`() {
        // A cookie_file_<key> pref is an absolute path from the exporting machine. Carrying
        // it would point the phone at a path that does not exist here, and it would look
        // configured while failing at download time.
        val stale = JSONObject().put("cookie_file_twitter", "C:/Users/someone/files/cookies/x.txt")
        SettingsDump.restore(
            context,
            dump(
                prefsJson = JSONObject().put("cookie_file_twitter", stale),
                cookieFiles = JSONObject().put("x.txt", netscape(".x.com")),
            ),
        )

        assertEquals(
            File(cookieDir, "x.txt").absolutePath,
            prefs.getString(AppPreferences.cookieFileKey("twitter"), null),
        )
    }

    @Test
    fun `refuses a cookie file name that could escape the directory`() {
        val result = SettingsDump.restore(
            context,
            dump(
                cookieFiles = JSONObject()
                    .put("x.txt", netscape(".x.com"))
                    .put("../../escaped.txt", "should not be written"),
            ),
        )

        assertEquals(1, result.cookieFiles)
        assertTrue(File(cookieDir, "x.txt").exists())
        assertFalse(File(context.filesDir, "escaped.txt").exists())
        assertFalse(File(context.filesDir.parentFile, "escaped.txt").exists())
    }

    // ---------------------------------------------------------------- prefs

    @Test
    fun `restores the toggles the old whitelist dropped`() {
        val result = SettingsDump.restore(
            context,
            dump(
                prefsJson = JSONObject()
                    .put("bookmarks_opt_in", true)
                    .put("auto_resume_downloads", true),
            ),
        )

        assertEquals(2, result.prefsKeys)
        assertTrue(prefs.getBoolean("bookmarks_opt_in", false))
        assertTrue(prefs.getBoolean("auto_resume_downloads", false))
    }

    @Test
    fun `does not count a value it refused to write`() {
        val result = SettingsDump.restore(
            context,
            dump(prefsJson = JSONObject().put("auto_update", JSONObject().put("nested", 1))),
        )

        assertEquals(0, result.prefsKeys)
        assertFalse(prefs.contains("auto_update"))
    }

    // ---------------------------------------------------------------- queue

    @Test
    fun `skips an unreadable queue row instead of abandoning the restore`() {
        // The old loop called getString unguarded: one malformed row threw after prefs and
        // cookies were already committed, and the user was told the import had failed.
        val result = SettingsDump.restore(
            context,
            dump(
                queue = JSONArray()
                    .put(JSONObject().put("itemId", "a").put("url", "https://youtu.be/x").put("quality", "1080"))
                    .put(JSONObject().put("itemId", "b")) // no url
                    .put(JSONObject().put("url", "https://youtu.be/y")), // no itemId
            ),
        )

        assertEquals(1, result.queueItems)
        assertEquals(2, result.skippedQueueItems)
        assertTrue(result.describe().contains("2 queue row(s) were unreadable"))
    }

    @Test
    fun `the video id survives a queue round trip`() {
        val row = JSONObject()
            .put("itemId", "a")
            .put("url", "https://youtu.be/x")
            .put("videoId", "abc123")
        SettingsDump.restore(context, dump(queue = JSONArray().put(row)))
        assertEquals("abc123", QueueStore.current(context).single().videoId)
    }

    @Test
    fun `a queue row with no video id is still restored`() {
        val row = JSONObject().put("itemId", "a").put("url", "https://youtu.be/x")
        SettingsDump.restore(context, dump(queue = JSONArray().put(row)))
        assertNull(QueueStore.current(context).single().videoId)
    }

    @Test
    fun `a dump with no queue never deletes parked downloads`() {
        SettingsDump.restore(
            context,
            dump(queue = JSONArray().put(JSONObject().put("itemId", "a").put("url", "https://youtu.be/x"))),
        )
        assertEquals(1, QueueStore.current(context).size)

        SettingsDump.restore(context, dump())
        assertEquals(1, QueueStore.current(context).size)
    }

    @Test
    fun `restoring a queue row already parked does not duplicate it`() {
        val row = JSONObject().put("itemId", "a").put("url", "https://youtu.be/x")
        SettingsDump.restore(context, dump(queue = JSONArray().put(row)))
        SettingsDump.restore(context, dump(queue = JSONArray().put(row)))
        assertEquals(1, QueueStore.current(context).size)
    }

    // ---------------------------------------------------------------- ledger

    @Test
    fun `restores the ledger into the local ledger, merged`() {
        DownloadLedger.record(
            context,
            LedgerEntry("local", "Local", "Local [local].mp4", 1L, "YouTube", 10L),
        )
        val ledger = JSONArray(
            LedgerCodec.toJson(listOf(LedgerEntry("remote", "Remote", "Remote [remote].mp4", 2L, "TikTok", 20L))).toString(),
        )
        val result = SettingsDump.restore(context, dump().put("ledger", ledger))

        assertEquals(1, result.ledgerEntries)
        assertEquals(setOf("local", "remote"), DownloadLedger.current(context).map { it.id }.toSet())
    }

    @Test
    fun `a dump with no ledger leaves the local ledger alone`() {
        DownloadLedger.record(
            context,
            LedgerEntry("local", "Local", "Local [local].mp4", 1L, "YouTube", 10L),
        )
        SettingsDump.restore(context, dump())
        assertEquals(listOf("local"), DownloadLedger.current(context).map { it.id })
    }

    @Test
    fun `export carries the ledger`() {
        DownloadLedger.record(
            context,
            LedgerEntry("a", "A", "A [a].mp4", 1L, "YouTube", 10L),
        )
        val exported = SettingsDump.create(context)
        assertEquals("a", exported.getJSONArray("ledger").getJSONObject(0).getString("id"))
        assertEquals(3, exported.getInt("dumpVersion"))
    }

    // ---------------------------------------------------------------- version gate

    @Test
    fun `refuses a dump from a newer format`() {
        val result = SettingsDump.restore(
            context,
            dump(
                dumpVersion = 99,
                prefsJson = JSONObject().put("terms_accepted", true),
                cookieFiles = JSONObject().put("x.txt", netscape(".x.com")),
            ),
        )

        assertNotNull(result.rejected)
        assertEquals(0, result.prefsKeys)
        assertEquals(0, result.cookieFiles)
        assertFalse(prefs.contains("terms_accepted"))
        assertFalse(File(cookieDir, "x.txt").exists())
        assertTrue(result.describe().startsWith("Nothing was restored"))
    }

    @Test
    fun `still reads a version 1 dump`() {
        val result = SettingsDump.restore(
            context,
            dump(
                dumpVersion = 1,
                cookieFiles = JSONObject().put("x.txt", netscape(".x.com")),
            ),
        )
        assertNull(result.rejected)
        assertEquals(1, result.cookieFiles)
    }

    // ---------------------------------------------------------------- export

    @Test
    fun `export omits a cleared cookie file`() {
        // "Clear cookie files" drops the prefs but leaves the files on disk. A plain
        // directory listing would export logins the user asked to forget and hand them
        // back on the next restore.
        File(cookieDir, "x.txt").apply { parentFile?.mkdirs() }.writeText(netscape(".x.com"))
        File(cookieDir, "orphan.txt").writeText(netscape(".vk.com"))
        prefs.edit().putString(
            AppPreferences.cookieFileKey("twitter"),
            File(cookieDir, "x.txt").absolutePath,
        ).commit()

        val exported = SettingsDump.create(context)
        assertEquals(netscape(".x.com"), exported.getJSONObject("cookieFiles").getString("x.txt"))
        assertFalse(
            "a cookie file with no platform pref was exported",
            exported.getJSONObject("cookieFiles").has("orphan.txt"),
        )
    }

    @Test
    fun `round trips a dump through the filesystem`() {
        File(cookieDir, "tiktok.txt").apply { parentFile?.mkdirs() }.writeText(netscape(".tiktok.com"))
        prefs.edit()
            .putBoolean("auto_resume_downloads", true)
            .putString(AppPreferences.cookieFileKey("tiktok"), File(cookieDir, "tiktok.txt").absolutePath)
            .commit()
        QueueStore.save(context, emptyList())

        val exported = SettingsDump.create(context)
        prefs.edit().clear().commit()
        cookieDir.deleteRecursively()

        val restored = SettingsDump.restore(context, exported)
        assertEquals(1, restored.cookieFiles)
        assertTrue(prefs.getBoolean("auto_resume_downloads", false))
        assertNotNull(prefs.getString(AppPreferences.cookieFileKey("tiktok"), null))
    }
}
