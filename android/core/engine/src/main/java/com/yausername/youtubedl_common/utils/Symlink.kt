package com.yausername.youtubedl_common.utils

import android.system.Os

/**
 * Creates a symlink at [path] whose target is [target].
 *
 * Indirected so JVM unit tests can assert on what the extraction asked for:
 * `android.system.Os` is a stub on the unit-test classpath whose methods always throw.
 */
fun interface Symlink {
    fun create(target: String, path: String)

    companion object {
        /**
         * The real thing, and the only correct implementation for this payload.
         *
         * The engine payloads carry ~104 symlink entries per ABI (`libz.so.1` ->
         * `libz.so.1.3.1`, `libavformat.so` -> `libavformat.so.61`, ...) and `dlopen`
         * resolves those names, so they must be restored as links rather than files.
         */
        val OS = Symlink { target, path -> Os.symlink(target, path) }
    }
}