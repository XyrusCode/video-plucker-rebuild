---
name: video-ytdlp
description: Use when touching the yt-dlp download engine in Video Plucker Rebuild (package code.xyrus.ytpluckerrebuild) — download options, quality/format selection, TikTok extractor args, cookies and login-gated sites, engine payload fetching per ABI, yt-dlp self-update, anime/stream sources, or triaging "download failed", "unsupported URL", "site broken", "extractor broken". Triggers include yt-dlp, engine, format selection, -f, extractor args, site broken, extractor broken, cookies.txt, tiktok photo, engine payload, self-update, AllAnime.
---

# yt-dlp engine — Video Plucker Rebuild

The engine is **youtubedl-android 0.18.1, vendored** at `youtubedl-android/` and patched
(GPL-3.0). It bundles a Python runtime, the yt-dlp script, QuickJS and ffmpeg per ABI. The app
never links yt-dlp as a library: it **spawns a process** and streams progress back.

Package root below is `code.xyrus.ytpluckerrebuild`; paths are written relative to
`android/core/` (engine: `core/engine`, services: `core/data/service/`).

## Invocation contract

```kotlin
// core/engine/src/main/java/code/xyrus/ytpluckerrebuild/core/engine/EngineManager.kt
val request = YoutubeDLRequest(url).apply { addOption("-f", "bv*+ba/b") }
YoutubeDL.execute(request, jobId) { percent, etaSeconds, line -> /* progress */ }
```

- Blocking call: run it on `Dispatchers.IO` from the foreground service. `processId` is the job id
  and the cancel handle (`YoutubeDL.destroyProcessById(jobId)`).
- The wrapper injects on **every** execute — do not add these yourself: `--no-cache-dir` (unless
  you set `--cache-dir`), `--js-runtimes quickjs:<nativeLibraryDir>/libqjs.so`,
  `--ffmpeg-location <nativeLibraryDir>/libffmpeg.so`.
- Command: `<nativeLibraryDir>/libpython.so <noBackupFilesDir>/youtubedl-android/yt-dlp/yt-dlp <args>`
  with `LD_LIBRARY_PATH`, `PYTHONHOME`, `SSL_CERT_FILE`, `HOME`, `TMPDIR`, `PATH` set by the module.
- Non-zero exit throws `YoutubeDLException(stderr)` after stripping yt-dlp's "older than 90 days"
  advisory lines. Only `--dump-json` + `--ignore-errors` tolerates failure.
- Reusing a live `processId` throws `"Process ID already exists"`; the service cancels the id
  before every resume for that reason.

## Options the app sets (DownloadManager.download)

`-o "$destDir/$namePrefix%(title)s [%(id)s].%(ext)s"`, `--no-playlist`, `--no-mtime`,
`--newline`, `--no-config`, `--no-update`, `--trim-filenames 120`, `--continue`,
`--download-archive <path>` (when supplied), `--retries 10`, `--extractor-retries 3`,
`--file-access-retries 3`, `--socket-timeout 30`, `--retry-sleep http:exp=1:20`,
`--retry-sleep extractor:exp=1:10`, `--concurrent-fragments 4`, `--buffer-size 16K`,
`--http-chunk-size 10M`, `--cookies <path>` (when cookies exist).

## Format selection (Quality enum → -f)

| Quality id | `-f` | Extra |
|---|---|---|
| `best` | `bv*+ba/b` | `--merge-output-format mp4` |
| `2160`/`1440`/`1080`/`720`/`480` | `bv*[height<=<h>]+ba/b[height<=<h>]/b` | `--merge-output-format mp4` |
| `image` | `bestimage/best` | `--merge-output-format jpg` |
| `mp3` | `ba/b` | `-x --audio-format mp3 --audio-quality 0` |
| `m4a` | `ba[ext=m4a]/ba/b` | `-x --audio-format m4a` |

Default is `P480`. The trailing `/b` and `/b[height<=h]` fallbacks exist so a low-resolution
source never hard-fails ("requested format is not available"). Keep them when editing.

## TikTok — the one site with special args

In `DownloadManager.download`, when the URL contains `tiktok.com`:

1. `--extractor-retries 5` (overrides the earlier 3 — later flag wins).
2. `--extractor-args "tiktok:app_info=musical_ly"`.
3. For a photo/slideshow URL (`/@user/photo/<id>`, detected by `isTikTokPhotoUrl`):
   `--extractor-args "tiktok:app_info=musical_ly;media_type=image"`.

`app_info` makes the extractor use the mobile API first; the web path needs `curl_cffi`
browser impersonation, which is unavailable on Android, so it 403s. **Older docs
(CLAUDE.md / AGENTS-ECOSYSTEM.md) say `tiktok:web_fallback=true` — that is stale; the code
uses `app_info=musical_ly`.**

