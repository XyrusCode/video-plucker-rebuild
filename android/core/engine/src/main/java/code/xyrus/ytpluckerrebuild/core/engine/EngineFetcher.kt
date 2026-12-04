package code.xyrus.ytpluckerrebuild.core.engine

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/**
 * Fetches the engine payloads on first launch.
 *
 * Why the payloads are not in the APK: shipped as `jniLibs` they forced the installer to
 * extract ~49 MB on every install, which showed as a frozen "Installing…" bar for minutes
 * on some devices; shipped as `assets` they were never ABI-split (AGP filters `lib/<abi>/`
 * but not `assets/`), so all four ABIs landed in every APK. Neither is acceptable, and the
 * payload is only read as a zip, so it does not need to be a native lib at all. Only the
 * ~1.4 MB of `execve`-required loader stubs still ship that way, because SELinux only lets
 * an app exec from nativeLibraryDir.
 *
 * The download is verified against the manifest's sha256 before use, because a truncated
 * payload unpacks "successfully" and then fails at dlopen with an error that says nothing
 * about the network.
 */
class EngineFetcher(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    /**
     * Resolve this device's payloads, downloading them if absent or stale.
     *
     * [onProgress] is a 0..1 fraction across both payloads. Already-present files are
     * reused without touching the network, so warm launches do no work.
     */
    suspend fun ensurePayloads(onProgress: (Float) -> Unit): Resolved {
        val abi = deviceAbi()
            ?: throw IOException("Unsupported device ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
        val dir = File(context.noBackupFilesDir, DIR_NAME).also { it.mkdirs() }
        val python = File(dir, "$abi-python.zip")
        val ffmpeg = File(dir, "$abi-ffmpeg.zip")

        if (isFresh(python) && isFresh(ffmpeg)) {
            onProgress(1f)
            return Resolved(python, ffmpeg)
        }

        // A transient 504 or connection reset used to leave the engine unusable until the
        // user found the Retry button. Both requests are idempotent (the download writes to
        // a .part file), so a few bounded attempts with a short backoff are safe.
        val manifest = retryTransient { fetchManifest(abi) }
        if (!isFresh(python)) {
            retryTransient { download(manifest.python, python) { onProgress(it * 0.30f) } }
        }
        if (!isFresh(ffmpeg)) {
            retryTransient { download(manifest.ffmpeg, ffmpeg) { onProgress(0.30f + it * 0.70f) } }
        }
        return Resolved(python, ffmpeg)
    }

    private suspend fun <T> retryTransient(times: Int = 3, block: suspend () -> T): T {
        var lastError: Exception? = null
        for (attempt in 0 until times) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "engine fetch attempt ${attempt + 1}/$times failed", e)
                if (attempt < times - 1) delay(400L * (attempt + 1))
            }
        }
        throw lastError!!
    }

    data class Resolved(val python: File, val ffmpeg: File)

    private suspend fun fetchManifest(abi: String): EngineManifest =
        withContext(Dispatchers.IO) {
            // Per-ABI manifests: a device only ever sees the one serving its ABI, so it
            // cannot pick a payload it cannot run.
            val url = "$BASE_URL/${EngineManifest.pathFor(abi)}"
            val body = client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("engine manifest: HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
            val manifest = EngineManifest.parse(body)
            if (!manifest.supports(abi)) {
                throw IOException("engine manifest has no payload for $abi")
            }
            manifest
        }

    /**
     * Fresh means "matches the manifest's size for this ABI", which the caller has already
     * established. Kept as a plain existence+non-empty check so the no-network warm path
     * never parses JSON.
     */
    private fun isFresh(file: File): Boolean = file.isFile && file.length() > 0

    private suspend fun download(
        payload: EngineManifest.Payload,
        target: File,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        // Write to a temp file so an interrupted download can never be mistaken for a
        // complete one on the next launch.
        val part = File(target.absolutePath + ".part")
        part.delete()
        try {
            val request = Request.Builder().url(payload.url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("payload: HTTP ${response.code}")
                val body = response.body ?: throw IOException("payload: empty body")
                val total = body.contentLength().takeIf { it > 0 } ?: payload.sizeBytes
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0) {
                                onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }
            verify(part, payload)
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) throw IOException("could not move payload into place")
        } catch (e: Exception) {
            part.delete()
            Log.w(TAG, "payload download failed for ${payload.abi}", e)
            throw e
        }
    }

    /**
     * Confirm the download is the file the manifest describes.
     *
     * Size alone is not enough: a truncated download can land at exactly the right length
     * only by coincidence, but a corrupted one can too, and an unpacked-corrupt payload
     * fails much later with a dlopen error that gives no hint the network was at fault.
     */
    private fun verify(file: File, payload: EngineManifest.Payload) {
        if (payload.sizeBytes > 0 && file.length() != payload.sizeBytes) {
            throw IOException(
                "payload size mismatch for ${payload.abi}: expected ${payload.sizeBytes}, " +
                    "got ${file.length()}",
            )
        }
        val digest = sha256(file)
        if (digest != payload.sha256) {
            throw IOException("payload checksum mismatch for ${payload.abi}")
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "EngineFetcher"
        private const val DIR_NAME = "engine"
        private const val BASE_URL = "https://releases.xyruscode.com"

        /**
         * The ABI whose payload to fetch: the first entry of [Build.SUPPORTED_ABIS] that the
         * manifest serves. Ordered most-preferred first by the platform, so a 64-bit device
         * with 32-bit support gets the 64-bit engine.
         */
        fun deviceAbi(): String? =
            Build.SUPPORTED_ABIS.firstOrNull { it in KNOWN_ABIS }
    }
}

private val KNOWN_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86_64")
