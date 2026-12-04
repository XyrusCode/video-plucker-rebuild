package com.yausername.youtubedl_android

import android.content.Context
import android.os.Build
import com.fasterxml.jackson.databind.ObjectMapper
import com.yausername.youtubedl_android.mapper.VideoInfo
import com.yausername.youtubedl_common.utils.PayloadMarker
import com.yausername.youtubedl_common.utils.ZipUtils.unzip
import org.apache.commons.io.FileUtils
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.zip.ZipFile
import kotlin.collections.set

object YoutubeDL {
    private var initialized = false
    private var pythonPath: File? = null
    private var ffmpegPath: File? = null
    private var quickJsPath: File? = null
    private var ytdlpPath: File? = null
    private var binDir: File? = null
    private var ENV_LD_LIBRARY_PATH: String? = null
    private var ENV_SSL_CERT_FILE: String? = null
    private var ENV_PYTHONHOME: String? = null
    private var TMPDIR: String = ""
    private val idProcessMap = Collections.synchronizedMap(HashMap<String, Process>())

    /**
     * Job id → OS pid of the engine process launched for it. Needed because Android's
     * `java.lang.Process` has no pid accessor, and the only way to kill the ffmpeg grandchild is to
     * address it by pid. See [captureLaunchedPid].
     */
    private val idPidMap = Collections.synchronizedMap(HashMap<String, Int>())

    /** Field separator for `/proc/<pid>/stat`, which is whitespace-delimited after the comm field. */
    private val PROC_FIELD_SEPARATOR = Regex("\\s+")

    /** Guards the spawn-then-capture-pid sequence; see the use in [executeImpl]. */
    private val processLaunchLock = Any()

    /**
     * Initialize the engine from payloads the app has already downloaded to
     * [pythonPayload] and [ffmpegPayload].
     *
     * [onProgress] (when provided) is invoked with a 0..1 fraction of this module's share
     * (python unzip + yt-dlp write), only while real work happens, so warm launches stay
     * silent. FFmpeg's own unzip is reported separately by [com.yausername.ffmpeg.FFmpeg.init].
     *
     * The payloads are passed in rather than resolved from the APK: as native libs the
     * installer extracted ~49 MB on every install (a frozen "Installing…" bar for minutes on
     * some devices), and as assets they defeated ABI splitting, so every APK carried all
     * four ABIs. See EngineFetcher in the app.
     */
    @Synchronized
    @Throws(YoutubeDLException::class)
    fun init(
        appContext: Context,
        pythonPayload: File,
        ffmpegPayload: File,
        onProgress: ((Float) -> Unit)?,
    ) {
        if (initialized) return
        val baseDir = File(appContext.noBackupFilesDir, baseName)
        if (!baseDir.exists()) baseDir.mkdir()
        val packagesDir = File(baseDir, packagesRoot)
        // Only the loader stubs (libpython/ffmpeg/qjs/fprobe, ~1.4 MB) ship as native
        // libs: the OS installs them into nativeLibraryDir, the only place an app may
        // execve an ELF (SELinux blocks exec from app data; they are exec'd, not
        // dlopen'd). The heavy payloads are NOT in the APK at all — the app downloads
        // them at first launch and hands the files to initPython (see EngineFetcher).
        // A null nativeLibraryDir used to surface as a bare NPE in Sentry with no hint of
        // what was missing. Name the condition so the app can show a useful retry message.
        val nativeLibraryDir = appContext.applicationInfo?.nativeLibraryDir
            ?: throw YoutubeDLException("Native library directory unavailable")
        binDir = File(nativeLibraryDir)
        pythonPath = File(binDir, pythonBinName)
        ffmpegPath = File(binDir, ffmpegBinName)
        quickJsPath = File(binDir, quickJsBinName)
        val pythonDir = File(packagesDir, pythonDirName)
        val ffmpegDir = File(packagesDir, ffmpegDirName)
        val aria2cDir = File(packagesDir, aria2cDirName)
        val ytdlpDir = File(baseDir, ytdlpDirName)
        ytdlpPath = File(ytdlpDir, ytdlpBin)
        ENV_LD_LIBRARY_PATH = pythonDir.absolutePath + "/usr/lib" + ":" +
                ffmpegDir.absolutePath + "/usr/lib" + ":" +
                aria2cDir.absolutePath + "/usr/lib"
        ENV_SSL_CERT_FILE = pythonDir.absolutePath + "/usr/etc/tls/cert.pem"
        ENV_PYTHONHOME = pythonDir.absolutePath + "/usr"
        TMPDIR = appContext.cacheDir.absolutePath
        // Phase weights inside this module's 0..1 window: python unzip (~14 MB),
        // yt-dlp write (~3 MB). The app maps this window to ~0..0.30 of the whole prep
        // and FFmpeg's unzip (~36 MB) to 0.30..1.0.
        val pythonWeight = 0.95f
        val ytdlpWeight = 0.05f
        initPython(pythonPayload, pythonDir) { f -> onProgress?.invoke(f * pythonWeight) }
        init_ytdlp(appContext, ytdlpDir) { f -> onProgress?.invoke(pythonWeight + f * ytdlpWeight) }
        initialized = true
    }

