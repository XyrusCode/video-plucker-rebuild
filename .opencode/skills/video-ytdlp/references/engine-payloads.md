# Engine payloads, ABIs and self-update

## What ships in the APK

Only the loader stubs, under `youtubedl-android/src/main/jniLibs/<abi>/`:

| File | Size (arm64) | Why it ships |
|---|---|---|
| `libpython.so` | 4 KB | exec'd launcher for the Python runtime |
| `libffmpeg.so` | 317 KB | exec'd ffmpeg, links libav* from the payload |
| `libffprobe.so` | 234 KB | exec'd ffprobe (not called by app code) |
| `libqjs.so` | 916 KB | QuickJS, passed as `--js-runtimes quickjs:<path>` |

~1.4 MB total per ABI. They must be native libs because SELinux only allows `execve` from
`nativeLibraryDir`; exec from app data is denied. `extractNativeLibs=true` (legacy packaging)
and `androidResources.noCompress += "so"` are both required — see `app/build.gradle.kts`.

**ABIs: `arm64-v8a`, `armeabi-v7a`, `x86_64`.** `x86` was dropped; `splits.abi` never built it.
`EngineFetcher.KNOWN_ABIS` and `splits { abi { include(...) } }` must stay in sync.

## The two heavy payloads

Per ABI: `<abi>-python.zip` (~14 MB) and `<abi>-ffmpeg.zip` (~36 MB). Not in the APK, not
committed. Published to R2 by `scripts/build-engine-manifest.ps1`, which restores them from the
last git commit that had them under `jniLibs/<abi>/lib{python,ffmpeg}.zip.so`.

R2 keys (bucket `video-plucker-releases`):

```
mobile/engine/<version>/<abi>-python.zip
mobile/engine/<version>/<abi>-ffmpeg.zip
mobile/engine/<version>/<abi>-manifest.json
mobile/engine/latest/<abi>.json          # stable pointer the app reads
```

Public base: `https://releases.xyruscode.com`. `UpdateChecker.BASE_URL` is that host, and
`EngineManifest.pathFor(abi)` is `mobile/engine/latest/<abi>.json`.

## Manifest shape

```json
{
  "version": "<app versionName at publish time>",
  "python": { "abi": "arm64-v8a", "url": "https://…/<abi>-python.zip",
              "sizeBytes": 14680064, "sha256": "<hex>" },
  "ffmpeg": { "abi": "arm64-v8a", "url": "https://…/<abi>-ffmpeg.zip",
              "sizeBytes": 37748736, "sha256": "<hex>" }
}
```

`EngineManifest.parse` **requires** `python.abi == ffmpeg.abi` (throws "manifest mixes ABIs"
otherwise) and `supports(abi)` checks both. One manifest per ABI, so a device can never pick a
payload it cannot run.

## Fetch behaviour (EngineFetcher)

- ABI = first entry of `Build.SUPPORTED_ABIS` that is in `KNOWN_ABIS`; unsupported device throws
  `IOException("Unsupported device ABI: …")`.
- Files land in `noBackupFilesDir/engine/`. "Fresh" is existence + non-empty, so warm launches
  do no network I/O and never parse JSON.
- Downloads write to `<target>.part`, then verify **size and sha256**, then rename. A failed
  attempt deletes the part file.
- `retryTransient`: 3 attempts, 400 ms × attempt backoff. Both requests are idempotent.
- Progress split: python 0–30 %, ffmpeg 30–100 % of the fetch phase.

## Init and progress weights

`YtPluckerApp.launchEnginePrep()`:

```
EngineFetcher.ensurePayloads      FETCH_WEIGHT  = 0.45
YoutubeDL.init                    PYTHON_WEIGHT = 0.20
FFmpeg.init                       FFMPEG_WEIGHT = 0.35
YoutubeDL.updateYoutubeDL          best-effort, failure only logged
```

Inside `YoutubeDL.init`, this module's own 0..1 is python 0.95 / yt-dlp write 0.05.
`FFmpeg.init` reports its own unzip separately. `EngineState` is `Preparing(fraction)` → `Ready`
or `Failed(message)`.

Unpacking is guarded by `PayloadMarker`: the payload's **byte length doubles as the version
marker**, written only after a fully successful unzip. A partial unzip or a changed payload
forces re-extraction. Do not replace this with an "exists" check.

## Failure modes

| Symptom | Cause |
|---|---|
| `engine manifest: HTTP 4xx/5xx` | manifest not published for that ABI/version |
| `payload size mismatch for <abi>` | truncated download (CDN or proxy cut it) |
| `payload checksum mismatch for <abi>` | corrupted payload or wrong manifest |
| `engine manifest has no payload for <abi>` | manifest published for a different ABI |
| `Unsupported device ABI: …` | device ABI not in `KNOWN_ABIS` (e.g. x86 emulator) |
| `Native library directory unavailable` | `applicationInfo.nativeLibraryDir` null — stubs missing |
| `python payload missing at …` / `ffmpeg payload missing at …` | init called before fetch, or files swept |
| `dlopen failed: … only found 13 bytes` | symlinks written as text files by a streaming unzip |
| `Process ID already exists` | stale registry entry; cancel the id before relaunching |

## Self-update

`YoutubeDL.updateYoutubeDL(context, UpdateChannel.STABLE)`:

1. GET `https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest`.
2. Compare `tag_name` with SharedPreferences `dlpVersion`; equal → `ALREADY_UP_TO_DATE`.
3. Find the asset named exactly `yt-dlp` (the zipapp script), download to `cacheDir`.
4. Delete `noBackupFilesDir/youtubedl-android/yt-dlp/`, recreate, copy the new binary.
5. On any exception: delete the dir and call `init_ytdlp` to restore the bundled copy, rethrow.
6. Record `dlpVersion` and `dlpVersionName`.

Channels available: STABLE, NIGHTLY (`yt-dlp-nightly-builds`), MASTER (`yt-dlp-master-builds`).
The app uses STABLE only. `init_ytdlp` always deletes and re-copies `res/raw/ytdlp`, so an app
update always ships its bundled version — which is why pinning in code is pointless.

Callers of the update:

- `YtPluckerApp` at startup, wrapped in `runCatching` (offline must not block the app).
- `DownloadService` on `JobAction.UPDATE_ENGINE_AND_RETRY`, with an "Updating downloader…"
  notification. That path does not consume the network retry budget.
