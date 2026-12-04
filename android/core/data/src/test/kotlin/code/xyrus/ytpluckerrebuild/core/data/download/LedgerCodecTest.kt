package code.xyrus.ytpluckerrebuild.core.data.download

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class LedgerCodecTest {

    private fun entry(id: String, at: Long = 1L, title: String = "T$id") = LedgerEntry(
        id = id,
        title = title,
        fileName = "$title [$id].mp4",
        sizeBytes = 42L,
        platform = "TikTok",
        downloadedAt = at,
    )

    @Test
    fun `round trips every field through json`() {
        val original = listOf(entry("a", at = 5L))
        val decoded = LedgerCodec.fromJson(LedgerCodec.toJson(original))
        assertEquals(original, decoded)
    }

    @Test
    fun `a missing section decodes to an empty ledger`() {
        assertTrue(LedgerCodec.fromJson(null).isEmpty())
    }

    @Test
    fun `skips a row without an id instead of abandoning the rest`() {
        val arr = JSONArray()
            .put(JSONObject().put("title", "no id"))
            .put(LedgerCodec.toJson(listOf(entry("ok"))).getJSONObject(0))
        val decoded = LedgerCodec.fromJson(arr)
        assertEquals(listOf("ok"), decoded.map { it.id })
    }

    @Test
    fun `merge keeps the newest download for an id it already has`() {
        val local = listOf(entry("a", at = 10L, title = "local"))
        val incoming = listOf(entry("a", at = 20L, title = "remote"))
        val merged = LedgerCodec.merge(local, incoming)
        assertEquals(1, merged.size)
        assertEquals("remote", merged.single().title)
    }

    @Test
    fun `merge keeps the local copy when it is newer`() {
        val local = listOf(entry("a", at = 30L, title = "local"))
        val incoming = listOf(entry("a", at = 20L, title = "remote"))
        assertEquals("local", LedgerCodec.merge(local, incoming).single().title)
    }

    @Test
    fun `merge unions entries that only one side has`() {
        val merged = LedgerCodec.merge(listOf(entry("a")), listOf(entry("b")))
        assertEquals(setOf("a", "b"), merged.map { it.id }.toSet())
    }
}