Photo posts are **supported** through Image quality, not rejected: `unsupportedContentReason()`
returns null. `TIKTOK_PHOTO_MSG` ("…require Image quality…") is only a user-facing hint for a
short link that hid a photo post, and `retryQuality()` maps a `/photo/` failure to `Quality.IMAGE`.

Before yt-dlp sees it, `normalizeForEngine(url)` rewrites `m.`/`www.`/bare host to
`www.tiktok.com` and strips **all** query params from `/@user/video/<id>` and
`/@user/photo/<id>` (tracking params trigger impersonator/sign-in warnings). Short links
(`vm.`, `vt.`, `t/`) are left alone.

## Cookies and login-gated sites

`CookieResolver.resolveCookies(context, prefs, url, jobId)` is the single resolver for both
analyze and download:

1. Imported `cookies.txt` (`prefs.getCookieFilePath(platform.cookieKey)`), then the original
   filename recorded at import if the stored path vanished.
2. Otherwise WebView-login cookies, written as a **temp Netscape file** at
   `cacheDir/cookies/<jobId>.txt` and deleted by the caller (`isTemp = true`).

Netscape writer: one line per domain in `cookieDomain + cookieDomains`, expiry now + 365 days.
Platforms: YouTube, X/Twitter (x.com, twitter.com, mobile.twitter.com), TikTok, Instagram,
Facebook, Reddit, VK (vk.com, vk.ru, vkvideo.ru). YouTube is the one platform where WebView
login cannot work — `SAPISID` is HttpOnly, so only an imported cookies.txt authenticates it
(`webLoginSuffices = false`).

**Verified gap:** custom sites (`AppPreferences.addCustomPlatform(domain)`) get cookie storage
and UI, but `CookieResolver` keys off `platformForVideoUrl(url)`, which only matches the seven
built-in URL patterns. A custom domain's cookie file is therefore not attached by the download
path. Fix that resolver rather than adding a second cookie path.

## Engine lifecycle

```
EngineFetcher.ensurePayloads()  -> <abi>-python.zip + <abi>-ffmpeg.zip
YoutubeDL.init(pythonZip, ffmpegZip) -> unzip python, write yt-dlp
FFmpeg.init(ffmpegZip)               -> unzip ffmpeg
YoutubeDL.updateYoutubeDL(context)   -> best-effort, failures logged only
```

Payloads are **not in the APK**. Only ~1.4 MB of exec'd loader stubs (`libpython.so`,
`libffmpeg.so`, `libqjs.so`, `libffprobe.so`) ship in `jniLibs`; SELinux only allows exec from
`nativeLibraryDir`. See `references/engine-payloads.md`.

Self-update replaces `noBackupFilesDir/youtubedl-android/yt-dlp/yt-dlp` from yt-dlp's GitHub
`releases/latest` (asset literally named `yt-dlp`), records `dlpVersion`/`dlpVersionName` in
SharedPreferences, and restores the bundled binary if the copy fails. `init_ytdlp` also
**always deletes and re-copies** `res/raw/ytdlp`, so an app update ships its bundled version.
**Never pin a yt-dlp version in app code** — self-update is the defence against site breakage.

## Site breakage triage

1. **Reproduce the error string** (logcat / Sentry / Report action) and classify it with the
   app's own predicates: `isNetworkError`, `isStaleEngineError`, `isLoginGateMessage`.
2. **Check upstream first.** Search `yt-dlp/yt-dlp` issues for that extractor and test whether
   the latest release fixes it. Most "site broke" reports are an upstream extractor change.
3. **Try the self-update path before editing anything**: the app already retries once with a
   fresh binary (`JobAction.UPDATE_ENGINE_AND_RETRY`, which does not spend the network retry
   budget). If a fresh binary fixes it, the bug is staleness, not logic.
4. Only then touch `DownloadManager`, and change the smallest thing (one extractor arg or
   format fallback), not the option set wholesale.
Full signature → cause → fix table: `references/triage.md`.

## Anime / streaming sources

`app/.../anime/AnimeRepository.kt` registers ten clients: AnimePahe, Anikoto, HiAnime,
HiAnime (FM), AnimeKai, LuciferDonghua, AnimeHeaven, AnimeCube, AnimeXin, and AllAnime.
AllAnime is labelled **"AllAnime (broken)"** in `AnimeSite`; its client already does AES-256-CTR
source decoding, so do not assume "no decryption exists". Whether the remaining blocker is the
`aaReq` token is UNVERIFIED — no `aaReq` identifier exists in this repo.

Stream downloads go through `DownloadManager.downloadStream`: caller resolves a fresh CDN URL,
passes `--referer` and `--add-header` pairs, and the job is never queued (URLs expire in
minutes) and never recorded with a replayable link.

## References

- `references/options.md` — every flag per call path (incl. deliberate omissions), Quality enum,
  normalize rules, on-disk paths.
- `references/engine-payloads.md` — manifest shape, R2 keys, ABI list, init weights, failure modes.
- `references/triage.md` — error signatures, retry state machine, fixes.
