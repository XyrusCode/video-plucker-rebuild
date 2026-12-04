package code.xyrus.ytpluckerrebuild.core.data.download

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.isRecoverable
import org.json.JSONArray
import org.json.JSONObject
/**
 * A download that is still recoverable: paused, or parked waiting for the network to come back.
 *
 * Persisted so a park survives process death and reboot. Before this existed the paused-job list
 * lived only in [xyrus.code.ytplucker.service.DownloadService]'s in-memory maps, so a download
 * that was paused while the OS reclaimed the app was simply gone, partial file and all.
 *
 * No working-directory field: it is always `noBackupFilesDir/ytwork/<jobId>`, derived from the
 * job id, so recording it would only create a second thing to fall out of sync.
 */
data class PersistedJob(
    val jobId: String,
    val url: String,
    val quality: Quality,
    val title: String,
    val percent: Float,
    val status: JobStatus,
    val attemptCount: Int,
)

/**
 * The row to show for a parked job. Speed and ETA are reported as unknown rather than as the
 * values the job happened to have when it stopped, since nothing is transferring behind it.
 */
fun PersistedJob.toProgress(): DownloadProgress = DownloadProgress(
    jobId = jobId,
    title = title,
    percent = percent,
    speedBytesPerSec = -1f,
    etaSeconds = -1L,
    status = status,
    error = null,
    url = url,
)

/**
 * Persistent record of recoverable downloads. Same shape as [QueueStore] — SharedPreferences plus
 * `org.json`, no new dependencies.
 *
 * [encode] and [decode] are deliberately free of any Android dependency so the serialization can be
 * unit-tested in plain JUnit; the SharedPreferences read/write is a thin wrapper over them.
 */
object ActiveJobStore {

    fun encode(jobs: List<PersistedJob>): String {
        val arr = JSONArray()
        jobs.forEach { job ->
            arr.put(
                JSONObject().apply {
                    put("jobId", job.jobId)
                    put("url", job.url)
                    put("quality", job.quality.id)
                    put("title", job.title)
                    put("percent", job.percent.toDouble())
                    put("status", job.status.name)
                    put("attemptCount", job.attemptCount)
                },
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<PersistedJob> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    // Skip a malformed record rather than losing every other job to one bad line.
                    val o = arr.optJSONObject(i) ?: continue
                    val jobId = o.optString("jobId").takeIf { it.isNotEmpty() } ?: continue
                    val url = o.optString("url").takeIf { it.isNotEmpty() } ?: continue
                    add(
                        PersistedJob(
                            jobId = jobId,
                            url = url,
                            quality = Quality.fromId(o.optString("quality")),
                            title = o.optString("title").ifEmpty { url },
                            percent = o.optDouble("percent", 0.0).toFloat(),
                            status = runCatching { JobStatus.valueOf(o.optString("status")) }
                                .getOrDefault(JobStatus.PAUSED),
                            attemptCount = o.optInt("attemptCount", 0),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun load(context: Context): List<PersistedJob> = decode(prefs(context).getString(KEY_JOBS, null))

    fun save(context: Context, jobs: List<PersistedJob>) {
        prefs(context).edit { putString(KEY_JOBS, encode(jobs)) }
    }

    /** Insert or replace one job's record, leaving the rest of the list alone. */
    fun upsert(context: Context, job: PersistedJob) {
        save(context, load(context).filterNot { it.jobId == job.jobId } + job)
    }

    /** Drop a job's record. Called on every terminal outcome (completed / failed / cancelled). */
    fun remove(context: Context, jobId: String) {
        val current = load(context)
        if (current.none { it.jobId == jobId }) return
        save(context, current.filterNot { it.jobId == jobId })
    }

    /** Every job that is still recoverable: paused, or parked waiting for the network. */
    fun recoverable(context: Context): List<PersistedJob> =
        load(context).filter { it.status.isRecoverable }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private const val PREFS_NAME = "active_downloads"
    private const val KEY_JOBS = "jobs"
}
