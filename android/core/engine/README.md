# youtubedl-android (vendored, patched)

This is **youtubedl-android 0.18.1** (yt-dlp + python + ffmpeg engine) vendored from
[yausername/youtubedl-android](https://github.com/yausername/youtubedl-android)
(tag `0.18.1`, GPL-3.0 — see `LICENSE`). It replaces the Maven AAR dependency so the app
can unzip the engine payload at **first launch with a visible progress bar** instead of
at install time with zero feedback.

## Why vendored

Upstream hardcodes `applicationInfo.nativeLibraryDir` for its binaries, and Android's
SELinux only lets an app `execve` ELFs from that dir (exec from app data is denied).
So the loader stubs (`libpython.so`, `libffmpeg.so`, `libqjs.so`, `libffprobe.so`) MUST
ship as native libs with legacy packaging (`extractNativeLibs=true`). The original
problem was that Android then **decompressed** the ~51 MB payload at every install — the
frozen "Installing…" bar. The fix: the APK stores every `.so` **uncompressed**
(`androidResources.noCompress += "so"` in `app/build.gradle.kts`), so install extraction
is a fast ~50 MB copy, and the payload zips are unzipped once at first launch with
progress.

The payloads must stay in `jniLibs`, not `assets`. `splits { abi }` filters `lib/<abi>/`
per split but never `assets/`, so keeping them in assets put all four ABIs (~186 MB) into
every split APK and the size grew from ~81 MB to ~218 MB per APK. It also made them
unreadable through `ZipFile`, which is the only reader that can see their symlinks (see the
`ZipUtils.kt` patch note below).

## Payloads are not in the APK

Only the loader stubs (`libpython.so`, `libffmpeg.so`, `libqjs.so`, `libffprobe.so`, ~1.4 MB
total) ship as native libs. The heavy payloads (~49 MB per ABI) are **not in the APK at all**;
the app downloads only its own ABI on first launch and passes the files to `init`.

Both in-APK layouts were tried and both fail:

| layout | what breaks |
|---|---|
| `jniLibs/<abi>/` (6.5.1) | the installer extracts ~49 MB on every install: a frozen "Installing…" bar, for minutes on some devices |
| `assets/` (6.5.3) | `splits { abi }` filters `lib/<abi>/` but never `assets/`, so all four ABIs (~186 MB) land in every APK, **and** the sequential zip reader drops every symlink (see below) |

7.0.1 shipped `jniLibs` and got install times back to minutes. 7.0.2 fetches instead: install
drops to ~20 MB, and the payload is read as a plain file, which is all it ever needed to be.
The stubs stay native because they are `execve`d and SELinux only permits exec from
`nativeLibraryDir`.

The payloads are not committed (139 MB). `scripts/build-engine-manifest.ps1` restores them
from the last commit that had them under `jniLibs/` and publishes them to R2.

## Patches vs upstream 0.18.1

- `YoutubeDL.kt`
  - `init(context, pythonPayload, ffmpegPayload, onProgress)`: the payloads are passed in
    rather than resolved from the APK (see above). Reports 0..1 progress for this module's
    share (python unzip + yt-dlp write); callbacks fire only while real work happens, so warm
    launches are silent.
  - `initPython` / `init_ytdlp` gained optional progress callbacks (default null).
  - `binDir` still resolves to `nativeLibraryDir` (unchanged from upstream — required
    for exec). The heavy `libpython.zip.so` / `libffmpeg.zip.so` payloads are unzipped
    from there into app data once, guarded by `PayloadMarker` rather than by the old
    "directory exists and the recorded size matches" check.
- `FFmpeg.kt`
  - New `init(context, onProgress)` overload reporting the ffmpeg unzip (0..1).
- `PayloadMarker.kt` (new)
  - Writes a `.extracted` marker into the unpacked payload only after a fully successful
    unpack, and treats a missing or stale marker as "re-extract". The previous guard could
    not tell a good unpack from a partial one (process killed mid-unpack) or from a
    complete-but-corrupt one (see the symlink note below), which is why devices carrying the
    6.5.3–7.0.0 extraction never re-extracted: the payload's byte length did not change when
    the payloads moved from `jniLibs` to `assets`.
- `ZipUtils.kt`
  - `unzip(file, dir, onProgress, symlink)` reports extraction progress by uncompressed
    bytes. Extracted files get the exec bit set (harmless for data, needed if any payload
    file is ever exec'd).
  - **The `unzip(InputStream, …)` overloads are removed.** 6.5.3 moved the payloads to
    `assets/` and added them to make installs fast. Unix permissions live in a zip's
    central directory, which a sequential reader (`ZipArchiveInputStream`) never reaches, so
    it reported all 1007 python entries as plain files and dropped all 49 symlinks (55 in
    ffmpeg). Each dropped link was written as a regular file containing its own target text,
    leaving a 13-byte `usr/lib/libz.so.1` reading `libz.so.1.3.1`, and every download died
    with `dlopen failed: "..." is too small to be an ELF executable: only found 13 bytes`.
    It cannot be patched into correctness, so it is gone and a compile error now stands in
    for silent corruption. Extraction must go through the random-access `ZipFile` path.
  - Symlinks are created through the injectable `Symlink` seam so
    `PayloadExtractionTest` can assert on them; `android.system.Os` throws on the JVM
    unit-test classpath.
- `YoutubeDL.kt` — process teardown
  - Process teardown no longer shells out to `pstree`. Two problems: the caller's id string was
    being passed where `pstree` expects a numeric PID, and `pstree` is not in Android's toybox at
    all, so the command could never have worked. `destroyProcessById` now reads `/proc` directly and
    signals the tree with `Os.kill`.
  - Android's `java.lang.Process` exposes no pid accessor, so the launched engine's pid is captured
    at spawn time by finding our newest direct child, and recorded per job id. Per job id matters
    because downloads run concurrently and killing "our children" generically would take sibling
    jobs down with it. Spawn and capture are serialized so two simultaneous launches cannot both
    record the same pid.
  - `destroyProcessById` always removes the `idProcessMap` entry, even when the process has already
    exited. A stale entry made the next `execute()` with the same id fail with "Process ID already
    exists", so resuming right after pausing never relaunched.

Runtime behavior (unzip-into-packages, `LD_LIBRARY_PATH`, `--ffmpeg-location`,
`updateYoutubeDL`, quickjs) is otherwise identical to upstream.

## Layout

- `src/main/java/com/yausername/youtubedl_android/` — library module sources
- `src/main/java/com/yausername/youtubedl_common/` — common module (prefs, zip utils)
- `src/main/java/com/yausername/ffmpeg/` — ffmpeg module sources
- `src/main/jniLibs/<abi>/` — loader stubs only, 3 ABIs (arm64-v8a, armeabi-v7a, x86_64).
  x86 was dropped: `splits.abi` never built it, so it was dead weight in every APK.
- `src/main/res/raw/ytdlp` — bundled yt-dlp (ytdlp-lazy) script
- `src/test/` — `PayloadExtractionTest` unpacks the published payloads and pins their
  symlinks. Skips when `engine-payloads/` is absent, which is the normal case in a plain
  clone; `release.yml` restores them first so the release path always checks.

The app maps `YoutubeDL.init` progress to ~0..0.30 and `FFmpeg.init` to 0.30..1.0 of
the whole first-launch prep (byte-weighted by unzip size; see `YtPluckerApp`).

## Updating

To bump the engine: re-vendor from a newer upstream tag, re-apply the patches above,
and bump the app version (payload sizes change → the `.extracted` marker no longer matches
and the unzip re-runs).