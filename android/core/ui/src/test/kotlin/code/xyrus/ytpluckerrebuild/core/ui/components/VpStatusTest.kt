package code.xyrus.ytpluckerrebuild.core.ui.components

import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VpStatusTest {

    @Test
    fun `transfer activity matches the documented mapping`() {
        val active = setOf(JobStatus.RUNNING, JobStatus.QUEUED, JobStatus.PAUSED, JobStatus.WAITING_FOR_NETWORK)
        JobStatus.entries.forEach { status ->
            assertEquals(status in active, status.isActiveTransfer(), "wrong activity for $status")
        }
    }

    @Test
    fun `every status maps to a distinct icon`() {
        val names = JobStatus.entries.map { it.vpIcon().name }
        assertEquals(JobStatus.entries.size, names.toSet().size, "duplicate icon: $names")
        assertTrue(names.all { it.isNotBlank() })
    }
}
