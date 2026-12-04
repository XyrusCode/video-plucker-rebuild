# Merge, codecs and what is deliberately absent

Source of truth: `EngineManager.applyFormat` (`core/engine/src/main/java/code/xyrus/ytpluckerrebuild/core/engine/EngineManager.kt`).

## The only ffmpeg flags the app sets

```
--merge-output-format mp4     # best + every height quality
--merge-output-format jpg     # image quality
-x --audio-format mp3 --audio-quality 0
-x --audio-format m4a
```

Everything else ffmpeg-related is injected by the wrapper: `--ffmpeg-location
<nativeLibraryDir>/libffmpeg.so` on every execute, and `LD_LIBRARY_PATH` including
`noBackupFilesDir/youtubedl-android/packages/ffmpeg/usr/lib`.

## Container outcome matrix

| Selected quality | Streams | ffmpeg does | Result |
|---|---|---|---|
| `best` | separate `bv*` + `ba` | mux | `.mp4` if both compatible, else `.mkv` |
| `2160…480` | separate `bv*[height<=h]` + `ba` | mux | same |
| any, fallback `/b` hit | single progressive file | nothing | original container (often `.mp4`) |
| `image` | one image | nothing (single file) | `.jpg`/`.webp`/`.png` as served |
| `mp3` | audio only | decode + encode | `.mp3` |
| `m4a` | audio only | remux/encode | `.m4a` |

`--merge-output-format` is a preference. yt-dlp's documented behaviour is to fall back to mkv
when the selected codecs cannot live in mp4 (VP9/Opus, AV1/Opus with an AAC track). Users see
`.mkv`; that is upstream behaviour, not a bug to "fix" by forcing `-f` to mp4-only — doing so
would silently cap quality.

## Why `bv*+ba` matters for diagnosis

`bv*+ba` guarantees two streams, therefore a merge, therefore ffmpeg. A broken/missing ffmpeg
makes **best and all height qualities fail** while a progressive-only site still works at the
same quality. If a report says "every quality fails", check the engine, not the extractor.

Conversely, a single "1080p fails but 720p works" is usually format availability, not ffmpeg.

## Codec/format rules actually encoded

- Video/audio merge target: `mp4` for all video qualities.
- Image: `jpg` declared, but `bestimage/best` normally returns a single already-encoded image,
  so no conversion is expected. Do not rely on the jpg declaration.
- MP3: forced re-encode, quality 0 (best VBR).
- M4A: prefers an existing `m4a` audio stream, else best audio, then `-x` to `m4a`.
- No resolution cap, bitrate cap, CRF, preset, or hardware encoder is set anywhere.
- No `-vf`, `-af`, `-r`, `-b:v`, `-c:v` appears in app source.

## Not implemented (verified absent)

Grep of app source for these returns nothing:

- `--embed-thumbnail`, `--embed-subs`, `--write-subs`, `--write-auto-subs`, `--sub-langs`
- `--add-metadata`, `--embed-metadata`, `--parse-metadata`
- `--postprocessor-args`, `--exec`, `--sponsorblock-*`, `--ppa`
- any direct `FFmpeg.execute` / `ffmpeg -i` invocation

So: no thumbnail art in the file, no subtitles, no metadata rewrite, no SponsorBlock. Adding any
of these means adding a postprocessor flag to `applyFormat`/`download` and accepting a second
ffmpeg pass (time + battery + disk).

## Export path has no ffmpeg

`MediaExporter.export` streams bytes from `noBackupFilesDir/ytwork/` into MediaStore
(`RELATIVE_PATH` on API 29+, direct write + `MediaScannerConnection` below). It selects the
collection by MIME: image → Pictures, audio → Music, everything else → Movies, each under
`Video Plucker/<Platform>/`. No transcode, no remux, no thumbnail generation.

Consequences:

- The gallery file is exactly what yt-dlp produced (including `.mkv`).
- `MediaExporter.mimeOf` guesses from extension with explicit fallbacks for `mkv`
  (`video/x-matroska`), `m4a` (`audio/mp4`), `opus` (`audio/opus`).
- A wrong container shows up as a file in the wrong collection, not as a conversion error.
