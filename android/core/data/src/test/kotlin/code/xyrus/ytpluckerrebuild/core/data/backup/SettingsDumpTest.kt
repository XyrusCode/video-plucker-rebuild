package code.xyrus.ytpluckerrebuild.core.data.backup

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import code.xyrus.ytpluckerrebuild.core.data.cookies.CookieResolver
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import org.junit.Test
/**
 * Covers the two pure halves of [SettingsDump] that decide what a restored dump actually does.
 *
 * Both were bugs before this existed:
 *
 * - `cookieFiles` keys are filenames, not platform keys, and nothing rewrote the
 *   `cookie_file_<key>` pref after writing them. `CookieResolver` reads that pref to find the
 *   file, so cookies restored from a dump landed on disk and were never used again. That is
 *   invisible on the phone (you would only notice after a cross-device restore) and it is total
 *   for a desktop dump, which is the whole point of the format.
 * - The restored-key count was incremented even when the value's type was rejected, so the
 *   summary reported writes that never happened.
 *
 * Deliberately free of Context and SharedPreferences so it runs in plain JUnit.
 */
class SettingsDumpTest {

    private fun prefsJson(vararg pairs: Pair<String, Any>): JSONObject =
        JSONObject().apply { pairs.forEach { (k, v) -> put(k, v) } }

    // ---------------------------------------------------------------- cookieKeyForFileName

    @Test
    fun `maps the X cookie file to the twitter platform key`() {
        // The mismatch is the trap: the platform key is "twitter", the filename is "x.txt".
        assertEquals("twitter", SettingsDump.cookieKeyForFileName("x.txt"))
    }

    @Test
    fun `cookie file lookup ignores case`() {
        // The desktop app lowercases profile names on import, but a user-supplied file can
        // arrive as "YouTube.txt" from anywhere.
        assertEquals("youtube", SettingsDump.cookieKeyForFileName("YouTube.txt"))
        assertEquals("twitter", SettingsDump.cookieKeyForFileName("X.TXT"))
    }

    @Test
    fun `maps every built-in platform file`() {
        AppPreferences.BUILT_IN_PLATFORM_KEYS.forEach { key ->
            val fileName = AppPreferences.COOKIE_FILE_NAMES.getValue(key)
            assertEquals("no cookie key for $fileName", key, SettingsDump.cookieKeyForFileName(fileName))
        }
    }

    @Test
    fun `returns null for a file that belongs to no built-in platform`() {
        // Custom platforms keep whatever filename the user typed, so there is no key to infer.
        // The caller must leave their existing pref alone rather than guess.
        assertNull(SettingsDump.cookieKeyForFileName("my-side-project.txt"))
    }

    @Test
    fun `returns null for a traversing filename`() {
        assertNull(SettingsDump.cookieKeyForFileName("../../etc/passwd"))
        assertNull(SettingsDump.cookieKeyForFileName("sub/dir/x.txt"))
    }

    // ---------------------------------------------------------------- restorablePrefs

    @Test
    fun `carries the bookmarks and auto-resume toggles`() {
        // Both are live user settings that the whitelist used to omit, so they silently reset
        // to default on every restore.
        val result = SettingsDump.restorablePrefs(
            prefsJson(
                "bookmarks_opt_in" to true,
                "auto_resume_downloads" to false,
            ),
        )
        assertEquals(true, result["bookmarks_opt_in"])
        assertEquals(false, result["auto_resume_downloads"])
    }

    @Test
    fun `carries a cookie string for every built-in platform`() {
        val json = prefsJson(*AppPreferences.BUILT_IN_PLATFORM_KEYS.map { "cookies_$it" to "a=b" }.toTypedArray())
        val result = SettingsDump.restorablePrefs(json)
        AppPreferences.BUILT_IN_PLATFORM_KEYS.forEach { key ->
            assertEquals("cookies_$key", "a=b", result["cookies_$key"])
        }
    }

    @Test
    fun `drops a key outside the whitelist`() {
        // cookie_original_name_* is bookkeeping, not user intent, and an unknown key from a
        // newer app must not be blindly written into prefs.
        val result = SettingsDump.restorablePrefs(
            prefsJson("cookie_original_name_twitter" to "x.txt", "something_new" to 1),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `does not report a rejected value as restored`() {
        // The old loop incremented its counter after a `when` that could silently fall through
        // to `else -> continue`, so the summary claimed writes that never happened.
        val json = JSONObject().put("auto_update", JSONObject().put("nested", "object"))
        assertTrue(SettingsDump.restorablePrefs(json).isEmpty())
    }

    @Test
    fun `coerces a double last_update_check to a long`() {
        // A dump written by a JS implementation may carry every integer as a double.
        val result = SettingsDump.restorablePrefs(JSONObject().put("last_update_check", 1.5E9))
        assertEquals(1_500_000_000L, result["last_update_check"])
    }

    @Test
    fun `rejects a double on any other key`() {
        val result = SettingsDump.restorablePrefs(JSONObject().put("auto_download", 1.0))
        assertFalse(result.containsKey("auto_download"))
    }

    @Test
    fun `reads a string array as a string set`() {
        val result = SettingsDump.restorablePrefs(
            JSONObject().put("custom_platform_keys", JSONArray(listOf("alpha", "beta"))),
        )
        assertEquals(setOf("alpha", "beta"), result["custom_platform_keys"])
    }
}