    @Throws(YoutubeDLException::class)
    fun init_ytdlp(appContext: Context, ytdlpDir: File, onProgress: ((Float) -> Unit)? = null) {
        if (!ytdlpDir.exists()) ytdlpDir.mkdirs()
        val ytdlpBinary = File(ytdlpDir, ytdlpBin)
        // Always replace the bundled yt-dlp so app updates deliver the new version.
        // The old code only wrote when the file was missing, so updates left the
        // stale binary in place forever.
        try {
            if (ytdlpBinary.exists()) ytdlpBinary.delete()
            val inputStream =
                appContext.resources.openRawResource(R.raw.ytdlp) /* will be renamed to yt-dlp */
            FileUtils.copyInputStreamToFile(inputStream, ytdlpBinary)
            onProgress?.invoke(1f)
        } catch (e: Exception) {
            FileUtils.deleteQuietly(ytdlpDir)
            throw YoutubeDLException("failed to initialize", e)
        }
    }

    /**
     * Unpack the python payload fetched by the app.
     *
     * [pythonLib] is the downloaded zip, which the app places on disk before calling this.
     * It MUST be read through ZipUtils.unzip(File): unix permissions live in the zip's
     * central directory, so a sequential reader silently drops all 49 symlinks in this
     * payload and writes each link's target text as a plain file, which then fails to
     * dlopen ("too small to be an ELF executable: only found 13 bytes").
     */
    @Throws(YoutubeDLException::class)
    fun initPython(pythonLib: File, pythonDir: File, onProgress: ((Float) -> Unit)? = null) {
        if (!pythonLib.isFile) {
            throw YoutubeDLException("python payload missing at ${pythonLib.absolutePath}")
        }
        // Size doubles as the version: a truncated or half-written download has a
        // different length, and PayloadMarker refuses to match a differing version.
        val pythonVersion = pythonLib.length().toString()
        if (!PayloadMarker.isCurrent(pythonDir, pythonVersion)) {
            FileUtils.deleteQuietly(pythonDir)
            pythonDir.mkdirs()
            try {
                unzip(pythonLib, pythonDir, onProgress)
            } catch (e: Exception) {
                FileUtils.deleteQuietly(pythonDir)
                throw YoutubeDLException("failed to initialize", e)
            }
            PayloadMarker.markCurrent(pythonDir, pythonVersion)
        }
    }

    private fun assertInit() {
        check(initialized) { "instance not initialized" }
    }

    @Throws(YoutubeDLException::class, InterruptedException::class, CanceledException::class)
    fun getInfo(url: String): VideoInfo {
        val request = YoutubeDLRequest(url)
        return getInfo(request)
    }

