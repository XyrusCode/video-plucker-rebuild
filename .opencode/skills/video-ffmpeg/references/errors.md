# ffmpeg-side errors, exit codes and storage

## How errors reach you

`YoutubeDL.executeImpl` collects stdout and stderr, waits for the process, and if the exit code
is > 0 throws `YoutubeDLException(err)` (unless `--dump-json` + `--ignore-errors`). The stderr
goes through `withoutAdvisoryWarnings()`, which strips the "older than 90 days" advisory lines
and substitutes `"yt-dlp failed"` if nothing is left.

**ffmpeg's exit code is never surfaced separately.** yt-dlp runs ffmpeg as a grandchild, wraps
its failure into its own stderr, and exits 1. Do not write code that parses a bare numeric
ffmpeg code — it does not exist in this pipeline.

Cancellation is different: `destroyProcessById` SIGKILLs the process tree (yt-dlp + ffmpeg +
descendants) by walking `/proc/<pid>/stat`. If the registry entry was removed first, the throw
becomes `CanceledException`, not a failure.

## Symptom table

| stderr fragment | Meaning | Where to look |
|---|---|---|
| `Postprocessing: … error` | yt-dlp's ffmpeg pass failed | disk space, corrupt input stream, unsupported codec pair |
| `ffmpeg-location … does not exist` | path passed to `--ffmpeg-location` is missing | `nativeLibraryDir/libffmpeg.so` absent → APK/stub problem |
| `ffmpeg not found` / `You have requested merging of multiple formats but ffmpeg is not installed` | engine not ready | `EngineState`, `FFmpeg.init` |
| `failed to initialize` (from `FFmpeg.init`) | payload unzip threw | payload truncated/corrupt; it is sha256-checked at download, so re-fetch |
| `too small to be an ELF executable: only found 13 bytes` | symlink written as text during unzip | extraction must use random-access `ZipFile`; a streaming reader drops symlinks |
| `No space left on device` / `ENOSPC` | staging or TMPDIR full | free `noBackupFilesDir`; merge needs ~2× final size |
| `Conversion failed!` | ffmpeg rejected the stream | usually a truncated input; retry, then check the source |
| `Unable to open … .part` | leftover partial from a killed run | `--continue` should resume; a corrupt part must be deleted |
| `Permission denied` on exec | stub not in `nativeLibraryDir` | packaging regression (`extractNativeLibs` / `noCompress`) |

## Storage math

- Staging: `noBackupFilesDir/ytwork/` — shared flat dir, job files prefixed `__job-<id>--`.
- Engine `TMPDIR` = `cacheDir`.
- A merge holds: video stream + audio stream + muxed output ≈ **2× final size** before the
  intermediates are cleaned. `exportProduced` filters `.part`, `.ytdl`, `.tmp`, and
  `.f<digits>.` intermediates.
- A paused job keeps its partial on purpose (`--continue` resumes it); cancelling deletes it.
- `sweepOrphanWorkDirs` deletes staging files no `ActiveJobStore` record claims — these can be
  hundreds of MB each after a crash.

## Export failures (not ffmpeg, but they look like "the download vanished")

- API 29+: `MediaStore` insert + `IS_PENDING=1` → copy → `IS_PENDING=0`. On any exception the
  pending row is deleted and `export()` returns null; the staging file is then **kept** (the
  service only deletes after a successful export), so a retry can still find it.
- API ≤ 28: direct write to `Environment.getExternalStoragePublicDirectory(...)` requires
  `WRITE_EXTERNAL_STORAGE`; `mkdirs()` failure returns null.
- Sub-folder is `<Movies|Pictures|Music>/Video Plucker/<Platform>/` where `<Platform>` is
  `name.substringBefore("/")` sanitised to alphanumerics, dash, underscore, space (so
  "X / Twitter" → "X"), falling back to "Other".

## Debug commands

```bash
adb logcat -s DownloadService EngineFetcher YoutubeDL FFmpeg
adb shell run-as code.xyrus.ytpluckerrebuild ls -l files/../no_backup/engine
adb shell run-as code.xyrus.ytpluckerrebuild ls -l no_backup/youtubedl-android/packages/ffmpeg/usr/lib | head
adb shell run-as code.xyrus.ytpluckerrebuild ls -l no_backup/ytwork
adb shell df -h /data
```

The `ffmpeg/usr/lib` listing must show `libavformat.so`, `libavcodec.so`, etc. **as symlinks**.
If they are tiny regular files containing a filename, the payload was extracted by a streaming
reader and every ffmpeg run will fail with the "13 bytes" dlopen error.
