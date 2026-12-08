# Video Plucker Rebuild

Video Plucker Rebuild is a Kotlin Android video downloader (yt-dlp engine) built on the OpenCode Mobile chassis (MIT).

## Features

- **Pluck**: paste a URL to fetch video metadata, pick a format, and download a single video or queue multiple downloads.
- **Cookies**: per-platform cookie management via in-app browser login or `cookies.txt` import, including custom domains.
- **History**: download history and bookmarks.
- **Browser**: in-app browser for sign-in and page capture.
- **Anime sources**: AnimePahe, AnimeKai, Anikoto, AnimeCube, AnimeHeaven, AnimeXin, HiAnime, HiAnimeFm, and LuciferDonghua (AllAnime is present but greyed out).
- **Settings**: appearance, app lock, updates, backup/restore, walkthrough, terms, and beta flags.
- **Share target**: accepts shared URLs/text from other apps for intake.

## How the engine works

The download engine is the vendored [youtubedl-android](https://github.com/yausername/youtubedl-android) (yt-dlp + Python + ffmpeg) in [`android/core/engine`](android/core/engine). Only small native loader stubs ship in the APK; the per-ABI engine payloads are fetched on first launch from the release CDN and then initialized locally. The engine can also self-update its yt-dlp component from within the app.

## Install

Download APKs from [GitHub Releases](https://github.com/XyrusCode/video-plucker-rebuild/releases).

- `arm64-v8a` — recommended for most modern Android devices.
- `armeabi-v7a` — older 32-bit ARM devices.
- `x86_64` — emulators/x86_64 devices.
- `universal` — fallback that contains all ABIs (larger).

The app includes an in-app update checker (Settings → Updates).

## Build from source

CI is the build authority for this repository: [`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs formatting, unit tests, lint, and the debug build on every pull request.

To build locally (requires a JDK and the Android SDK), open the [`android/`](android/) directory in Android Studio and run the `app` configuration, or from `android/` run:

```bash
./gradlew :app:assembleDebug
```

Release APKs are built by [`.github/workflows/release.yml`](.github/workflows/release.yml) when a `v*` tag is pushed.

## Project layout

| Path | What lives there |
|---|---|
| `android/app` | Android application entry point, navigation, share intake |
| `android/core/engine` | Vendored youtubedl-android engine wrapper and payload management |
| `android/core/ui` | Cobalt & Obsidian design system, theme tokens, shared Compose components |
| `android/core/mvi` | MVI primitives |
| `android/core/domain` | Domain contracts |
| `android/core/data` | Repositories and data sources |
| `android/core/testing` | Test helpers |
| `android/feature/pluck` | Pluck/download flow and queue |
| `android/feature/cookies` | Cookie management and in-app login |
| `android/feature/history` | Download history and bookmarks |
| `android/feature/browser` | In-app browser |
| `android/feature/anime` | Anime source browser/downloads |
| `android/feature/settings` | Settings, updates, backup/restore, walkthrough, terms |
| `docs/design-system.md` | Design-system contract (Oc tokens/components) |

## Contributing and releases

Pull requests follow Conventional Commits and the template; see [CONTRIBUTING.md](CONTRIBUTING.md). Push a `v*` tag on `main` to build and publish release APKs via GitHub Actions.

## License

[MIT](LICENSE) for this repository, except where noted below.

- The vendored engine module at [`android/core/engine`](android/core/engine) is based on [youtubedl-android](https://github.com/yausername/youtubedl-android) and is licensed under [GPL-3.0](android/core/engine/LICENSE).
- Inter and IBM Plex Mono fonts are under the SIL Open Font License; see [NOTICE](NOTICE).
- The project derives from [OpenCode Mobile](https://github.com/beppe2880/opencode-mobile) (MIT) and includes theme colors from the OpenCode terminal app (MIT).
