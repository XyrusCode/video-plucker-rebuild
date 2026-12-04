---
name: video-ffmpeg
description: Use when working on ffmpeg behaviour in Video Plucker Rebuild (package code.xyrus.ytpluckerrebuild) — video+audio merging, --merge-output-format, audio extraction to mp3/m4a, image posts, ffmpeg availability/location, ffmpeg or merge failures, missing binary, storage paths. Triggers include ffmpeg, ffprobe, merge, mux, transcode, merge-output-format, audio extraction, -x, postprocessing, codec, mp4/mkv, "ffmpeg not found", "postprocessing error".
---

# ffmpeg — Video Plucker Rebuild

## Honest scope: what ffmpeg actually does here

The app has **no ffmpeg code of its own**. There is no `FFmpeg.execute(...)` call, no
`--postprocessor-args`, no `-vf`, no transcode step. ffmpeg is invoked **only by yt-dlp**, as a
grandchild process, for exactly three things:

1. Merging a separate video stream + audio stream into one file (`--merge-output-format`).
2. Extracting/normalising audio (`-x --audio-format mp3|m4a`).
3. Whatever yt-dlp does internally for an image post (`bestimage` + `--merge-output-format jpg`).

Export to the gallery (`MediaExporter`) is a **byte copy into MediaStore** — no remux, no
re-encode, no ffmpeg. If a request is "make the exported file smaller / change its codec", that
is a new feature, not an existing code path.

## How the app gets ffmpeg

ffmpeg ships **inside the vendored `youtubedl-android` ffmpeg module**, not as a separate
dependency:

- The exec'd binary is `nativeLibraryDir/libffmpeg.so` (~235–335 KB per ABI). It must live in
  `nativeLibraryDir` because SELinux only permits `execve` from there.
- Its shared libraries and codecs come from the per-ABI payload unzipped to
  `noBackupFilesDir/youtubedl-android/packages/ffmpeg`, which is on `LD_LIBRARY_PATH`
  (`…/packages/ffmpeg/usr/lib`).
- `FFmpeg.init(ffmpegPayload, FFmpeg.packageDir(baseDir), onProgress)` unzips that payload once,
  guarded by `PayloadMarker` (payload length doubles as the version marker).
- `YoutubeDL.executeImpl` adds `--ffmpeg-location <nativeLibraryDir>/libffmpeg.so` to **every**
  request. Never pass `--ffmpeg-location` yourself; a second value breaks discovery.
- `libffprobe.so` ships alongside it. The app does not call ffprobe directly — any use is
  inside yt-dlp. Direct ffprobe usage is UNVERIFIED.

The payload is downloaded per ABI at first launch (`EngineFetcher`), sha256-verified, and is
**not** in the APK. See the `video-ytdlp` skill, `references/engine-payloads.md`.

## Merge rules the app encodes

`DownloadManager.applyFormat`:

| Quality | ffmpeg-relevant flags |
|---|---|
| `best` | `-f bv*+ba/b` + `--merge-output-format mp4` |
| `2160/1440/1080/720/480` | `-f bv*[height<=h]+ba/b[height<=h]/b` + `--merge-output-format mp4` |
| `image` | `-f bestimage/best` + `--merge-output-format jpg` |
| `mp3` | `-f ba/b` + `-x --audio-format mp3 --audio-quality 0` |
| `m4a` | `-f ba[ext=m4a]/ba/b` + `-x --audio-format m4a` |

Notes that matter when debugging:

- `--merge-output-format mp4` is a **preference, not a guarantee**. yt-dlp falls back to mkv
  when the chosen streams cannot be muxed into mp4 (e.g. VP9/Opus + AAC). Users will see
  `.mkv` in the gallery; that is upstream yt-dlp behaviour, not a bug in this app.
- `bv*+ba` forces a merge (and therefore ffmpeg). If ffmpeg is missing, these qualities fail
  while progressive single-file formats would have worked. That is the first thing to check on
  a "best quality always fails" report.
