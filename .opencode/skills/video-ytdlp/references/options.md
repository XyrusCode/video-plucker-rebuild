# Options and on-disk layout

Source of truth: `core/engine/src/main/java/code/xyrus/ytpluckerrebuild/core/engine/EngineManager.kt` and
`domain/model/Models.kt` (`Quality`). Package is `code.xyrus.ytpluckerrebuild`.

## Call paths

### `download(...)` — normal video/audio/playlist-less download

Arguments, in the order the app adds them:

```
-o "$destDir/$namePrefix%(title)s [%(id)s].%(ext)s"
--no-playlist
--no-mtime
--newline
--no-config
--no-update
--trim-filenames 120
--continue
--download-archive <archivePath>        # only when a path is passed
--retries 10
--extractor-retries 3
--file-access-retries 3
--socket-timeout 30
--retry-sleep http:exp=1:20
--retry-sleep extractor:exp=1:10
--concurrent-fragments 4
--buffer-size 16K
--http-chunk-size 10M
--cookies <path>                        # only when CookieResolver returned one
--extractor-retries 5                   # TikTok only, later flag wins
--extractor-args "tiktok:app_info=musical_ly[;media_type=image]"
<format flags from applyFormat>
```

Why each non-obvious one exists:

- `--no-update`: the app self-updates at startup; also silences the 90-day advisory on stderr.
- `--trim-filenames 120`: emoji/Thai titles exceed the filesystem byte limit even after
  yt-dlp's own sanitising.
- `--retry-sleep`: exponential backoff instead of burning ten retries in two seconds while the
  interface is still down.
- `--buffer-size 16K` + `--http-chunk-size 10M`: tuned for mobile memory / throughput.
- `--no-cache-dir`: injected by the wrapper, not the app.

Deliberate omission: **no `--fragment-retries`**. It only governs DASH/HLS fragment fetches,
not the progressive HTTP transfers YouTube / X / TikTok mostly serve.

### `downloadStream(...)` — pre-resolved CDN URL (anime)

Keeps `--no-config`, `--no-update`, `--trim-filenames 120`, `--continue`, the retry/timeout
flags, `--retry-sleep http:exp=1:20`, `--concurrent-fragments`, `--buffer-size`,
`--http-chunk-size`. It does **not** set `--download-archive`, `--cookies`, or
`--retry-sleep extractor:…`. Adds:

```
-o "$destDir/$namePrefix<safeOutputName(outName)>.%(ext)s"
--referer <referer>                     # when supplied
--add-header "K: V"                     # one per header
```

### `probe(...)` — analyze/metadata

`YoutubeDL.getInfo(request)` adds `--dump-json` itself. The app only adds `--cookies <path>`
when cookies resolve. Returns `VideoInfo` mapped to `VideoMeta` (title, thumbnail, duration,
uploader, `extractorKey`/`extractor`, available heights, id).

## Quality enum → flags

| id | label | `-f` | extra |
|---|---|---|---|
| `best` | Best available | `bv*+ba/b` | `--merge-output-format mp4` |
| `2160` | 2160p (4K) | `bv*[height<=2160]+ba/b[height<=2160]/b` | `--merge-output-format mp4` |
| `1440` | 1440p | `bv*[height<=1440]+ba/b[height<=1440]/b` | `--merge-output-format mp4` |
| `1080` | 1080p | `bv*[height<=1080]+ba/b[height<=1080]/b` | `--merge-output-format mp4` |
| `720` | 720p | `bv*[height<=720]+ba/b[height<=720]/b` | `--merge-output-format mp4` |
| `480` | 480p | `bv*[height<=480]+ba/b[height<=480]/b` | `--merge-output-format mp4` |
| `image` | Image (photo/slideshow) | `bestimage/best` | `--merge-output-format jpg` |
| `mp3` | Audio only — MP3 | `ba/b` | `-x --audio-format mp3 --audio-quality 0` |
| `m4a` | Audio only — M4A | `ba[ext=m4a]/ba/b` | `-x --audio-format m4a` |

`Quality.DEFAULT = P480`. `Quality.fromId()` falls back to `P480` for unknown ids.
`isAudio` = MP3 or M4A; `isImage` = IMAGE.

The `/b` tail is load-bearing: without it a source whose only stream is above the cap (a short
X clip at 1080 when the user picked 480) fails with "requested format is not available".

## TikTok URL normalisation

`normalizeForEngine(url)` in `domain/model/Platforms.kt`:

1. `^(https?://)(m\.|www\.)?tiktok\.com/` → `$1www.tiktok.com/` (case-insensitive).
2. `^(https?://[\w.]*tiktok\.com/@[\w.-]+/video/\d+)\?.*$` → keep group 1 (strip query).
3. Same for `/photo/\d+`.

Short hosts (`vm.`, `vt.`, `t/`) are untouched. `isTikTokPhotoUrl` matches
`tiktok\.com/@[\w.-]+/photo/\d+`.

`TIKTOK_PHOTO_MSG` = "TikTok photo/slideshow posts require Image quality — switch to Image and
try again."

## Cookies

`CookieResolver`:

- Imported file: `prefs.getCookieFilePath(platform.cookieKey)`, fallback to
  `getCookieFileOriginalName` in the same parent dir when the stored path is gone.
- WebView: raw `CookieManager` string → Netscape text at `cacheDir/cookies/<jobId>.txt`,
  `isTemp = true`.
- Netscape line format: `.<bareDomain>\tTRUE\t/\tTRUE\t<expiry>\t<name>\t<value>`.
- Expiry = now + 365 days.

Platform cookie keys come from `SUPPORTED_PLATFORMS[].extractorKeys.first()`: youtube, twitter,
tiktok, instagram, facebook, reddit, vk.

## On-disk layout

| Path | Contents |
|---|---|
| `noBackupFilesDir/engine/<abi>-python.zip` | downloaded Python payload |
| `noBackupFilesDir/engine/<abi>-ffmpeg.zip` | downloaded ffmpeg payload |
| `noBackupFilesDir/youtubedl-android/packages/python` | unpacked Python runtime |
| `noBackupFilesDir/youtubedl-android/packages/ffmpeg` | unpacked ffmpeg + libav* |
| `noBackupFilesDir/youtubedl-android/yt-dlp/yt-dlp` | yt-dlp script (replaced by self-update) |
| `nativeLibraryDir/lib{python,ffmpeg,ffprobe,qjs}.so` | exec'd loader stubs |
| `noBackupFilesDir/ytwork/` | one flat staging dir, `__job-<jobId>--*` |
| `noBackupFilesDir/ytwork/archive-<jobId>.txt` | `--download-archive` file per job |
| `cacheDir/cookies/<jobId>.txt` | temp Netscape cookies |
| `cacheDir` | engine `TMPDIR` |
