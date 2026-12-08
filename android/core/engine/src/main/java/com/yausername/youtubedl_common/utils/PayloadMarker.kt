package com.yausername.youtubedl_common.utils

import java.io.File

/**
 * Bookkeeping for an unpacked engine payload under
 * `noBackupFilesDir/youtubedl-android/packages/<name>`.
 *
 * The payloads are fetched at first launch rather than shipped in the APK: as `jniLibs`
 * the installer has to extract ~49 MB on every install (minutes of a frozen bar on some
 * devices), and as `assets` they defeat `splits.abi`, which filters `lib/<abi>/` but never
 * `assets/`, so every APK carried all four ABIs (~186 MB).
 */
object PayloadMarker {
    private const val MARKER_NAME = ".extracted"

    /**
     * True only when [dir] holds a *completed* unpack of [version].
     *
     * Neither "the directory exists" nor "the recorded size matches" is proof of a good
     * unpack, and both were the original guard. A process killed mid-unpack leaves a
     * partial directory that still exists, and 6.5.3-7.0.0 wrote every symlink entry as a
     * plain file containing its target text: a directory of exactly the right size that
     * could not load a single shared library.
     *
     * The marker is written only after a fully successful unpack, so a missing or stale
     * marker always forces a re-extract. That makes the upgrade itself the repair.
     */
    fun isCurrent(dir: File, version: String): Boolean {
        val marker = File(dir, MARKER_NAME)
        return marker.isFile && marker.readText() == version
    }

    /** Call only after a fully successful unpack. */
    fun markCurrent(dir: File, version: String) {
        File(dir, MARKER_NAME).writeText(version)
    }
}