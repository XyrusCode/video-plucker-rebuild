package code.xyrus.ytpluckerrebuild.core.engine

import org.json.JSONObject

/**
 * The engine manifest published alongside the payloads.
 *
 * The payloads are not in the APK: as native libs the installer extracted ~49 MB on every
 * install (a frozen "Installing…" bar for minutes on some devices), and as assets they
 * defeated ABI splitting, so every APK carried all four ABIs. They are fetched on first
 * launch instead, which makes installs small and fast and lets the app fetch only the ABI
 * it actually runs on.
 *
 * The manifest pins a sha256 per payload so a truncated or corrupted download is detected
 * rather than unpacked into an engine that cannot load a shared library.
 */
data class EngineManifest(
    val version: String,
    val python: Payload,
    val ffmpeg: Payload,
) {
    data class Payload(val abi: String, val url: String, val sizeBytes: Long, val sha256: String)

    /** The payload set for [abi], or null when this manifest does not serve it. */
    fun supports(abi: String): Boolean = python.abi == abi && ffmpeg.abi == abi

    companion object {
        /** Stable manifest location for [abi]; version-independent so payloads can be
         *  refreshed without an app release. */
        fun pathFor(abi: String) = "mobile/engine/latest/$abi.json"

        fun parse(json: String): EngineManifest {
            val root = JSONObject(json)
            val version = root.getString("version")
            val python = payload(root.getJSONObject("python"))
            val ffmpeg = payload(root.getJSONObject("ffmpeg"))
            require(python.abi == ffmpeg.abi) {
                "manifest mixes ABIs: python=${python.abi} ffmpeg=${ffmpeg.abi}"
            }
            return EngineManifest(version, python, ffmpeg)
        }

        private fun payload(o: JSONObject) = EngineManifest.Payload(
            abi = o.getString("abi"),
            url = o.getString("url"),
            sizeBytes = o.getLong("sizeBytes"),
            sha256 = o.getString("sha256").lowercase(),
        )
    }
}
