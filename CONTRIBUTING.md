# Contributing

Thanks for helping! This guide covers the pull-request rules and the checks CI runs. Issues and
pull requests that miss the templates are labeled and closed after 72 hours.

## Before you start

- **Bugs and features**: open an issue from a template first, so the approach is agreed before
  code is written. Small fixes and typos can go straight to a PR.
- **AI tools are welcome**, but you must understand and verify what you submit. Long
  AI-generated descriptions get closed.
- Never put cookies, tokens, private URLs or personal download history in issues, screenshots,
  logs or test fixtures.

## Build and verify

This is an Android-only project. Open `android/` in Android Studio, or, on a machine with the
Android SDK and JDK, run `./gradlew :app:assembleDebug` from `android/`.

CI is the build authority; do not run Gradle on the development machine. For every PR, CI runs:

```bash
cd android
./gradlew spotlessCheck
./gradlew testDebugUnitTest :app:lintDebug :app:assembleDebug
```

`spotlessApply` fixes ktlint formatting where a toolchain is available. The unit-test task applies
to every plain Android module; there are no Kotlin Multiplatform host-test aliases.

## Code conventions

Architecture and rules live in [`AGENTS.md`](AGENTS.md) and
[`android/AGENTS.md`](android/AGENTS.md). In short:

- **Modules**: `app -> feature:settings -> core:{ui,mvi,domain}`;
  `app -> core:data -> core:domain`. Features never depend on `:app`, `core:data` or each other.
- **MVI**: immutable `State`, `Event` and one-shot `Effect`, a `BaseViewModel`, a `Route` that
  wires Koin and a stateless, previewable `Screen`.
- **Design system**: use `Vp*` components and `VpTheme` tokens (Cobalt & Obsidian); no hard-coded colors
  ([`docs/design-system.md`](docs/design-system.md)). Interactive controls need stable `testTag`s.
- **Strings**: Android string resources, English default; keep every supported locale in sync,
  preserving format arguments and plural rules.
- **Formatting**: ktlint through Spotless, configured in `android/.editorconfig`.
- **Tests**: unit tests next to the module; neutral fixtures shared in `core:testing`.

## Commits and pull request titles

Pull requests are squash-merged, so the PR title becomes the commit on `main` and the release
notes. Titles follow [Conventional Commits](https://www.conventionalcommits.org) with a
capitalized subject:

```text
type(scope): Subject starting with a capital letter
```

Types: `feat`, `fix`, `perf`, `refactor`, `docs`, `test`, `build`, `ci`, `style`, `chore`,
`revert`. Optional scopes: `ui`, `download`, `engine`, `settings`, `data`, `deps`, `release`.
Add `!` after the type for breaking changes.

## Pull requests

- Fill in the template: what changed, how you verified it, and screenshots for UI changes
  (light and dark theme).
- Tick Android under "Platforms tested", or "Does not affect the app" for CI/docs/tooling changes.
- Keep each PR to one change; no unrelated edits.
- CI must pass: formatting, unit tests, lint and debug build.
- [CodeRabbit](https://coderabbit.ai) reviews PRs automatically; its comments are suggestions,
  and a maintainer makes the final call.

## Releases

Push a `v*` tag (for example `v1.0.0`) on `main` to build and publish release APKs via
[`.github/workflows/release.yml`](.github/workflows/release.yml). The workflow builds the
per-ABI and universal release APKs, verifies the outputs, creates (or updates) the GitHub
Release, and uploads the APK assets plus SHA-256 checksums. The app version comes from
[`version.txt`](version.txt) (`-PversionName` overrides it at build time).

## Repository automation

| Workflow | What it does |
|---|---|
| `ci.yml` | Formatting, unit tests, lint, debug build |
| `pr-title.yml` | Conventional Commit PR titles |
| `pr-standards.yml`, `issue-standards.yml` | Label and comment on PRs and issues that skip the templates |
| `compliance-close.yml` | Closes them after 72 hours |
| `stale.yml` | Marks and closes inactive issues and PRs |
| `release.yml` | Tag-triggered release build and GitHub Release APK assets |
| `labels.yml` | Syncs labels from `.github/labels.yml` |

Dependabot (`.github/dependabot.yml`) updates Gradle dependencies and GitHub Actions.