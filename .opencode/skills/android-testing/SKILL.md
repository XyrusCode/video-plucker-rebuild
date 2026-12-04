---
name: android-testing
description: Use when adding or reviewing Video Plucker Rebuild JVM unit tests in src/test, MVI ViewModel tests, repository fakes, sanitized engine fixtures, coroutine/Flow tests, Compose behavior tests, or test infrastructure.
---

# Android Testing

Use the narrowest deterministic test that proves the behavior. Unit and Compose
tests cover logic and UI contracts; device journeys are verified separately.

## Where Tests Live

- **`src/test/kotlin`** (JVM, JUnit or kotlin.test) is the default for pure logic
  (parsers, formatters, mapping, ViewModels with fakes). Run with
  `./gradlew :<module>:testDebugUnitTest`.
- **`src/androidTest/kotlin`** is for tests that genuinely need an Android runtime.
  Prefer a JVM test when the behavior does not depend on the device.
- Shared helpers and neutral fixtures live in `core:testing`.
- Do not reintroduce `commonTest`, `androidHostTest` or iOS source sets.

Do not add a new framework (Turbine, Robolectric, screenshot testing, mocking
libraries) without a concrete requirement.

## What To Test

- Mapping of engine output to domain models against sanitized fixtures.
- Download state transitions, progress and error mapping.
- ViewModels: State transitions and Effects with fake repositories.
- Do not unit-test Compose layout declarations, Activities or DI registration.

Prefer fakes over mocks. Use `runTest`, virtual time and `advanceUntilIdle`;
never `Thread.sleep` or real delays.

```text
initial State -> onEvent -> fake response or failure -> State transition -> Effect if transient
```

## Fixtures

- Use sanitized fixtures only: no real cookies, tokens, private URLs, personal
  paths or download history.
- Keep fixtures small and version them with the behavior they document.

## Flow And Effects

- Assert ordered emissions when sequence matters.
- Start collecting Effects before triggering the event.

## Compose Behavior Tests

- Test stateless screens from supplied State without the Koin graph.
- Every interactive control keeps a stable `testTag`; prefer semantic matchers.
- Cover loading, empty, error, content and disabled states.

## Verification

Run the focused module test first, then the CI gate:
`./gradlew spotlessCheck testDebugUnitTest :app:lintDebug :app:assembleDebug` from
`android/`. CI is the build authority; the development machine does not build
locally. See `references/test-matrix.md` for risk-based evidence.