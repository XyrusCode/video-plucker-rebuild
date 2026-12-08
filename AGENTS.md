# AGENTS.md — Video Plucker Rebuild

## Scope

Android-only video downloader (yt-dlp engine) built on the OpenCode Mobile chassis (MIT).
The OpenCode agent/server features and the iOS app have been stripped; the app is being rebuilt
as a plain Kotlin Android app. Package: `code.xyrus.ytpluckerrebuild`. The Gradle build lives in
`android/`; all Gradle commands run from that directory.

Read the nearest nested `AGENTS.md` before changing a subsystem. Nested instructions take
precedence over this file. `.opencode/skills/` holds repository-local skills; when a skill
conflicts with the source or a nested instruction, the source wins.

## Repository map

| Path | Responsibility | Instructions |
|---|---|---|
| `android/` | Gradle build: the Android app, core and settings modules, Compose, MVI, Koin | `android/AGENTS.md` |
| `docs/` | Design system, font and license texts | — |
| `.github/` | CI, release, PR title and template checks, issue templates | `CONTRIBUTING.md` |
| `.opencode/skills/` | Repository-local Android and UX skills | `.opencode/skills/AGENTS.md` |

Removed in this rebuild — do not reintroduce: `api/`, `iosApp/`, `shared/`, `android/shared`,
`android/core/api`, `android/core/network`, `android/feature/{chat,connect,sessions,terminal,files}`,
`android/benchmark`, `tools/api-gen`, `tools/ios-widget-strings.*`, `.maestro/`.

## Modules (Android only)

| Module | Responsibility |
|---|---|
| `:app` | Android application entry point; wires Koin and the surviving features. |
| `:core:ui` | `VpTheme` tokens, typography (Hanken Grotesk, IBM Plex Mono), `Vp*` components. See `docs/design-system.md`. |
| `:core:mvi` | `BaseViewModel`, `CollectEffect`, `OptimisticState`. |
| `:core:domain` | UI-facing models and repository contracts. |
| `:core:data` | Repository implementations and local storage. |
| `:core:testing` | JVM test helpers and neutral fixtures. |
| `:feature:settings` | Settings UI. More downloader features are added during the rebuild. |

Dependency direction: `app -> feature:settings -> core:{ui,mvi,domain}` and
`app -> core:data -> core:domain`. Features depend only on `core:ui`, `core:mvi` and `core:domain` —
never on `:app`, other features, `core:data` or platform/network details.

## Workflows

- **CI is the only build authority.** This development machine has no configured Gradle toolchain:
  do not run Gradle builds locally. Push a branch and open a PR; CI runs formatting, unit tests,
  lint and the debug build (`.github/workflows/ci.yml`).
- Commits and PR titles follow Conventional Commits: `type(scope): Description`, see
  `CONTRIBUTING.md`. Allowed scopes: `ui`, `download`, `engine`, `settings`, `data`, `deps`, `release`.
- Releases are tag-triggered: push a `v*` tag on `main` and `.github/workflows/release.yml`
  builds and publishes the per-ABI/universal APKs to the GitHub Release. The app version comes
  from `version.txt` (`-PversionName` overrides it at build time).
- Never put URLs with credentials, cookies, tokens or private download history in issues,
  screenshots, logs or test fixtures.

## Verification

Before declaring work complete, state clearly what CI verified and what remains unverified.
For UI changes, describe the states checked and the evidence used; runtime verification on a
device happens on the CI/device side, not by building locally here.