# Android Test Matrix

| Change | Minimum focused evidence |
|---|---|
| Pure logic (parser, formatter, reducer) | JVM test in `src/test` with `kotlin.test`/JUnit |
| Engine output mapping / error mapping | unit test with sanitized fixtures |
| Download state, progress and cancellation | ViewModel/repository test with fakes and `runTest` |
| Repository behavior | `core:data` test with a fake data source or store |
| ViewModel / business rule | deterministic State/Effect test with fake repositories |
| Coroutine race | `runTest` with virtual time and cancellation assertion |
| Navigation / back | route behavior test or runtime traversal |
| Koin wiring | `:app:assembleDebug` plus runtime start; module verification if configured |
| Semantics / accessibility | Compose behavior test plus runtime inspection |
| Permission / file access | device verification on the emulator or a phone |

Commands (from `android/`, where a toolchain is configured):

```bash
./gradlew :<module>:testDebugUnitTest
./gradlew testDebugUnitTest            # all modules
```

CI runs all unit tests, `:app:lintDebug` and `:app:assembleDebug`. It is the build authority for
this repository; the development machine does not build locally. Record unavailable states
instead of inventing them, and never commit cookies, tokens, private URLs or personal history.