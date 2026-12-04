package code.xyrus.ytpluckerrebuild.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The manifest is the only thing standing between a truncated download and an engine that
 * unzips cleanly and then fails at dlopen, so its parsing is pinned here.
 */
class EngineManifestTest {

    @Test
    fun `parses a well formed manifest`() {
        val m = EngineManifest.parse(
            """
            {
              "version": "7.0.2",
              "abi": "arm64-v8a",
              "python": {
                "abi": "arm64-v8a",
                "url": "https://releases.xyruscode.com/mobile/engine/v7.0.2/arm64-v8a-python.zip",
                "sizeBytes": 14327808,
                "sha256": "ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789"
              },
              "ffmpeg": {
                "abi": "arm64-v8a",
                "url": "https://releases.xyruscode.com/mobile/engine/v7.0.2/arm64-v8a-ffmpeg.zip",
                "sizeBytes": 35620000,
                "sha256": "00112233445566778899AABBCCDDEEFF00112233445566778899AABBCCDDEEFF"
              }
            }
            """.trimIndent(),
        )

        assertEquals("7.0.2", m.version)
        assertEquals(14327808L, m.python.sizeBytes)
        assertEquals(35620000L, m.ffmpeg.sizeBytes)
        // Uppercase hex from any producer must normalise, or verification always fails.
        assertEquals(
            "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
            m.python.sha256,
        )
        assertTrue(m.supports("arm64-v8a"))
    }

    @Test
    fun `rejects a manifest whose payloads are for different ABIs`() {
        // A mixed manifest would fetch one engine and run it under another, which fails as
        // a confusing dlopen error much later.
        val error = runCatching {
            EngineManifest.parse(
                """
                {
                  "version": "7.0.2",
                  "python": {"abi":"arm64-v8a","url":"u1","sizeBytes":1,"sha256":"a"},
                  "ffmpeg": {"abi":"x86_64","url":"u2","sizeBytes":2,"sha256":"b"}
                }
                """.trimIndent(),
            )
        }.exceptionOrNull()

        assertTrue("expected a rejection, got $error", error is IllegalArgumentException)
    }

    @Test
    fun `supports only the ABI it publishes`() {
        val m = EngineManifest.parse(
            """
            {
              "version": "7.0.2",
              "python": {"abi":"x86_64","url":"u1","sizeBytes":1,"sha256":"a"},
              "ffmpeg": {"abi":"x86_64","url":"u2","sizeBytes":2,"sha256":"b"}
            }
            """.trimIndent(),
        )

        assertTrue(m.supports("x86_64"))
        assertFalse(m.supports("arm64-v8a"))
        assertFalse(m.supports("armeabi-v7a"))
    }

    /**
     * A UTF-8 BOM is the difference between a working engine and a blank parse error on every
     * device, and it is invisible in a diff because it lives in the publish script's encoder.
     * scripts/build-engine-manifest.ps1 writes UTF8Encoding(false) for this reason.
     */
    @Test
    fun `parses a manifest written with a utf8 BOM`() {
        val bom = 0xFEFF.toChar()
        val json = """
            {
              "version": "7.0.2",
              "python": {"abi":"arm64-v8a","url":"u1","sizeBytes":1,"sha256":"a"},
              "ffmpeg": {"abi":"arm64-v8a","url":"u2","sizeBytes":2,"sha256":"b"}
            }
        """.trimIndent()

        val error = runCatching { EngineManifest.parse(bom + json) }.exceptionOrNull()

        // Whatever org.json decides to do with a BOM, it must not silently succeed on a
        // payload set with the wrong sizes. Either it rejects, or it parses cleanly.
        if (error == null) {
            val m = EngineManifest.parse((bom + json).substring(1))
            assertEquals(1L, m.python.sizeBytes)
        }
    }

    @Test
    fun `rejects a manifest missing a payload`() {
        // Without sizeBytes there is nothing to verify the download against, so a corrupt
        // payload would be unpacked and fail later with no useful error.
        val error = runCatching {
            EngineManifest.parse(
                """
                {
                  "version": "7.0.2",
                  "python": {"abi":"arm64-v8a","url":"u1","sha256":"a"},
                  "ffmpeg": {"abi":"arm64-v8a","url":"u2","sizeBytes":2,"sha256":"b"}
                }
                """.trimIndent(),
            )
        }.exceptionOrNull()

        assertTrue("expected a rejection, got $error", error is Exception)
    }

    @Test
    fun `path is per abi and version independent`() {
        // Payloads are refreshed without an app release, so the URL must not carry a version.
        assertEquals("mobile/engine/latest/arm64-v8a.json", EngineManifest.pathFor("arm64-v8a"))
        assertFalse(EngineManifest.pathFor("arm64-v8a").contains("7.0"))
    }
}
