### Issue

Closes #

### Type of change

- [ ] Bug fix
- [ ] New feature
- [ ] Refactor or code improvement
- [ ] Documentation
- [ ] Build or CI

### What does this PR do?

<!-- What changed and why it works. If you are not sure why it works, say so. Long
AI-generated descriptions may be closed. -->

### How did you verify your code works?

<!-- CI is the build authority: list the checks you ran and what you observed. -->

### Platforms tested

- [ ] Android (device or emulator: )
- [ ] Does not affect the app (CI, docs, tooling)

### Screenshots or recordings

<!-- Required for UI changes: light and dark theme. Hide private URLs and cookies. -->

### Checklist

- [ ] `./gradlew spotlessCheck testDebugUnitTest :app:lintDebug :app:assembleDebug` passes in `android/`
- [ ] New user-visible strings are translated in all supported languages (`bun test tools/locales.test.ts`)
- [ ] No unrelated changes