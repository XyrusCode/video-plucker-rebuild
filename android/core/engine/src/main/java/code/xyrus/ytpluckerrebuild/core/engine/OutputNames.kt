package code.xyrus.ytpluckerrebuild.core.engine

/**
 * Filesystem-safe output stem for an explicit `-o` template.
 *
 * Anime episode names and saved-tweet titles contain emoji, non-Latin scripts and path
 * characters. Linux limits a filename by bytes, not characters, so a 100-character Thai
 * title can be over 255 bytes and yt-dlp fails with ENAMETOOLONG. Cap at 120 UTF-8 bytes
 * and strip separators and control characters before handing the name to the engine.
 */
fun safeOutputName(raw: String, fallback: String = "Download"): String {
    val cleaned = raw.trim()
        .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
        .replace(Regex("""\s+"""), " ")
        .trim('.', ' ')
    if (cleaned.isEmpty()) return fallback
    var name = cleaned
    while (name.toByteArray(Charsets.UTF_8).size > MAX_OUTPUT_BYTES) {
        name = name.dropLast(1)
    }
    return name.trim().ifEmpty { fallback }
}

private const val MAX_OUTPUT_BYTES = 120
