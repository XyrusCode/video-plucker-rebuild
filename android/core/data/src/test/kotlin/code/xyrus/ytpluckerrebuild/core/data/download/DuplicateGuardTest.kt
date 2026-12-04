package code.xyrus.ytpluckerrebuild.core.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
/**
 * The duplicate rule is "a file or ledger entry carrying this video's id". The id is the
 * `[id]` token both apps put in every output name, so these tests pin the parse and the match
 * on names alone: no file contents are read anywhere.
 */
class DuplicateGuardTest {

    private fun entry(id: String, title: String = "Title") = LedgerEntry(
        id = id,
        title = title,
        fileName = "$title [$id].mp4",
        sizeBytes = 1L,
        platform = "YouTube",
        downloadedAt = 1_000L,
    )

    @Test
    fun `reads the id from the bracket before the extension`() {
        assertEquals(
            "dQw4w9WgXcQ",
            DuplicateGuard.idFromFileName("Never Gonna Give You Up [dQw4w9WgXcQ].mp4"),
        )
    }

    @Test
    fun `takes the last bracket when the title has brackets of its own`() {
        assertEquals("abc-123", DuplicateGuard.idFromFileName("Live [remix] [abc-123].webm"))
    }

    @Test
    fun `returns null when the name carries no id`() {
        assertNull(DuplicateGuard.idFromFileName("Plain title.mp4"))
        assertNull(DuplicateGuard.idFromFileName("notes.txt"))
    }

    @Test
    fun `strips the id and extension to recover the title`() {
        assertEquals("Live [remix]", DuplicateGuard.titleFromFileName("Live [remix] [abc-123].webm"))
        assertEquals("Plain title", DuplicateGuard.titleFromFileName("Plain title.mp4"))
    }

    @Test
    fun `a ledger entry with the same id is a duplicate`() {
        val match = DuplicateGuard.find("abc", listOf(entry("abc")), emptyList())
        assertNotNull(match)
        assertEquals(DuplicateSource.LEDGER, match!!.source)
    }

    @Test
    fun `a file with the id in its name is a duplicate even when the ledger is empty`() {
        val match = DuplicateGuard.find("abc", emptyList(), listOf("Title [abc].mp4"))
        assertNotNull(match)
        assertEquals(DuplicateSource.FILE, match!!.source)
        assertEquals("Title [abc].mp4", match.fileName)
    }

    @Test
    fun `matches on the id token, so a title the other platform sanitised still counts`() {
        // Windows strips ':' and '?' from titles; the id survives both sanitisers.
        val match = DuplicateGuard.find("dQw4w9WgXcQ", emptyList(), listOf("Video Title [dQw4w9WgXcQ].mp4"))
        assertNotNull(match)
    }

    @Test
    fun `does not match an id that only shares a prefix`() {
        assertNull(DuplicateGuard.find("dQw4w9WgXcQ", listOf(entry("dQw4w9WgXcQ2")), listOf("x [dQw4w9WgXcQ2].mp4")))
    }

    @Test
    fun `no match returns null`() {
        assertNull(DuplicateGuard.find("abc", listOf(entry("zzz")), listOf("Other [zzz].mp4")))
    }

    @Test
    fun `prefers the ledger when both sources match, because it carries the date`() {
        val match = DuplicateGuard.find("abc", listOf(entry("abc")), listOf("Title [abc].mp4"))
        assertEquals(DuplicateSource.LEDGER, match!!.source)
        assertEquals(1_000L, match.downloadedAt)
    }
}
