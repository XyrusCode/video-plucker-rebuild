package code.xyrus.ytpluckerrebuild.core.data.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import code.xyrus.ytpluckerrebuild.core.data.R
import code.xyrus.ytpluckerrebuild.core.data.cookies.CookieResolver
import code.xyrus.ytpluckerrebuild.core.data.download.ActiveJobStore
import code.xyrus.ytpluckerrebuild.core.data.download.DownloadLedger
import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateGuard
import code.xyrus.ytpluckerrebuild.core.data.download.LedgerEntry
import code.xyrus.ytpluckerrebuild.core.data.download.MediaExporter
import code.xyrus.ytpluckerrebuild.core.data.download.PersistedJob
import code.xyrus.ytpluckerrebuild.core.data.download.QueueStore
import code.xyrus.ytpluckerrebuild.core.data.download.toProgress
import code.xyrus.ytpluckerrebuild.core.data.history.DownloadHistory
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryEntry
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryUrlStore
import code.xyrus.ytpluckerrebuild.core.data.network.NetworkMonitor
import code.xyrus.ytpluckerrebuild.core.data.network.NetworkStatus
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.DownloadRepository
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import code.xyrus.ytpluckerrebuild.core.domain.model.TIKTOK_PHOTO_MSG
import code.xyrus.ytpluckerrebuild.core.domain.model.UnsupportedContentException
import code.xyrus.ytpluckerrebuild.core.domain.model.exportSubDir
import code.xyrus.ytpluckerrebuild.core.domain.model.isRecoverable
import code.xyrus.ytpluckerrebuild.core.domain.model.normalizeForEngine
import code.xyrus.ytpluckerrebuild.core.domain.model.platformForVideoUrl
import code.xyrus.ytpluckerrebuild.core.domain.model.unsupportedContentReason
import code.xyrus.ytpluckerrebuild.core.engine.EngineManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground service that owns the lifecycle of active downloads. Declared with the
 * `dataSync` foreground-service type (see AndroidManifest) so the OS grants it sustained
 * network + CPU while the app is minimized or the screen is off. A ref-counted partial
 * WakeLock is held while at least one download is actively running, and released when the
 * last one ends or pauses.
 *
 * Downloads run concurrently by default, exactly like the pre-4.9.0 behavior. The user may cap
 * how many run at once (Settings → Max concurrent downloads, 0 = unlimited); jobs beyond the cap
 * wait as QUEUED rows and start when a slot frees up. Stream downloads never wait.
 *
 * Resilience (6.8.0). A dropped Wi-Fi link used to kill every active download outright: yt-dlp's
 * socket failed instantly, the error was misread as a stale engine, and the job reported FAILED
 * with its partial deleted. Now the runner supervises each attempt through [nextAction]. A
 * transport failure parks the job as [JobStatus.WAITING_FOR_NETWORK] with its partial intact and
 * picks back up on its own once a validated network returns, up to [MAX_AUTO_ATTEMPTS]
 * consecutive no-progress failures, after which it settles as PAUSED for a manual resume.
 *
 * Pause is durable. The partial and its job parameters are persisted through [ActiveJobStore] and
 * the work directory lives under `noBackupFilesDir`, so a paused download survives process death
 * and reboot instead of living only in this service's maps. Downloads are NOT restarted from
 * `BOOT_COMPLETED`: Android 15 forbids a `dataSync` foreground service from being launched by a
 * boot receiver, and auto-resuming someone else's bandwidth without being asked is not the
 * behaviour we want anyway. Restored jobs reappear as paused rows in the Downloads tab.
 *
 * The actual byte transfer is done by yt-dlp (via [EngineManager]) writing straight to
 * disk — nothing is buffered in the heap here.
 */
class DownloadService : Service(), KoinComponent {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val repo: DownloadRepository by inject()
    private val engine: EngineManager by inject()
    private val prefs: AppPreferences by inject()

