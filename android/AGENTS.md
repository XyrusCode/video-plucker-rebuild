# Android App Guidance

## Scope

`android/` is the Gradle build of the Android-only app: package `code.xyrus.ytpluckerrebuild`,
root project `VideoPluckerRebuild`. Modules are plain Android application/library modules —
there are no Kotlin Multiplatform targets and no iOS sources. The UI uses Jetpack Compose with
Material 3 and the `Oc*` design system in `:core:ui`; state uses MVI; Koin provides dependency
injection. See the root `AGENTS.md` for the module list and product scope.

## Instruction precedence

1. Explicit task requirements and behavior confirmed in the running app.
2. This `AGENTS.md` and the repository root `AGENTS.md`.
3. Project skills under `.opencode/skills/`.
4. Official vendor guidance compatible with the versions pinned in `android/gradle/libs.versions.toml`.
5. External community guidance as advisory material only.

External guidance must never implicitly change the architecture, upgrade a major dependency,
introduce a new framework, bypass the design system, or bypass repository boundaries.

## Source layout and boundaries

- Code lives in the usual Android source sets: `src/main/kotlin`, `src/test/kotlin`,
  `src/androidTest/kotlin` where applicable. There are no `commonMain`, `androidMain`, `iosMain`
  or `androidHostTest` source sets.
- Keep Android framework and third-party network/engine details out of `core:domain` and feature
  modules. Features depend only on `core:ui`, `core:mvi` and `core:domain`.
- Use repository interfaces from `core:domain`; implementations belong in `core:data`.
- Tests needing JVM tooling live in `src/test`; shared helpers and neutral fixtures live in
  `core:testing`. Never commit real cookies, tokens, private URLs or personal history.

## Compose and MVI

- Each screen has `Event`, immutable `State` and one-shot `Effect` types; the ViewModel extends
  `BaseViewModel<State, Event, Effect>` and exposes one `onEvent`.
- `XxxRoute` resolves the ViewModel with `koinViewModel()`, collects state with
  `collectAsStateWithLifecycle` and effects with `CollectEffect`; `XxxScreen(state, onEvent)` is
  stateless and previewable.
- Use `Oc*` components and `OcTheme`/`MaterialTheme` tokens; no hard-coded colors in features.
  Tokens and components are documented in `docs/design-system.md`.
- Every interactive control has a stable `testTag`; use semantics for behavior and accessibility.
- Use stable keys in lazy lists and preserve existing content during refresh.
- A nested `Scaffold` sets `contentWindowInsets = WindowInsets(0)` when a parent already handles
  system insets; keep IME padding at the lowest container that must move.
- User-visible strings live in Android string resources with an English default; keep all
  supported translations in sync and preserve format arguments and locale-specific plurals.

## Build and verification

**CI is the only build authority on this machine.** Do not run Gradle locally here. CI runs, from
`android/`:

```bash
./gradlew spotlessCheck
./gradlew testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The first command is ktlint via Spotless (`.editorconfig`); `./gradlew spotlessApply` fixes
formatting where a configured toolchain exists. The second command is the module test, lint and
debug build gate. Release builds and signing are handled by `.github/workflows/release.yml` with
the repository's signing secrets; never commit a keystore.

If you are working on a machine with a full Android SDK and JDK, the same commands are the local
checks; the final verdict is always CI. Do not change version numbering during the rebuild.