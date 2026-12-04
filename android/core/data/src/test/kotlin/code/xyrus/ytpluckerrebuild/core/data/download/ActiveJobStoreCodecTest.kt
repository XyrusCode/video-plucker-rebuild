package code.xyrus.ytpluckerrebuild.core.data.download

import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
/**
 * Round-trips the persistent paused/waiting job record. The encode/decode pair is deliberately
 * free of any Android dependency (no Context, no SharedPreferences) so it runs in plain JUnit —
 * the store itself is a thin read/write wrapper over these two functions.
 */
class ActiveJobStoreCodecTest {

    private val job = PersistedJob(
        jobId = "job-1756000000000",
        url = "https://www.youtube.com/watch?v=abc123",
        quality = Quality.P1080,
        title = "Some Video Title",
        percent = 42.5f,
        status = JobStatus.PAUSED,
        attemptCount = 1,
    )

    @Test
    fun `round-trips a single job`() {
        val decoded = ActiveJobStore.decode(ActiveJobStore.encode(listOf(job)))
        assertEquals(listOf(job), decoded)
    }

    @Test
    fun `round-trips several jobs preserving order`() {
        val second = job.copy(jobId = "job-2", status = JobStatus.WAITING_FOR_NETWORK, percent = 7f)
        val third = job.copy(jobId = "job-3", status = JobStatus.RUNNING, percent = 99f, attemptCount = 0)
        val decoded = ActiveJobStore.decode(ActiveJobStore.encode(listOf(job, second, third)))
        assertEquals(listOf(job, second, third), decoded)
    }

    @Test
    fun `encodes an empty list as an empty array`() {
        assertEquals(0, ActiveJobStore.decode(ActiveJobStore.encode(emptyList())).size)
    }

    @Test
    fun `decodes null as empty`() {
        assertTrue(ActiveJobStore.decode(null).isEmpty())
    }

    @Test
    fun `decodes blank as empty`() {
        assertTrue(ActiveJobStore.decode("").isEmpty())
    }

    @Test
    fun `decodes corrupt json as empty rather than throwing`() {
        assertTrue(ActiveJobStore.decode("{not json").isEmpty())
        assertTrue(ActiveJobStore.decode("[[[").isEmpty())
    }

    @Test
    fun `falls back to the default quality for an unknown id`() {
        val raw = """[{"jobId":"j","url":"u","quality":"nonsense","title":"t","percent":1,"status":"PAUSED","attemptCount":0}]"""
        val decoded = ActiveJobStore.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals(Quality.DEFAULT, decoded.first().quality)
    }

    @Test
    fun `falls back to paused for an unknown status`() {
        val raw = """[{"jobId":"j","url":"u","quality":"720","title":"t","percent":1,"status":"WAT","attemptCount":0}]"""
        val decoded = ActiveJobStore.decode(raw)
        assertEquals(JobStatus.PAUSED, decoded.first().status)
    }

    @Test
    fun `skips a record missing a required field instead of throwing`() {
        assertTrue(ActiveJobStore.decode("""[{"jobId":"j"}]""").isEmpty())
    }

    @Test
    fun `keeps the good records when one is malformed`() {
        val raw = """[{"jobId":"broken"},{"jobId":"j","url":"u","quality":"720","title":"t","percent":1,"status":"PAUSED","attemptCount":0}]"""
        val decoded = ActiveJobStore.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("j", decoded.first().jobId)
    }
}
