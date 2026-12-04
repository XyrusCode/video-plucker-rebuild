package com.yausername.youtubedl_common.utils

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.io.IOUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Guards the regression that broke every fresh install from 6.5.3 to 7.0.0.
 *
 * The payloads were moved to `assets/` so installs would not extract ~49 MB, and they were
 * then unpacked with a sequential zip reader. Unix permissions live in a zip's central
 * directory, so a sequential reader reports every entry as a plain file and drops all 49
 * symlinks in the python payload (55 in ffmpeg). Each dropped link was written as a regular
 * file containing its own target text, so `usr/lib/libz.so.1` became a 13-byte file reading
 * "libz.so.1.3.1" and every download died with:
 *
 *   ImportError: dlopen failed: ".../usr/lib/libz.so.1" is too small to be an ELF
 *   executable: only found 13 bytes
 *
 * Upgrading devices never noticed, because the re-extract guard was the payload's byte
 * length and moving jniLibs -> assets did not change it.
 */
class PayloadExtractionTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val createdLinks = mutableListOf<Pair<String, String>>()

    /** Stands in for android.system.Os, which throws on the unit-test classpath. */
    private val symlink = Symlink { target, path -> createdLinks += target to path }

    // ---------------------------------------------------------------- synthetic zip

    @Test
    fun `unzip restores symlinks instead of writing their target as a plain file`() {
        val zip = tmp.newFile("payload.zip")
        writeZip(zip) { out ->
            out.putFile("usr/lib/libz.so.1.3.1", ELF_BODY)
            out.putLink("usr/lib/libz.so.1", "libz.so.1.3.1")
        }
        val out = tmp.newFolder("unpacked")

        ZipUtils.unzip(zip, out, null, symlink)

        val link = File(out, "usr/lib/libz.so.1")
        assertEquals(
            "libz.so.1.3.1 must be restored as a symlink",
            listOf("libz.so.1.3.1" to link.absolutePath),
            createdLinks,
        )
        assertFalse(
            "the link target must not also be written as a regular file",
            link.exists(),
        )
        assertArrayEquals(
            "the real library behind the link must still be extracted",
            ELF_BODY,
            File(out, "usr/lib/libz.so.1.3.1").readBytes(),
        )
    }

    @Test
    fun `unzip rejects an entry that escapes the target directory`() {
        val zip = tmp.newFile("evil.zip")
        writeZip(zip) { out -> out.putFile("../escaped.txt", ByteArray(8)) }

        val error = runCatching {
            ZipUtils.unzip(zip, tmp.newFolder("unpacked"), null, symlink)
        }.exceptionOrNull()

        assertTrue(
            "expected a zipSlip rejection, got $error",
            error is IllegalAccessException,
        )
        assertFalse(File(tmp.root, "escaped.txt").exists())
    }

    // ---------------------------------------------------------------- shipped payload

    @Test
    fun `published python payload carries libz as a symlink to a real ELF`() {
        val payload = payload(ARM64, "python") ?: return skipNoPayloads()

        ZipFile(payload).use { zip ->
            val entries = zip.entries.toList().associateBy { it.name }

            val link = entries.getValue("usr/lib/libz.so.1")
            assertTrue("usr/lib/libz.so.1 must be a symlink entry", link.isUnixSymlink)

            val target = zip.getInputStream(link).use {
                IOUtils.toString(it, StandardCharsets.UTF_8)
            }
            val resolved = entries.getValue(resolve(link.name, target))

            assertTrue(
                "libz behind the link is only ${resolved.size} bytes, so the link text " +
                    "would be mistaken for the library",
                resolved.size > 70_000,
            )
            assertArrayEquals(ELF_MAGIC, readMagic(zip, resolved))
        }
    }

    @Test
    fun `published payloads still contain symlinks on every ABI that is published`() {
        var checked = 0
        for (abi in listOf(ARM64, "armeabi-v7a", "x86_64")) {
            for (name in listOf("python", "ffmpeg")) {
                val payload = payload(abi, name) ?: continue
                checked++
                ZipFile(payload).use { zip ->
                    // getEntries() is an Enumeration, not an Iterable; toList() like ZipUtils does.
                    val links = zip.entries.toList().count { it.isUnixSymlink }
                    assertTrue(
                        "$abi/$name has no symlinks; extraction would silently corrupt it",
                        links > 0,
                    )
                }
            }
        }
        if (checked == 0) skipNoPayloads()
    }

    @Test
    fun `unpacking the real payload yields a libz that dlopen can open`() {
        val payload = payload(ARM64, "python") ?: return skipNoPayloads()
        val out = tmp.newFolder("python")

        ZipUtils.unzip(payload, out, null, symlink)

        val link = File(out, "usr/lib/libz.so.1")
        assertTrue(
            "libz.so.1 was not created as a symlink; links seen: " +
                createdLinks.map { it.second.substringAfterLast('/') },
            createdLinks.any { it.second == link.absolutePath },
        )
        assertFalse("libz.so.1 must not exist as a plain file", link.isFile)
    }

    // ---------------------------------------------------------------- marker

    @Test
    fun `marker is current only for a completed unpack of the same version`() {
        val dir = tmp.newFolder("packages")

        assertFalse("nothing unpacked yet", PayloadMarker.isCurrent(dir, "100"))

        PayloadMarker.markCurrent(dir, "100")
        assertTrue(PayloadMarker.isCurrent(dir, "100"))
        assertFalse("payload changed", PayloadMarker.isCurrent(dir, "200"))

        // A directory that exists but was never completed (process killed mid-unpack) is
        // exactly the case the old `dir.exists()` guard let through.
        val partial = tmp.newFolder("partial")
        File(partial, "usr").mkdirs()
        assertFalse("partial unpack", PayloadMarker.isCurrent(partial, "100"))
    }

    // ---------------------------------------------------------------- helpers

    /** The repo root, found by walking up from wherever the JVM started. */
    private val repoRoot: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "android/core/engine/src/main/jniLibs").isDirectory }
            ?: error(
                "could not locate the repo root from " + File("").absolutePath,
            )
    }

    /**
     * The published payload for [abi] (name is "python" or "ffmpeg").
     *
     * The payloads live in git's object store (they left the working tree in 7.0.2) and are
     * materialised into engine-payloads/ by scripts/build-engine-manifest.ps1 before a
     * release. When they are absent these tests skip rather than fail: they guard a release
     * step that only runs at publish time, and a missing checkout must not break the build.
     */
    private fun payload(abi: String, name: String): File? =
        File(repoRoot, "engine-payloads/$abi-$name.zip").takeIf { it.isFile }

    /**
     * Skip this test when the payloads are not checked out.
     *
     * JUnit 4 reports an AssumptionViolatedException as "skipped" rather than failed, which is
     * what we want: these assertions guard the publish step, and a plain clone legitimately
     * has no payloads. The message goes to stdout because a skipped test is otherwise
     * invisible and could be mistaken for the payloads having been verified.
     */
    private fun skipNoPayloads(): Nothing {
        println(
            "SKIPPED: engine-payloads/ is empty, so the published payloads were not checked. " +
                "Run scripts/build-engine-manifest.ps1 to restore them before a release.",
        )
        throw org.junit.AssumptionViolatedException("engine payloads are not present")
    }

    /** Resolves an archive-relative symlink target against the link's own directory. */
    private fun resolve(linkName: String, target: String): String {
        if (target.startsWith("/")) return target.removePrefix("/")
        val parent = linkName.substringBeforeLast('/', "")
        return if (parent.isEmpty()) target else "$parent/$target"
    }

    private fun readMagic(zip: ZipFile, entry: ZipArchiveEntry): ByteArray {
        val magic = ByteArray(4)
        zip.getInputStream(entry).use { it.read(magic) }
        return magic
    }

    private fun writeZip(file: File, build: (ZipArchiveOutputStream) -> Unit) {
        ZipArchiveOutputStream(FileOutputStream(file)).use { out ->
            build(out)
            out.finish()
        }
    }

    private fun ZipArchiveOutputStream.putFile(path: String, bytes: ByteArray) {
        val entry = ZipArchiveEntry(path)
        // 0100644: a regular file with rw-r--r--. Setting the mode also marks the entry
        // as UNIX, which is what puts the permission bits in the external attributes.
        entry.unixMode = 0x81A4
        putArchiveEntry(entry)
        write(bytes)
        closeArchiveEntry()
    }

    private fun ZipArchiveOutputStream.putLink(path: String, target: String) {
        val entry = ZipArchiveEntry(path)
        // 0120777: a symlink with rwxrwxrwx. The link text is the entry's *content*.
        entry.unixMode = 0xA1FF
        putArchiveEntry(entry)
        write(target.toByteArray(StandardCharsets.UTF_8))
        closeArchiveEntry()
    }

    private companion object {
        const val ARM64 = "arm64-v8a"
        val ELF_MAGIC = byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte())
        val ELF_BODY = ELF_MAGIC + ByteArray(4096) { 0x42 }
    }
}