    @Throws(YoutubeDLException::class, InterruptedException::class, CanceledException::class)
    fun getInfo(request: YoutubeDLRequest): VideoInfo {
        request.addOption("--dump-json")
        val response = execute(request, null, null)
        val videoInfo: VideoInfo = try {
            objectMapper.readValue(response.out, VideoInfo::class.java)
        } catch (e: IOException) {
            throw YoutubeDLException("Unable to parse video information", e)
        } ?: throw YoutubeDLException("Failed to fetch video information")
        return videoInfo
    }

    private fun ignoreErrors(request: YoutubeDLRequest, out: String): Boolean {
        return request.hasOption("--dump-json") && !out.isEmpty() && request.hasOption("--ignore-errors")
    }

    fun destroyProcessById(id: String): Boolean {
        val p = idProcessMap[id] ?: return false
        var alive = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            alive = p.isAlive
        }
        if (alive) {
            // Take down the whole tree, not just yt-dlp. It spawns ffmpeg as a grandchild, and a
            // surviving ffmpeg keeps writing into a directory the caller already parked.
            //
            // Only while the child is still alive: once it exits its pid is released and may be
            // reused, and a recycled pid would drag down an unrelated process and its children.
            // The pause path calls this while the transfer is running, so the case that matters
            // is covered; the rarer "already exited, orphan ffmpeg left behind" case is left to
            // the OS rather than risked.
            idPidMap.remove(id)?.let { killProcessTree(it) }
            p.destroy()
        }
        idPidMap.remove(id)
        // Always drop the registry entry, even for a process that already exited. Leaving it behind
        // made the next execute() with the same id fail with "Process ID already exists", so a
        // resume right after a pause could never relaunch.
        idProcessMap.remove(id)
        return alive
    }

    /**
     * Record the pid of the process just launched, keyed by job id.
     *
     * Android's `java.lang.Process` exposes no pid accessor, so the only way to reach a specific
     * engine process is to find it in `/proc`. Recording it per job id matters because downloads
     * run concurrently: killing "our children" generically would take sibling jobs down with it.
     */
    private fun captureLaunchedPid(processId: String) {
        val me = try {
            android.system.Os.getpid()
        } catch (e: Exception) {
            return
        }
        // pids are Int (Os.getpid/Os.kill use Int), but starttime is a long-valued field and can
        // exceed Int range on a device with a long uptime, so it stays Long.
        var bestPid = -1
        var bestStart = -1L
        for ((pid, stat) in procStats()) {
            if (stat.ppid != me) continue
            if (stat.startTime > bestStart) {
                bestStart = stat.startTime
                bestPid = pid
            }
        }
        if (bestPid > 0) idPidMap[processId] = bestPid
    }

    /** SIGKILL [root] and every process descending from it. */
    private fun killProcessTree(root: Int) {
        val parents = HashMap<Int, Int>()
        for ((pid, stat) in procStats()) parents[pid] = stat.ppid

        val victims = ArrayList<Int>()
        val seen = HashSet<Int>()
        var frontier = listOf(root)
        while (frontier.isNotEmpty()) {
            // Snapshot the next generation before adding it, so each pass descends exactly one
            // level and no pid is visited twice.
            val next = parents.filterKeys { it !in seen }.filterValues { it in frontier }.keys.sorted()
            next.forEach { seen.add(it) }
            victims.addAll(next)
            frontier = next
        }
        victims.forEach { pid ->
            try {
                android.system.Os.kill(pid, android.system.OsConstants.SIGKILL)
            } catch (e: Exception) {
                // Already gone, or not ours to signal. Nothing useful to do either way.
            }
        }
    }

    private class ProcStat(val ppid: Int, val startTime: Long)

    /**
     * pid → parsed `/proc/<pid>/stat` for every visible process.
     *
     * The stat line is `pid (comm) state ppid ...`, and comm may itself contain spaces and
     * parentheses, so everything is read relative to the *last* `)`. Field 22 overall (starttime)
     * is therefore index 19 of that tail.
     */
    private fun procStats(): Map<Int, ProcStat> {
        val out = HashMap<Int, ProcStat>()
        val entries = File("/proc").listFiles() ?: return out
        for (entry in entries) {
            if (!entry.isDirectory) continue
            val pid = entry.name.toIntOrNull() ?: continue
            val line = try {
                File(entry, "stat").readText()
            } catch (e: Exception) {
                continue
            }
            val fields = line.substringAfterLast(')').trim().split(PROC_FIELD_SEPARATOR)
            val ppid = fields.getOrNull(1)?.toIntOrNull() ?: continue
            val startTime = fields.getOrNull(19)?.toLongOrNull() ?: 0L
            out[pid] = ProcStat(ppid, startTime)
        }
        return out
    }

    class CanceledException : Exception()

    @Throws(YoutubeDLException::class, InterruptedException::class, CanceledException::class)
    fun execute(
        request: YoutubeDLRequest,
        processId: String? = null,
        callback: ((Float, Long, String) -> Unit)? = null
    ): YoutubeDLResponse {
        return executeImpl(request, processId, false, callback)
    }

    @JvmOverloads
    @Throws(YoutubeDLException::class, InterruptedException::class, CanceledException::class)
    fun execute(
        request: YoutubeDLRequest,
        processId: String? = null,
        redirectErrorStream: Boolean = false,
        callback: ((Float, Long, String) -> Unit)? = null
    ): YoutubeDLResponse {
        return executeImpl(request, processId, redirectErrorStream, callback)
    }

    @Throws(YoutubeDLException::class, InterruptedException::class, CanceledException::class)
    private fun executeImpl(
        request: YoutubeDLRequest,
        processId: String? = null,
        redirectErrorStream: Boolean = false,
        callback: ((Float, Long, String) -> Unit)? = null
    ) : YoutubeDLResponse {
        assertInit()
        if (processId != null && idProcessMap.containsKey(processId)) throw YoutubeDLException("Process ID already exists")
        // disable caching unless explicitly requested
        if (!request.hasOption("--cache-dir") || request.getOption("--cache-dir") == null) {
            request.addOption("--no-cache-dir")
        }

        if (request.buildCommand().contains("libaria2c.so")) {
            request
                .addOption("--external-downloader-args", "aria2c:--summary-interval=1")
                .addOption(
                    "--external-downloader-args",
                    "aria2c:--ca-certificate=$ENV_SSL_CERT_FILE",
                )
        }

        request.addOption("--js-runtimes", "quickjs:${quickJsPath!!.absolutePath}")

        /* Set ffmpeg location, See https://github.com/xibr/ytdlp-lazy/issues/1 */
        request.addOption("--ffmpeg-location", ffmpegPath!!.absolutePath)
        val youtubeDLResponse: YoutubeDLResponse
        val process: Process
        val exitCode: Int
        val outBuffer = StringBuffer() //stdout
        val errBuffer = StringBuffer() //stderr
        val startTime = System.currentTimeMillis()
        val args = request.buildCommand()
        val command: MutableList<String?> = ArrayList()
        command.addAll(listOf(pythonPath!!.absolutePath, ytdlpPath!!.absolutePath))
        command.addAll(args)
        val processBuilder = ProcessBuilder(command)
            .redirectErrorStream(redirectErrorStream)

        processBuilder.environment().apply {
            this["LD_LIBRARY_PATH"] = ENV_LD_LIBRARY_PATH
            this["SSL_CERT_FILE"] = ENV_SSL_CERT_FILE
            this["PATH"] = System.getenv("PATH") + ":" + binDir!!.absolutePath
            this["PYTHONHOME"] = ENV_PYTHONHOME
            this["HOME"] = ENV_PYTHONHOME
            this["TMPDIR"] = TMPDIR
        }

        process = try {
            // Spawning and capturing the pid must be atomic. Capturing works by finding our newest
            // direct child, so two downloads launching at the same instant could otherwise both
            // record the same pid, and destroying one job would kill the other.
            synchronized(processLaunchLock) {
                processBuilder.start().also { started ->
                    if (processId != null) {
                        idProcessMap[processId] = started
                        captureLaunchedPid(processId)
                    }
                }
            }
        } catch (e: IOException) {
            throw YoutubeDLException(e)
        }
        val outStream = process.inputStream
        val errStream = process.errorStream
        val stdOutProcessor = StreamProcessExtractor(outBuffer, outStream, callback)
        val stdErrProcessor = StreamGobbler(errBuffer, errStream)
        exitCode = try {
            stdOutProcessor.join()
            stdErrProcessor.join()
            process.waitFor()
        } catch (e: InterruptedException) {
            process.destroy()
            if (processId != null) {
                idProcessMap.remove(processId)
                idPidMap.remove(processId)
            }
            throw e
        }
        val out = outBuffer.toString()
        val err = errBuffer.toString()
        if (exitCode > 0) {
            if (processId != null && !idProcessMap.containsKey(processId))
                throw CanceledException()
            if (!ignoreErrors(request, out)) {
                idProcessMap.remove(processId)
                idPidMap.remove(processId)
                throw YoutubeDLException(err.withoutAdvisoryWarnings())
            }
        }
        idProcessMap.remove(processId)
        idPidMap.remove(processId)

        val elapsedTime = System.currentTimeMillis() - startTime
        youtubeDLResponse = YoutubeDLResponse(command, exitCode, elapsedTime, out, err)
        return youtubeDLResponse
    }

    @Synchronized
    @Throws(YoutubeDLException::class)
    fun updateYoutubeDL(
        appContext: Context,
        updateChannel: UpdateChannel = UpdateChannel.STABLE
    ): UpdateStatus? {
        assertInit()
        return try {
            YoutubeDLUpdater.update(appContext, updateChannel)
        } catch (e: IOException) {
            throw YoutubeDLException("failed to update youtube-dl", e)
        }
    }

    fun version(appContext: Context?): String? {
        return YoutubeDLUpdater.version(appContext)
    }

    fun versionName(appContext: Context?): String? {
        return YoutubeDLUpdater.versionName(appContext)
    }

    enum class UpdateStatus {
        DONE, ALREADY_UP_TO_DATE
    }

    open class UpdateChannel(val apiUrl: String) {
        object STABLE : UpdateChannel("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest")
        object NIGHTLY :
            UpdateChannel("https://api.github.com/repos/yt-dlp/yt-dlp-nightly-builds/releases/latest")
        object MASTER :
            UpdateChannel("https://api.github.com/repos/yt-dlp/yt-dlp-master-builds/releases/latest")

        companion object {
            @JvmField
            val _STABLE: STABLE = STABLE

            @JvmField
            val _NIGHTLY: NIGHTLY = NIGHTLY

            @JvmField
            val _MASTER: MASTER = MASTER
        }
    }


    const val baseName = "youtubedl-android"

    /** Where [init] expects the unpacked python package to live. */
    @JvmStatic
    fun pythonPackageDir(baseDir: File): File =
        File(File(File(baseDir, baseName), packagesRoot), pythonDirName)

    private const val packagesRoot = "packages"
    private const val pythonBinName = "libpython.so"
    private const val pythonDirName = "python"
    private const val ffmpegDirName = "ffmpeg"
    private const val ffmpegBinName = "libffmpeg.so"
    private const val quickJsBinName = "libqjs.so"
    private const val aria2cDirName = "aria2c"
    const val ytdlpDirName = "yt-dlp"
    const val ytdlpBin = "yt-dlp"
    val objectMapper = ObjectMapper()

    @JvmStatic
    fun getInstance() = this
}

/**
 * yt-dlp prints its "your version is older than 90 days" advisory on stderr before the
 * actual error. Promoting that whole buffer into an exception made one stale warning look
 * like hundreds of distinct crashes in Sentry. Keep the actionable lines only.
 */
private fun String.withoutAdvisoryWarnings(): String = lineSequence()
    .filterNot { line ->
        val lower = line.lowercase()
        lower.contains("older than 90 days") ||
            lower.contains("strongly recommended to always use the latest version") ||
            lower.contains("run \"yt-dlp --update\"") ||
            lower.contains("to suppress this warning")
    }
    .joinToString("\n")
    .trim()
    .ifEmpty { "yt-dlp failed" }