package com.yausername.ffmpeg

import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_common.utils.PayloadMarker
import com.yausername.youtubedl_common.utils.ZipUtils.unzip
import org.apache.commons.io.FileUtils
import java.io.File

object FFmpeg {
    private var initialized = false

    /**
     * Initialize ffmpeg from [ffmpegPayload], a zip the app has already downloaded.
     *
     * [onProgress] (when provided) is invoked with a 0..1 fraction of the ffmpeg unzip,
     * only while real work is happening, so warm launches stay silent. The exec-allowed
     * `libffmpeg.so` / `libffprobe.so` stubs are still real native libs installed by the
     * OS into nativeLibraryDir by [com.yausername.youtubedl_android.YoutubeDL.init].
     *
     * Read through ZipUtils.unzip(File), never a stream: this payload's 55 symlinks
     * (`libavformat.so` -> `libavformat.so.61`, ...) are marked only in the zip's central
     * directory, so a sequential reader drops them and every dlopen of a shared library
     * fails.
     */
    @Synchronized
    fun init(ffmpegPayload: File, ffmpegDir: File, onProgress: ((Float) -> Unit)?) {
        if (initialized) return
        if (!ffmpegPayload.isFile) {
            throw YoutubeDLException("ffmpeg payload missing at ${ffmpegPayload.absolutePath}")
        }
        // Size doubles as the version; PayloadMarker refuses to match a differing one, so a
        // truncated download cannot be mistaken for the payload already unpacked.
        val ffmpegVersion = ffmpegPayload.length().toString()
        if (!PayloadMarker.isCurrent(ffmpegDir, ffmpegVersion)) {
            FileUtils.deleteQuietly(ffmpegDir)
            ffmpegDir.mkdirs()
            try {
                unzip(ffmpegPayload, ffmpegDir, onProgress)
            } catch (e: Exception) {
                FileUtils.deleteQuietly(ffmpegDir)
                throw YoutubeDLException("failed to initialize", e)
            }
            PayloadMarker.markCurrent(ffmpegDir, ffmpegVersion)
        }
        initialized = true
    }

    @JvmStatic
    fun getInstance() = this

    /** Where [init] expects the unpacked ffmpeg package to live. */
    @JvmStatic
    fun packagesDir(baseDir: File): File = File(File(baseDir, baseName), packagesRoot)

    /** The unpacked ffmpeg package directory, under `noBackupFilesDir`. */
    @JvmStatic
    fun packageDir(baseDir: File): File = File(packagesDir(baseDir), ffmpegDirName)

    private const val baseName = "youtubedl-android"
    private const val packagesRoot = "packages"
    private const val ffmpegDirName = "ffmpeg"
}