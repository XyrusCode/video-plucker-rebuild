package code.xyrus.ytpluckerrebuild.core.data.history

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class HistoryCodecTest {

    private fun entry(id: String, at: Long = 1L, status: String = HistoryEntry.STATUS_COMPLETED) = HistoryEntry(
        id = id,
        url = "https://www.youtube.com/watch?v=$id",
        videoId = id,
        title = "T$id",
        platform = "YouTube",
        quality = "480",
        playlistMode = false,
        status = status,
        failureKind = if (status == HistoryEntry.STATUS_FAILED) "network" else null,
        fileName = "T$id [$id].mp4",
        sizeBytes = 42L,
        downloadedAt = at,
    )

    @Test
    fun `round trips every field through json`() {
        val original = listOf(entry("a", at = 5L), entry("b", status = HistoryEntry.STATUS_FAILED))
        val decoded = HistoryCodec.fromJson(HistoryCodec.toJson(original))
        assertEquals(original, decoded)
    }

    @Test
    fun `an entry without url decodes with a null link`() {
        val original = entry("a").copy(url = null, fileName = null, sizeBytes = null)
        val decoded = HistoryCodec.fromJson(HistoryCodec.toJson(listOf(original)))
        assertEquals(null, decoded.single().url)
        assertEquals(null, decoded.single().sizeBytes)
    }

    @Test
    fun `a missing section decodes to an empty log`() {
        assertTrue(HistoryCodec.fromJson(null).isEmpty())
    }

    @Test
    fun `skips a row without an id instead of abandoning the rest`() {
        val arr = JSONArray()
            .put(JSONObject().put("title", "no id"))
            .put(HistoryCodec.toJson(listOf(entry("ok"))).getJSONObject(0))
        val decoded = HistoryCodec.fromJson(arr)
        assertEquals(listOf("ok"), decoded.map { it.id })
    }

    @Test
    fun `the log is capped at the newest entries`() {
        val many = (0 until HistoryCodec.MAX_ENTRIES + 10).map { entry("e$it", at = it.toLong()) }
        val capped = HistoryCodec.cap(many)
        assertEquals(HistoryCodec.MAX_ENTRIES, capped.size)
        assertEquals("e10", capped.first().id)
    }

    @Test
    fun `failure kind is kept for failed entries only`() {
        val decoded = HistoryCodec.fromJson(
            HistoryCodec.toJson(listOf(entry("a", status = HistoryEntry.STATUS_FAILED))),
        )
        assertEquals("network", decoded.single().failureKind)
        assertEquals(HistoryEntry.STATUS_FAILED, decoded.single().status)
    }
}
