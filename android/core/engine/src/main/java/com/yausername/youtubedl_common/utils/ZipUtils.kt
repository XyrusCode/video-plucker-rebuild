package com.yausername.youtubedl_common.utils

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.io.IOUtils
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Extraction of the engine payloads (python, ffmpeg).
 *
 * **Only the random-access [ZipFile] path can extract these payloads correctly.** Unix
 * permissions live in a zip's central directory, which a sequential reader
 * (`ZipArchiveInputStream`, or anything else streaming the entries) never reaches. Reading
 * this payload sequentially therefore reports all 1007 entries as plain files and silently
 * loses all 49 symlinks, and the streaming overload that used to do this was removed rather
 * than fixed: it cannot be made correct, and a compile error beats silent corruption.
 */
object ZipUtils {
    fun unzip(sourceFile: File?, targetDirectory: File) {
        unzip(sourceFile, targetDirectory, null)
    }

    /**
     * Same as [unzip] but reports extraction progress (0..1, by uncompressed bytes)
     * via [onProgress] while entries are written.
     */
    @JvmOverloads
    fun unzip(
        sourceFile: File?,
        targetDirectory: File,
        onProgress: ((Float) -> Unit)?,
        symlink: Symlink = Symlink.OS,
    ) {
        ZipFile(sourceFile).use { zipFile ->
            val entryList = zipFile.entries.toList()
            val totalSize = entryList.sumOf { it.size }
            var extracted = 0L
            for (entry in entryList) {
                // Lazy: commons-compress allows only one open entry stream at a time, and a
                // directory entry must never have one opened for it.
                writeEntry(entry, { zipFile.getInputStream(entry) }, targetDirectory, symlink)
                extracted += entry.size
                onProgress?.invoke(if (totalSize > 0) extracted.toFloat() / totalSize else 1f)
            }
        }
    }

    private fun writeEntry(
        entry: ZipArchiveEntry,
        openEntry: () -> InputStream,
        targetDirectory: File,
        symlink: Symlink,
    ) {
        val entryDestination = File(targetDirectory, entry.name)
        // prevent zipSlip
        if (!entryDestination.canonicalPath.startsWith(targetDirectory.canonicalPath + File.separator)) {
            throw IllegalAccessException("Entry is outside of the target dir: " + entry.name)
        }
        when {
            entry.isDirectory -> entryDestination.mkdirs()
            // The branch the streaming overload was missing. Writing a link's target text
            // into a plain file instead produced a `libz.so.1` of 13 bytes ("libz.so.1.3.1"),
            // which fails to load with "too small to be an ELF executable: only found 13 bytes".
            entry.isUnixSymlink -> {
                entryDestination.parentFile?.mkdirs()
                val linkTarget = openEntry().use { IOUtils.toString(it, StandardCharsets.UTF_8) }
                symlink.create(linkTarget, entryDestination.absolutePath)
            }
            else -> {
                entryDestination.parentFile?.mkdirs()
                openEntry().use { input ->
                    FileOutputStream(entryDestination).use { out -> IOUtils.copy(input, out) }
                }
                // The payload contains executables (python, ffmpeg, ffprobe, scripts);
                // FileOutputStream writes 0644, so grant exec or spawning them fails
                // with EACCES. Harmless for plain data files.
                entryDestination.setExecutable(true)
            }
        }
    }
}