- `--merge-output-format jpg` on a single-image post is effectively a no-op in yt-dlp; it is
  set for consistency. Do not build logic that assumes a conversion happened.
- There is no `--embed-thumbnail`, `--embed-subs`, `--write-subs`, `--write-auto-subs`,
  `--sub-langs`, `--add-metadata`, `--embed-metadata`, or SponsorBlock flag anywhere in app
  source. Thumbnail/subtitle embedding and metadata rewriting are **not implemented**; adding
  them means adding a postprocessor flag, and they cost a second ffmpeg pass.

## Storage paths that cause "merge failed"

yt-dlp writes to the staging dir, then `MediaExporter` copies into MediaStore:

- Staging: `noBackupFilesDir/ytwork/`, files named `__job-<jobId>--<title> [<id>].<ext>`.
  Merge intermediates are `<name>.f<formatId>.<ext>` and are filtered out of export.
- Public: `Movies/Video Plucker/<Platform>/` for video, `Pictures/...` for images,
  `Music/...` for audio (`MediaStore.RELATIVE_PATH` on API 29+; direct write +
  `MediaScannerConnection` below that, which needs `WRITE_EXTERNAL_STORAGE`).
- `TMPDIR` for the engine is `cacheDir` — a full cache partition fails merges even when the
  final destination has room.
- A merge needs roughly **2× the final size** free in `noBackupFilesDir` (both streams plus the
  muxed output). `ENOSPC` surfaces as a yt-dlp postprocessing error, not a storage error.

## Error patterns

| Symptom | Meaning | Fix |
|---|---|---|
| `Postprocessing: ... error` / exit 1 with `ffmpeg` in stderr | yt-dlp's ffmpeg pass failed | read the full stderr (Report action / Sentry); usually disk space, a corrupt stream, or a missing codec |
| `ffmpeg-location ... does not exist` / `ffmpeg not found` | payload missing or `FFmpeg.init` never ran | engine prep failed; check `EngineFetcher` + `FFmpeg.init`, not the download code |
| `failed to initialize` from `FFmpeg.init` | unzip failed (corrupt/truncated payload) | payload is sha256-verified on download, so re-fetch; check manifest size |
| `dlopen failed: ... too small to be an ELF executable: only found 13 bytes` | a symlink was written as a text file during unzip | extraction must use the random-access `ZipFile` path; never a streaming reader |
| merged file is `.mkv` though mp4 was requested | streams not mp4-compatible | expected yt-dlp fallback; not an app bug |
| audio-only download has video | wrong quality mapping | check `applyFormat`: MP3/M4A must keep `-x` |
| export returns null / file missing from gallery | `MediaStore` insert or copy failed, pending row rolled back | check free space, `RELATIVE_PATH`, and `IS_PENDING` clearing |

Exit codes: `YoutubeDL.execute` throws `YoutubeDLException(stderr)` when the **yt-dlp** exit code
is > 0. ffmpeg's own exit code is never surfaced separately — it is folded into yt-dlp's stderr
text. Do not add a parser that expects a bare numeric ffmpeg code.

Detailed table and verification commands: `references/errors.md`.
Merge/codec matrix and the absent postprocessors: `references/merge-and-codecs.md`.

## Debug checklist

1. Is the engine ready? (`YtPluckerApp.engineState == Ready`) — if not, ffmpeg is absent.
2. Does `noBackupFilesDir/youtubedl-android/packages/ffmpeg/usr/lib` exist and contain
   `libavformat.so*` symlinks?
3. Does `logcat` show the `--ffmpeg-location` value? It must be `<nativeLibraryDir>/libffmpeg.so`.
4. Is the failure specific to `best`/height qualities? That implicates merge, not the site.
5. Reproduce with the same URL at `480` (still merges) and at `mp3` (audio extraction) to
   separate "merge broken" from "everything broken".
