# Video Plucker Rebuild

Video Plucker Rebuild — a Kotlin Android video downloader (yt-dlp engine) built on the OpenCode Mobile chassis (MIT). Under active rebuild; see [docs/](docs/).

The OpenCode agent/server features and the iOS app have been stripped. What remains is an
Android-only app being rebuilt around downloading videos, with the surviving `core:ui` design
system, MVI state handling and Koin wiring.

## Build

- **Android Studio**: open the [`android/`](android/) directory and run the `app` configuration.
- **Command line** (on a machine with JDK and the Android SDK): from `android/`, run
  `./gradlew :app:assembleDebug`.

CI is the build authority for this repository: `.github/workflows/ci.yml` runs formatting,
unit tests, lint and the debug build on every PR. The development machine does not build locally.

## Project layout

| Path | What lives there |
|---|---|
| `android/app` | Android application entry point |
| `android/core/{ui,mvi,domain,data,testing}` | Design system, MVI primitives, domain contracts, repositories, test helpers |
| `android/feature/settings` | Settings UI |
| `docs/design-system.md` | The surviving design-system contract |

## Contributing and releases

Pull requests follow Conventional Commits and the template; see
[CONTRIBUTING.md](CONTRIBUTING.md). Releases are handled by release-please and attach a signed
APK: see [.github/workflows/release.yml](.github/workflows/release.yml).

## License

[MIT](LICENSE). Inter and IBM Plex Mono are under the SIL Open Font License; see
[NOTICE](NOTICE). The project derives from OpenCode Mobile (MIT) and includes theme colors from
the OpenCode terminal app (MIT).