    /**
     * Lazy on purpose: a field initializer runs during construction, which for a Service is before
     * `attach()`, so the base context is not available yet and getSystemService would fail. First
     * access is in onCreate.
     */
    private val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }

    /**
     * Params for a job that is running or parked (kept so resume can relaunch it). The retry
     * budget and last-seen progress live here because they are per-run state, while the durable
     * copy of the same fields is in [ActiveJobStore].
     */
    private class PendingJob(
        val jobId: String,
        val url: String,
        val quality: Quality,
        val destDir: String,
        val isStream: Boolean = false,
        val referer: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val outName: String? = null,
    ) {
        @Volatile
        var attemptCount: Int = 0

        @Volatile
        var lastPercent: Float = 0f
    }

    private val jobParams = ConcurrentHashMap<String, PendingJob>()
    /** Stream jobs retain their identity after finishing so a failure cannot offer a dead
     * HLS URL as a Queue item — the stream must be re-resolved in the Anime tab. */
    private val streamJobs = ConcurrentHashMap.newKeySet<String>()
    private val pausedJobs = ConcurrentHashMap.newKeySet<String>()
    private val cancelledJobs = ConcurrentHashMap.newKeySet<String>()

    /**
     * Jobs the runner parked because they ran out of network retries, as opposed to a pause the
     * user asked for. Only used to word the status line: both look like "Paused" from the outside.
     */
    private val retryLimitPaused = ConcurrentHashMap.newKeySet<String>()

    /** Jobs holding a wake-lock reference. See [acquireWakeLock]. */
    private val wakeLockHolders = ConcurrentHashMap.newKeySet<String>()

    /**
     * Regular downloads waiting for a free slot, in arrival order. Only used when the user capped
     * concurrency (Settings → Max concurrent downloads); 0 means no cap and everything starts
     * immediately, which is the behaviour before the setting existed. Stream (anime) jobs are
     * never queued: they are already one episode per manual gesture.
     */
    private val queuedJobs = java.util.concurrent.ConcurrentLinkedQueue<PendingJob>()

    /**
     * Whether this service currently holds a foreground state. A caller that used
     * `startForegroundService` must be given one within ~5s even when the action turns out to be a
     * no-op, or Android kills the process.
     */
    private var foregroundAsserted = false

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        networkMonitor.start()
        // A job that was mid-transfer when the process died leaves its work directory behind.
        // Anything with no persisted record is unreachable, so reclaim the disk.
        sweepOrphanWorkDirs()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val jobId = intent?.getStringExtra(EXTRA_JOB_ID)
        when (intent?.action) {
            ACTION_STOP -> if (jobId != null) cancelJob(jobId)
            ACTION_PAUSE -> if (jobId != null) pauseJob(jobId)
            ACTION_RESUME -> if (jobId != null) resumeJob(jobId)
            ACTION_QUEUE -> if (jobId != null) queueFailedJob(jobId)
            ACTION_STREAM_START -> {
                val id = jobId ?: return dropIfIdle(startId)
                val url = intent.getStringExtra(EXTRA_URL) ?: return dropIfIdle(startId)
                val quality = Quality.fromId(intent.getStringExtra(EXTRA_QUALITY) ?: Quality.DEFAULT.id)
                val destDir = intent.getStringExtra(EXTRA_DEST) ?: defaultDestDir()
                val referer = intent.getStringExtra(EXTRA_REFERER)
                val outName = intent.getStringExtra(EXTRA_OUTNAME)
                val headersJson = intent.getStringExtra(EXTRA_HEADERS)
                val headers = try {
                    if (headersJson != null) {
                        val obj = org.json.JSONObject(headersJson)
                        obj.keys().asSequence().associateWith { obj.getString(it) }
                    } else {
                        emptyMap()
                    }
                } catch (_: Exception) {
                    emptyMap()
                }
                schedule(
                    PendingJob(
                        jobId = id,
                        url = url,
                        quality = quality,
                        destDir = destDir,
                        isStream = true,
                        referer = referer,
                        headers = headers,
                        outName = outName,
                    ),
                )
            }
            else -> {
                val id = jobId ?: return dropIfIdle(startId)
                val url = intent.getStringExtra(EXTRA_URL) ?: return dropIfIdle(startId)
                val quality = Quality.fromId(intent.getStringExtra(EXTRA_QUALITY) ?: Quality.DEFAULT.id)
                val destDir = intent.getStringExtra(EXTRA_DEST) ?: defaultDestDir()
                startJob(id, url, quality, destDir)
            }
        }
        // A caller that used startForegroundService() is owed a foreground state within ~5s, even
        // when the action turned out to be a no-op (a resume for a job that no longer exists, say).
        // Returning without one gets the process killed by Android, which is a far worse outcome
        // than a placeholder notification that disappears a moment later.
        if (!foregroundAsserted) {
            assertPlaceholderForeground()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        // START_NOT_STICKY, deliberately. START_REDELIVER_INTENT re-delivered the original START
        // intent after process death, which resurrected downloads the user had paused and clobbered
        // their persisted state. Recovery is ActiveJobStore's job now: a restored job comes back as
        // a paused row the user resumes by hand.
        return START_NOT_STICKY
    }

    /** Minimal foreground notification, used only to satisfy the 5-second rule. */
    private fun assertPlaceholderForeground() {
        // Android requires startForeground() within ~5s of startForegroundService() even
        // when POST_NOTIFICATIONS was denied — in that case the notification is simply not
        // shown. Returning without calling it is what produces
        // ForegroundServiceDidNotStartInTimeException and kills the process.
        val notification = NotificationCompat.Builder(this, DownloadNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(applicationInfo.loadLabel(packageManager).toString())
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(false)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                PLACEHOLDER_NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(PLACEHOLDER_NOTIF_ID, notification)
        }
        foregroundAsserted = true
    }

    /** The user's cap on concurrent regular downloads; 0 means no cap. */
    private fun maxConcurrentDownloads(): Int = prefs.maxConcurrentDownloads.value

    /** Queue or start [params], whichever the cap allows. Stream jobs never wait. */
    private fun schedule(params: PendingJob, resumePercent: Float? = null) {
        // Anime streams are one manual gesture per episode and their URLs expire, so they
        // are never parked in the concurrency queue. This also lets pause/resume keep the
        // referer and headers that a generic retry would lose.
        if (params.isStream) {
            jobParams[params.jobId] = params
            streamJobs += params.jobId
            streamJob(params, resumePercent)
            return
        }
        val max = maxConcurrentDownloads()
        if (max > 0 && jobs.size >= max) {
            queuedJobs += params
            repo.publish(
                DownloadProgress(
                    jobId = params.jobId,
                    title = shortTitleFrom(params.url),
                    percent = resumePercent ?: 0f,
                    speedBytesPerSec = -1f,
                    etaSeconds = -1L,
                    status = JobStatus.QUEUED,
                    url = params.url,
                ),
            )
            return
        }
        jobParams[params.jobId] = params
        launchJob(params, resumePercent)
    }

    /** Start as many queued jobs as the cap allows, oldest first. Called whenever one ends. */
    private fun promoteQueued() {
        val max = maxConcurrentDownloads()
        while (true) {
            val running = jobs.size
            if (max > 0 && running >= max) return
            val next = queuedJobs.poll() ?: return
            if (jobs.containsKey(next.jobId)) continue
            jobParams[next.jobId] = next
            launchJob(next)
        }
    }

    /** Start a download immediately, or park it as QUEUED when the user's cap is full. */
    private fun startJob(jobId: String, url: String, quality: Quality, destDir: String) {
        schedule(PendingJob(jobId, url, quality, destDir))
    }

    /**
     * Start a pre-resolved stream download (anime tab). The stream URL is resolved fresh
     * before each download by the caller; we just pass referer + headers through.
     */
    private fun streamJob(params: PendingJob, resumePercent: Float? = null) {
        val jobId = params.jobId
        val url = params.url
        val title = params.outName?.takeIf { it.isNotBlank() } ?: shortTitleFrom(url)
        val initial = DownloadProgress(
            jobId = jobId,
            title = title,
            percent = resumePercent ?: 0f,
            speedBytesPerSec = -1f,
            etaSeconds = -1L,
            status = JobStatus.RUNNING,
            url = url,
        )
        repo.publish(initial)
        startForegroundWithNotification(jobId, initial)
        acquireWakeLock(jobId)

        val job = serviceScope.launch {
            var last = initial
            // All in-flight files land in ONE flat staging directory; each job names its files
            // "__job-<jobId>--…" so export picks out exactly its own. A pause keeps them for
            // --continue to resume.
            val namePrefix = "__job-$jobId--"
            var keepWorkDir = false
            try {
                val onProgress: (Float, Long, String) -> Unit = { percent, etaSeconds, line ->
                    val speed = parseSpeedBytesPerSec(line)
                    last = last.copy(
                        title = parseTitle(line) ?: last.title,
                        percent = percent.coerceIn(0f, 100f),
                        speedBytesPerSec = speed ?: last.speedBytesPerSec,
                        etaSeconds = etaSeconds,
                        status = JobStatus.RUNNING,
                    )
                    repo.publish(last)
                    updateNotification(jobId, last)
                }
                engine.downloadStream(
                    url = url,
                    referer = params.referer,
                    headers = params.headers,
                    quality = params.quality,
                    outName = title,
                    destDir = workRoot().absolutePath,
                    jobId = jobId,
                    namePrefix = namePrefix,
                    onProgress = onProgress,
                )
                exportProduced(workRoot(), null, params.quality, namePrefix)
                last = last.copy(percent = 100f, status = JobStatus.COMPLETED)
                repo.publish(last)
            } catch (e: Exception) {
                val paused = pausedJobs.remove(jobId)
                val cancelled = cancelledJobs.remove(jobId) || isCancellation(e)
                last = last.copy(
                    status = when {
                        paused -> JobStatus.PAUSED
                        cancelled -> JobStatus.CANCELLED
                        else -> JobStatus.FAILED
                    },
                    error = if (paused || cancelled) null else failureMessage(url, e),
                )
                repo.publish(last)
                keepWorkDir = paused
                if (last.status == JobStatus.FAILED) {
                    // Log failed attempts for the History tab. The URL is a pre-resolved
                    // fragment, so it is not replayable: the row carries no link.
                    DownloadHistory.record(
                        this@DownloadService,
                        failedHistoryEntry(
                            url = null,
                            title = last.title,
                            platform = "Other",
                            quality = params.quality.id,
                            e = e,
                        ),
                    )
                }
            } finally {
                if (!keepWorkDir) cleanupStaging(jobId, namePrefix)
                onJobFinished(jobId, last, keepWorkDir)
            }
        }
        jobs[jobId] = job
    }

    private fun launchJob(p: PendingJob, resumePercent: Float? = null) {
        // Promote to foreground immediately (Android requires startForeground within ~5s).
        val initial = DownloadProgress(
            jobId = p.jobId,
            title = shortTitleFrom(p.url),
            percent = resumePercent ?: 0f,
            speedBytesPerSec = -1f,
            etaSeconds = -1L,
            status = JobStatus.RUNNING,
            url = p.url,
        )
        repo.publish(initial)
        startForegroundWithNotification(p.jobId, initial)
        acquireWakeLock(p.jobId)

        val job = serviceScope.launch {
            var last = initial
            // Everything in flight lands in ONE flat staging directory; the job's files are
            // named "__job-<jobId>--…" so export picks out exactly its own. A pause keeps them
            // for --continue to resume.
            val namePrefix = "__job-${p.jobId}--"
            val archivePath = File(workRoot(), "archive-${p.jobId}.txt").absolutePath
            val cookiesResult = resolveCookies(p.url, p.jobId)
            val cookiesPath = cookiesResult?.first
            val cookiesIsTemp = cookiesResult?.second == true
            var keepWorkDir = false
            try {
                // Reject content the engine provably can't handle before spending a run on it.
                // Must be inside the coroutine: an early return from onStartCommand would skip
                // the mandatory startForeground() and crash the service.
                unsupportedContentReason(p.url)?.let { throw UnsupportedContentException(it) }
                val engineUrl = normalizeForEngine(p.url)
                val onProgress: (Float, Long, String) -> Unit = { percent, etaSeconds, line ->
                    val clamped = percent.coerceIn(0f, 100f)
                    // Forward progress means the transfer is genuinely working, so whatever
                    // failures came before it no longer describe the job: hand back the full
                    // retry budget. This is what stops a long download across a flapping network
                    // from ever settling as paused.
                    p.attemptCount = nextAttemptCount(p.attemptCount, p.lastPercent, clamped)
                    p.lastPercent = clamped
                    val speed = parseSpeedBytesPerSec(line)
                    last = last.copy(
                        title = parseTitle(line) ?: last.title,
                        percent = clamped,
                        speedBytesPerSec = speed ?: last.speedBytesPerSec,
                        etaSeconds = etaSeconds,
                        status = JobStatus.RUNNING,
                    )
                    repo.publish(last)
                    updateNotification(p.jobId, last)
                }
                suspend fun runOnce() = engine.download(
                    url = engineUrl,
                    quality = p.quality,
                    destDir = workRoot().absolutePath,
                    jobId = p.jobId,
                    cookiesPath = cookiesPath,
                    archivePath = archivePath,
                    namePrefix = namePrefix,
                    onProgress = onProgress,
                )
                persist(p, JobStatus.RUNNING, last.percent)
                while (true) {
                    try {
                        runOnce()
                        break
                    } catch (e: Exception) {
                        // Pause and cancel are intentional kills, never retried.
                        if (pausedJobs.contains(p.jobId) || cancelledJobs.contains(p.jobId) ||
                            isCancellation(e)
                        ) {
                            throw e
                        }
                        val message = e.message
                        when (
                            nextAction(
                                isOnline = networkMonitor.isOnline,
                                isStaleEngine = isStaleEngineError(message),
                                isNetworkError = isNetworkError(message),
                                attemptCount = p.attemptCount,
                                autoResumeEnabled = autoResumeDownloadsEnabled(),
                            )
                        ) {
                            // Self-heal a stale binary: pull the latest yt-dlp and try again. Costs
                            // no network retry budget because it is a fix, not a re-attempt.
                            JobAction.UPDATE_ENGINE_AND_RETRY -> {
                                notifyUpdating(p.jobId, last)
                                engine.updateEngine(applicationContext)
                            }

                            JobAction.RETRY -> {
                                p.attemptCount++
                                // Stay RUNNING: the next attempt starts immediately, so recording
                                // "waiting" here would misreport the job if we died first.
                                persist(p, JobStatus.RUNNING, last.percent)
                            }

                            JobAction.WAIT_FOR_NETWORK -> {
                                p.attemptCount++
                                persist(p, JobStatus.WAITING_FOR_NETWORK, last.percent)
                                // Nothing is transferring, so stop holding a wake lock for it.
                                // The service stays in the foreground, which is what keeps the
                                // connectivity callback reaching us.
                                releaseWakeLock(p.jobId)
                                if (!awaitNetwork(p, last)) {
                                    // Waited long enough with nothing to show for it. Settle as
                                    // paused rather than leaving the job in limbo.
                                    retryLimitPaused.add(p.jobId)
                                    pausedJobs.add(p.jobId)
                                    throw e
                                }
                                acquireWakeLock(p.jobId)
                            }

                            JobAction.PAUSE -> {
                                retryLimitPaused.add(p.jobId)
                                pausedJobs.add(p.jobId)
                                throw e
                            }

                            JobAction.FAIL -> throw e
                        }
                    }
                }
                // Publish finished media into the public gallery (Movies/Pictures/Music by type),
                // sorted into the per-source sub-folder when the source is known.
                exportProduced(workRoot(), p.url, p.quality, namePrefix)
                last = last.copy(percent = 100f, status = JobStatus.COMPLETED)
                repo.publish(last)
                ActiveJobStore.remove(this@DownloadService, p.jobId)
            } catch (e: Exception) {
                val paused = pausedJobs.remove(p.jobId)
                val cancelled = cancelledJobs.remove(p.jobId) || isCancellation(e)
                val gaveUpRetrying = retryLimitPaused.remove(p.jobId)
                last = last.copy(
                    status = when {
                        paused -> JobStatus.PAUSED
                        cancelled -> JobStatus.CANCELLED
                        else -> JobStatus.FAILED
                    },
                    error = when {
                        // Distinguish "the network never came back" from "you paused this".
                        paused && gaveUpRetrying ->
                            getString(R.string.status_paused_retries, MAX_AUTO_ATTEMPTS)
                        paused || cancelled -> null
                        else -> failureMessage(p.url, e)
                    },
                )
                repo.publish(last)
                keepWorkDir = paused
                // A terminal failure is the one download outcome nothing else observes. The row
                // shows the message, but before this nothing recorded why the engine gave up, so
                // extractor regressions and broken URLs were invisible outside the one device.
                if (last.status == JobStatus.FAILED) {
                    Log.w(TAG, "Download failed for ${p.url}", e)
                    // Log failed attempts for the History tab: the log is what lets a lost
                    // link be fetched again later.
                    DownloadHistory.record(
                        this@DownloadService,
                        failedHistoryEntry(
                            url = p.url,
                            title = last.title,
                            platform = platformForVideoUrl(p.url)?.name ?: "Other",
                            quality = p.quality.id,
                            e = e,
                        ),
                    )
                }
                if (paused) {
                    // Keep the partial plus the record so resume works even after a reboot.
                    persist(p, JobStatus.PAUSED, last.percent)
                } else {
                    ActiveJobStore.remove(this@DownloadService, p.jobId)
                }
            } finally {
                if (cookiesIsTemp) cookiesPath?.let { File(it).delete() }
                if (!keepWorkDir) cleanupStaging(p.jobId, namePrefix)
                onJobFinished(p.jobId, last, keepWorkDir)
            }
        }
        jobs[p.jobId] = job
    }

    /**
     * Park [p] as waiting-for-network and suspend until a validated network is back, or until
     * [NETWORK_WAIT_TIMEOUT_MS] elapses. Returns false when the wait timed out.
     */
    private suspend fun awaitNetwork(p: PendingJob, last: DownloadProgress): Boolean {
        val waiting = last.copy(
            status = JobStatus.WAITING_FOR_NETWORK,
            // Speed and ETA are meaningless (and misleading) with no transfer running.
            speedBytesPerSec = -1f,
            etaSeconds = -1L,
        )
        repo.publish(waiting)
        updateNotification(p.jobId, waiting)
        val back = withTimeoutOrNull(NETWORK_WAIT_TIMEOUT_MS) {
            networkMonitor.status.first { it == NetworkStatus.ONLINE }
        }
        // Timed out with the network still down.
        if (back == null) return false
        // A link that has just been validated can still be settling (a captive portal takes a
        // moment to hand out a real route). Re-running into it immediately would burn an attempt
        // on a failure the settle delay would have prevented.
        delay(NETWORK_SETTLE_DELAY_MS)
        return true
    }

    /** Root for the ONE flat directory every in-flight file lives in. */
    private fun workRoot(): File = File(noBackupFilesDir, "ytwork").apply { mkdirs() }

    /**
     * Drop staging files no persisted job claims. These are leftovers from a crash or a force-stop,
     * are unreachable by any resume, and can be hundreds of megabytes each. Jobs are known by
     * [ActiveJobStore]; staging names are `__job-<jobId>--<clean name>`, so the id is the middle.
     */
    private fun sweepOrphanWorkDirs() {
        val known = ActiveJobStore.load(this).map { it.jobId }.toSet()
        workRoot().listFiles()?.forEach { f ->
            val id = when {
                f.isDirectory && f.name !in known -> f.name // legacy per-job dirs
                f.name.startsWith("__job-") -> f.name.removePrefix("__job-").substringBefore("--")
                f.name.startsWith("archive-") && f.name.endsWith(".txt") ->
                    f.name.removePrefix("archive-").removeSuffix(".txt")
                else -> return@forEach
            }
            if (id !in known) runCatching { f.deleteRecursively() }
        }
    }

    /** Delete one job's staging files (and its archive). Safe in the shared flat directory. */
    private fun cleanupStaging(jobId: String, namePrefix: String) {
        workRoot().listFiles()?.forEach { f ->
            if (f.isFile && (f.name.startsWith(namePrefix) || f.name == "archive-$jobId.txt")) {
                runCatching { f.delete() }
            }
        }
    }

    /** Coarse failure kind recorded in the History tab. */
    private fun classifyFailure(message: String?): String = when {
        isNetworkError(message) -> "network"
        isStaleEngineError(message) -> "stale_engine"
        isLoginRequiredError(message ?: "") -> "login_required"
        else -> "other"
    }

    private fun failedHistoryEntry(
        url: String?,
        title: String,
        platform: String,
        quality: String,
        e: Exception,
    ): HistoryEntry = HistoryEntry(
        id = DownloadHistory.newId(),
        url = url,
        videoId = null,
        title = title,
        platform = platform,
        quality = quality,
        playlistMode = false,
        status = HistoryEntry.STATUS_FAILED,
        failureKind = classifyFailure(e.message),
        fileName = null,
        sizeBytes = null,
        downloadedAt = System.currentTimeMillis(),
    )

    private fun persist(p: PendingJob, status: JobStatus, percent: Float) {
        ActiveJobStore.upsert(
            this,
            PersistedJob(
                jobId = p.jobId,
                url = p.url,
                quality = p.quality,
                title = repo.progress.value[p.jobId]?.title ?: shortTitleFrom(p.url),
                percent = percent,
                status = status,
                attemptCount = p.attemptCount,
            ),
        )
    }

    /** Read through the service so a job can be relaunched after process death. */
    private fun persistedParams(jobId: String): PendingJob? =
        ActiveJobStore.load(this).firstOrNull { it.jobId == jobId }?.let { record ->
            PendingJob(record.jobId, record.url, record.quality, defaultDestDir()).apply {
                attemptCount = record.attemptCount
                lastPercent = record.percent
            }
        }

    private fun autoResumeDownloadsEnabled(): Boolean = prefs.autoResumeDownloads.value

    /** Copy the finished media file(s) from the staging dir into the public gallery by type. */
    /**
     * Publishes each finished file, and records it in the ledger and the History log when it
     * carries a video id / a url is known. The stream path passes no url, so anime episodes
     * appear in the log without a replayable link. Files carrying [namePrefix] (staging
     * prefix of the owning job) are exported under their clean name into the per-source
     * sub-folder, then deleted from staging.
     */
    private fun exportProduced(
        workDir: File,
        url: String? = null,
        quality: Quality? = null,
        namePrefix: String? = null,
    ) {
        val media = workDir.listFiles()?.filter {
            it.isFile && it.length() > 0 &&
                !it.name.endsWith(".part", true) &&
                !it.name.endsWith(".ytdl", true) &&
                !it.name.endsWith(".tmp", true) &&
                // yt-dlp's per-format merge intermediates, if one ever survives
                !Regex("""\.f\d+\.""").containsMatchIn(it.name) &&
                (namePrefix == null || it.name.startsWith(namePrefix))
        }.orEmpty()
        media.forEach { f ->
            val cleanName = namePrefix?.let { f.name.removePrefix(it) } ?: f.name
            val platform = url?.let { platformForVideoUrl(it) }
            val platformName = platform?.name ?: "Other"
            val exported = runCatching {
                MediaExporter.export(
                    this,
                    f,
                    displayName = cleanName,
                    subDir = platform?.exportSubDir() ?: "Other",
                )
            }.getOrNull()
            if (exported == null) return@forEach
            f.delete() // the staging copy is consumed; the gallery owns it now
            // Keep the file's original link for the History row's Copy-link action.
            // The stream path passes no url, so episodes have nothing to copy.
            if (url != null) HistoryUrlStore.record(this, cleanName, url)
            val downloadedAt = System.currentTimeMillis()
            DownloadHistory.record(
                this,
                HistoryEntry(
                    id = DownloadHistory.newId(),
                    url = url,
                    videoId = DuplicateGuard.idFromFileName(cleanName),
                    title = DuplicateGuard.titleFromFileName(cleanName),
                    platform = platformName,
                    quality = quality?.id ?: "",
                    playlistMode = false,
                    status = HistoryEntry.STATUS_COMPLETED,
                    failureKind = null,
                    fileName = cleanName,
                    sizeBytes = f.length(),
                    downloadedAt = downloadedAt,
                ),
            )
            val id = DuplicateGuard.idFromFileName(cleanName) ?: return@forEach
            if (url == null) return@forEach
            DownloadLedger.record(
                this,
                LedgerEntry(
                    id = id,
                    title = DuplicateGuard.titleFromFileName(cleanName),
                    fileName = cleanName,
                    sizeBytes = f.length(),
                    platform = platformName,
                    downloadedAt = downloadedAt,
                ),
            )
        }
    }

    /**
     * If the URL matches a known platform and saved cookies exist, return a path to a
     * Netscape-format cookie file that yt-dlp can read. Returns null when no cookies are
     * available, in which case yt-dlp runs unauthenticated. Delegates to [CookieResolver]
     * so the analyze path resolves the exact same cookies as the download path.
     */
    private fun resolveCookies(url: String, jobId: String): Pair<String, Boolean>? {
        return CookieResolver.resolveCookies(applicationContext, prefs, url, jobId)
    }

    private fun cancelJob(jobId: String) {
        // Signal intent, kill the process tree, and cancel the coroutine.
        queuedJobs.removeIf { it.jobId == jobId }
        cancelledJobs.add(jobId)
        engine.cancel(jobId)
        val running = jobs[jobId]
        if (running != null) {
            running.cancel()
            return
        }
        // Nothing is running — the job was already parked. Drop it here, because the coroutine
        // that would normally publish CANCELLED has long since finished.
        repo.clear(jobId)
        ActiveJobStore.remove(this, jobId)
        jobParams.remove(jobId)
        pausedJobs.remove(jobId)
        cancelledJobs.remove(jobId)
        retryLimitPaused.remove(jobId)
        NotificationManagerCompat.from(this).cancel(jobId.hashCode())
        ensureForegroundNotification()
        stopWhenIdle()
    }

    private fun pauseJob(jobId: String) {
        val params = jobParams[jobId] ?: persistedParams(jobId)
        if (params == null) {
            // Nothing running and nothing on disk to park — drop the stale row rather than leaving
            // a pause flag set for a job that does not exist.
            repo.clear(jobId)
            stopWhenIdle()
            return
        }
        // Graceful pause: kill yt-dlp but keep the partial file + archive. The running
        // coroutine catches the destroyed process and marks the job PAUSED.
        pausedJobs.add(jobId)
        jobParams[jobId] = params
        serviceScope.launch {
            engine.cancel(jobId)
            // Also cancel the coroutine. Killing the process is enough for a job that is actively
            // transferring, but a job parked in awaitNetwork() has no live process to kill — it is
            // simply suspended, so joining it could wait for the whole network-wait window.
            jobs[jobId]?.cancel()
            withTimeoutOrNull(2_000) { jobs[jobId]?.join() }
            // A pause delivered to an idle service (nothing running) would otherwise leave a
            // started, non-foreground service hanging around.
            stopWhenIdle()
        }
    }

    private fun resumeJob(jobId: String) {
        val params = jobParams[jobId] ?: persistedParams(jobId)
        if (params == null) {
            // Nothing to resume and nothing on disk to resume from. The record is already gone;
            // onStartCommand's guard below still owes this service a foreground state, because
            // the caller used startForegroundService.
            repo.clear(jobId)
            return
        }
        // Prefer the live row; fall back to the persisted record so a job restored after process
        // death still has something to show while it relaunches.
        val seed = repo.progress.value[jobId]
            ?: ActiveJobStore.load(this).firstOrNull { it.jobId == jobId }?.toProgress()
        // A resume may have been delivered to a cold service via startForegroundService, and
        // Android requires startForeground within ~5s. Assert it here, synchronously, rather than
        // from inside the coroutine below.
        if (seed != null) startForegroundWithNotification(jobId, seed)
        jobParams[jobId] = params
        serviceScope.launch {
            // Let any still-unwinding attempt finish first; relaunching into the same job id
            // while the old run holds the engine's process registry is what produced the
            // "Process ID already exists" failure.
            jobs[jobId]?.join()
            pausedJobs.remove(jobId)
            // Purge any lingering engine process-registry entry so the relaunch can't trip the
            // library's "Process ID already exists" guard.
            engine.cancel(jobId)
            schedule(params, seed?.percent?.takeIf { it > 0f })
        }
    }

    private fun stopWhenIdle() {
        // Nothing running and nothing paused (jobParams keeps paused entries alive).
        if (jobs.isEmpty() && jobParams.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    /**
     * A short-link (vm./vt./t/) can hide a photo post, which only reveals itself once yt-dlp
     * has resolved the redirect and rejected the URL. Translate that into the same plain-English
     * reason the up-front guard gives, rather than leaking "Unsupported URL" at the user.
     *
     * Login-required errors (VK videos for registered users, YouTube/TikTok bot checks) get a
     * plain-English hint pointing at Settings → Cookies instead of a raw yt-dlp dump.
     */
    private fun failureMessage(url: String, e: Exception): String? {
        val msg = e.message ?: return null
        if (url.contains("tiktok.com", ignoreCase = true) &&
            msg.contains("Unsupported URL", ignoreCase = true)
        ) {
            return TIKTOK_PHOTO_MSG
        }
        val platform = platformForVideoUrl(url)?.name ?: return msg
        return if (isLoginRequiredError(msg)) {
            loginRequiredMessage(platform)
        } else {
            msg
        }
    }

    private fun onJobFinished(jobId: String, last: DownloadProgress, paused: Boolean) {
        jobs.remove(jobId)
        // Clear both flags unconditionally. A pause that landed just after the transfer completed
        // used to leave the id in pausedJobs forever, which then backed a bogus "Paused" card and
        // notification for a job that had actually finished.
        pausedJobs.remove(jobId)
        cancelledJobs.remove(jobId)
        retryLimitPaused.remove(jobId)
        if (paused) {
            // Stop draining power: nothing is downloading. The partial file + record stay on disk
            // for resume; jobParams keeps the params so the service won't die underneath the
            // paused job's Resume action.
            releaseWakeLock(jobId)
            if (hasNotifPermission()) {
                NotificationManagerCompat.from(this).notify(jobId.hashCode(), buildParkedNotification(last))
            }
            ensureForegroundNotification()
            // A slot came free: start the next queued job, if any.
            promoteQueued()
            return
        }
        jobParams.remove(jobId)
        releaseWakeLock(jobId)
        NotificationManagerCompat.from(this).cancel(jobId.hashCode())
        // Posted last, and under its own id: this job's progress notification may be the one
        // backing the foreground state, and STOP_FOREGROUND_REMOVE above would take a
        // same-id notification down with it.
        if (last.status == JobStatus.FAILED) notifyFailed(jobId, last)
        streamJobs -= jobId
        ensureForegroundNotification()
        // A slot came free: start the next queued job, if any.
        promoteQueued()
        stopWhenIdle()
    }

    /**
     * Re-assert a foreground notification when the finishing job's notification happened to
     * back the foreground state while other jobs (or parked jobs) keep the service alive.
     * Without this the service would sit in foreground with no notification on Android 12+.
     *
     * Reads the parked job out of published progress rather than the pause/cancel flag sets, which
     * are now cleared as soon as a job finishes.
     */
    private fun ensureForegroundNotification() {
        val running = jobs.keys.firstOrNull()
        if (running != null) {
            repo.progress.value[running]?.let { startForegroundWithNotification(running, it) }
            return
        }
        val parked = repo.progress.value.values
            .firstOrNull { it.status.isRecoverable }
            ?: return
        val notification = buildParkedNotification(parked)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                parked.jobId.hashCode(),
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(parked.jobId.hashCode(), notification)
        }
        foregroundAsserted = true
    }

    /**
     * A dismissible notification with a simple failure line and Queue / Report actions.
     * Queue parks the URL in the Queue tab (never auto-starts); Report opens a
     * pre-filled GitHub issue carrying the full technical error. Without this a job
     * started from the browser FAB fails silently — the user is on the browser screen
     * and never opens the Downloads list.
     */
    private fun notifyFailed(jobId: String, p: DownloadProgress) {
        if (!hasNotifPermission()) return

        // Queue action — park it in the persistent Queue tab for a manual start later.
        val queueIntent = Intent(this, DownloadService::class.java).apply {
            action = ACTION_QUEUE
            putExtra(EXTRA_JOB_ID, jobId)
        }
        val queuePi = PendingIntent.getForegroundService(
            this,
            retryNotifId(jobId),
            queueIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // Report action
        val reportIntent = Intent(Intent.ACTION_VIEW, Uri.parse(reportIssueUrlSync(p, appVersion())))
        val reportPi = PendingIntent.getActivity(
            this,
            reportNotifId(jobId),
            reportIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, DownloadNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(p.title)
            .setContentText(getString(R.string.download_failed))
            .setOngoing(false)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        // An anime stream URL expires within minutes; queuing it would park a link that is
        // already dead. The user re-resolves the episode from the Anime tab instead.
        if (jobId !in streamJobs) {
            builder.addAction(0, getString(R.string.action_queue), queuePi)
        }
        builder.addAction(0, getString(R.string.action_report), reportPi)
        val notif = builder.build()
        NotificationManagerCompat.from(this).notify(failureNotifId(jobId), notif)
    }

    /** Park a failed job's URL in the Queue tab (manual start only) and tidy up. */
    private fun queueFailedJob(jobId: String) {
        val p = repo.progress.value[jobId] ?: return
        val item = QueuedItem(
            itemId = "queue-${System.currentTimeMillis()}",
            url = p.url,
            quality = retryQuality(p),
            title = p.title,
            thumbnailUrl = null,
            addedAt = System.currentTimeMillis(),
        )
        QueueStore.add(this, item)
        repo.clear(jobId)
        NotificationManagerCompat.from(this).cancel(failureNotifId(jobId))
    }

    private fun failureNotifId(jobId: String): Int = jobId.hashCode() + 1

    private fun reportNotifId(jobId: String): Int = jobId.hashCode() + 2

    private fun retryNotifId(jobId: String): Int = jobId.hashCode() + 3

    private fun dropIfIdle(startId: Int): Int {
        // Early returns below still owe a foreground state to a startForegroundService
        // caller (a resume for a job that no longer exists, for instance).
        if (!foregroundAsserted) assertPlaceholderForeground()
        if (jobs.isEmpty()) stopSelf(startId)
        return START_NOT_STICKY
    }

    // --- Notifications --------------------------------------------------------------------

    private fun startForegroundWithNotification(jobId: String, p: DownloadProgress) {
        val notification = buildNotification(jobId, p)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                jobId.hashCode(),
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(jobId.hashCode(), notification)
        }
        foregroundAsserted = true
    }

    private fun updateNotification(jobId: String, p: DownloadProgress) {
        if (hasNotifPermission()) {
            NotificationManagerCompat.from(this).notify(jobId.hashCode(), buildNotification(jobId, p))
        }
    }

    /** Show an indeterminate "Updating downloader…" notification while yt-dlp self-updates. */
    private fun notifyUpdating(jobId: String, p: DownloadProgress) {
        repo.publish(p.copy(percent = 0f, speedBytesPerSec = -1f, etaSeconds = -1L, status = JobStatus.RUNNING))
        if (!hasNotifPermission()) return
        val notif = NotificationCompat.Builder(this, DownloadNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(p.title)
            .setContentText(getString(R.string.updating_engine))
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        NotificationManagerCompat.from(this).notify(jobId.hashCode(), notif)
    }

    private fun hasNotifPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            androidx.core.app.ActivityCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun isCancellation(e: Throwable): Boolean =
        e is kotlinx.coroutines.CancellationException ||
            e is InterruptedException ||
            e.message?.contains("cancel", ignoreCase = true) == true

    private fun servicePendingIntent(action: String, jobId: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, DownloadService::class.java).apply {
            this.action = action
            putExtra(EXTRA_JOB_ID, jobId)
        }
        return PendingIntent.getForegroundService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildNotification(jobId: String, p: DownloadProgress): Notification {
        val pct = p.percent.toInt()
        val speed = formatSpeed(p.speedBytesPerSec)
        return NotificationCompat.Builder(this, DownloadNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(p.title)
            .setContentText("Downloading: $pct% • $speed")
            .setProgress(100, pct, pct == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.action_pause), servicePendingIntent(ACTION_PAUSE, jobId, jobId.hashCode() + 3))
            .addAction(0, getString(R.string.action_cancel), servicePendingIntent(ACTION_STOP, jobId, jobId.hashCode()))
            .build()
    }

    /**
     * Ongoing notification for a job that is not transferring: either deliberately paused, or held
     * waiting for the network to come back. Replaces the progress notification so the foreground
     * state keeps a visible card either way.
     */
    private fun buildParkedNotification(p: DownloadProgress): Notification {
        val waiting = p.status == JobStatus.WAITING_FOR_NETWORK
        return NotificationCompat.Builder(this, DownloadNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(p.title)
            .setContentText(
                if (waiting) {
                    getString(R.string.status_waiting_network, p.percent.toInt())
                } else {
                    getString(R.string.status_paused_at, p.percent.toInt())
                },
            )
            .setProgress(100, p.percent.toInt(), p.percent <= 0f)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.action_resume), servicePendingIntent(ACTION_RESUME, p.jobId, p.jobId.hashCode() + 4))
            .addAction(0, getString(R.string.action_cancel), servicePendingIntent(ACTION_STOP, p.jobId, p.jobId.hashCode()))
            .build()
    }

    // --- Wake lock ------------------------------------------------------------------------

    /**
     * Ref-counted: one acquire per running job, released when that job ends or pauses, so the
     * lock stays held while ANY job is downloading and drops exactly when the last one stops.
     *
     * [jobId] makes the release per-job. Without it a job that parks itself to wait for the network
     * releases a reference it may not hold — and then releases a second time on the way out — which
     * quietly pulls the lock out from under a concurrent download.
     */
    private fun acquireWakeLock(jobId: String) {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
                setReferenceCounted(true)
            }
        }
        wakeLock?.acquire(WAKELOCK_TIMEOUT_MS)
        wakeLockHolders.add(jobId)
    }

    private fun releaseWakeLock(jobId: String) {
        if (!wakeLockHolders.remove(jobId)) return
        val lock = wakeLock ?: return
        if (lock.isHeld) lock.release()
    }

    override fun onDestroy() {
        networkMonitor.stop()
        foregroundAsserted = false
        wakeLockHolders.clear()
        wakeLock?.let { lock ->
            lock.setReferenceCounted(false)
            if (lock.isHeld) lock.release()
        }
        wakeLock = null
        serviceScope.cancel()
        super.onDestroy()
    }
    private fun defaultDestDir(): String =
        (getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES) ?: filesDir).absolutePath

    private fun appVersion(): String =
        runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        }.getOrDefault("?")

    companion object {
        private const val TAG = "DownloadService"
        const val ACTION_START = "code.xyrus.ytpluckerrebuild.action.START"
        const val ACTION_STOP = "code.xyrus.ytpluckerrebuild.action.STOP"
        const val ACTION_PAUSE = "code.xyrus.ytpluckerrebuild.action.PAUSE"
        const val ACTION_RESUME = "code.xyrus.ytpluckerrebuild.action.RESUME"
        const val ACTION_QUEUE = "code.xyrus.ytpluckerrebuild.action.QUEUE"
        const val ACTION_STREAM_START = "code.xyrus.ytpluckerrebuild.action.STREAM_START"
        const val EXTRA_JOB_ID = "jobId"
        const val EXTRA_URL = "url"
        const val EXTRA_QUALITY = "quality"
        const val EXTRA_DEST = "dest"
        const val EXTRA_REFERER = "referer"
        const val EXTRA_OUTNAME = "outName"
        const val EXTRA_HEADERS = "headers"

        private const val WAKELOCK_TAG = "ytplucker:download"
        private const val WAKELOCK_TIMEOUT_MS = 6L * 60 * 60 * 1000 // 6h safety cap

        /** Notification id for the throwaway foreground state on a no-op control action. */
        private const val PLACEHOLDER_NOTIF_ID = 0x59_70_4C_00

        /**
         * How long a job holds for the network before settling as paused. Long enough to ride out
         * a tunnel, a lift, or a router reboot; short enough that a genuinely dead connection does
         * not leave the job sitting in limbo indefinitely.
         */
        private const val NETWORK_WAIT_TIMEOUT_MS = 5L * 60 * 1000

        /** Grace period after a link reports itself validated, before re-running the transfer. */
        private const val NETWORK_SETTLE_DELAY_MS = 1_500L

        /** Build the start intent used by the UI layer. */
        fun startIntent(
            context: Context,
            jobId: String,
            url: String,
            quality: Quality,
            destDir: String?,
        ): Intent = Intent(context, DownloadService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_JOB_ID, jobId)
            putExtra(EXTRA_URL, url)
            putExtra(EXTRA_QUALITY, quality.id)
            if (destDir != null) putExtra(EXTRA_DEST, destDir)
        }

        /** Build the stream-start intent used by the Anime screen. */
        fun streamStartIntent(
            context: Context,
            jobId: String,
            url: String,
            quality: Quality,
            outName: String,
            referer: String?,
            headers: Map<String, String>,
            destDir: String?,
        ): Intent = Intent(context, DownloadService::class.java).apply {
            action = ACTION_STREAM_START
            putExtra(EXTRA_JOB_ID, jobId)
            putExtra(EXTRA_URL, url)
            putExtra(EXTRA_QUALITY, quality.id)
            putExtra(EXTRA_REFERER, referer)
            putExtra(EXTRA_OUTNAME, outName)
            putExtra(EXTRA_HEADERS, org.json.JSONObject(headers).toString())
            putExtra(EXTRA_DEST, destDir)
        }
    }
}

/**
 * True when a yt-dlp error means "this content needs a logged-in account" rather than a
 * transient failure. Delegates to the shared [isLoginGateMessage] so the download path and the
 * analyze path cannot drift apart — they previously kept two copies of the same signature list.
 */
private fun isLoginRequiredError(message: String): Boolean = isLoginGateMessage(message)
