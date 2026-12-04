---
name: android-gradle
description: Use for Video Plucker Rebuild Android Gradle Kotlin DSL, the version catalog, module graph, SDK/toolchains, dependencies, build types and CI build commands.
---

# Android Gradle

The Gradle build lives in `android/`; `rootProject.name` is `VideoPluckerRebuild` and the app
package is `code.xyrus.ytpluckerrebuild`. Modules are plain Android application/library modules —
no Kotlin Multiplatform targets, no Compose Multiplatform resources, no iOS framework and no
`:benchmark` module.

## Module shapes

- `:app` is the only `com.android.application` module; `:core:*` and `:feature:*` are
  `com.android.library` modules. `:core:testing` holds JVM test helpers.
- Code lives in `src/main/kotlin`; JVM tests in `src/test/kotlin` and instrumented tests in
  `src/androidTest/kotlin`. Do not reintroduce `commonMain`, `androidMain`, `iosMain` or
  `androidHostTest` source sets.
- Compose resources are normal Android `res/` resources. Keep the namespace and application ID
  declared in each module's build file.
- The version name/code come from the repository's `version.txt`. Do not change version numbering
  during the rebuild.

## Rules

- Kotlin DSL and `android/gradle/libs.versions.toml` only; no buildSrc or convention plugins.
- Inspect the catalog, the target build file and a similar module before adding dependencies.
- Do not bump a major dependency, SDK, Kotlin, AGP or Gradle version during unrelated work.
- Keep Android framework and engine details out of `core:domain` and feature modules.

## Module graph

```text
app -> feature:settings -> core:{ui,mvi,domain}
app -> core:data -> core:domain
```

Features depend only on `core:ui`, `core:mvi` and `core:domain`; never on `:app`, other features
or `core:data`.

## Verification

CI is the build authority; do not run Gradle on the development machine. From `android/`, CI runs:

```bash
./gradlew spotlessCheck
./gradlew testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Release builds and signing are handled by `.github/workflows/release.yml`; never commit a keystore.