---
name: android-navigation
description: Use when adding or changing Video Plucker Rebuild navigation: type-safe @Serializable routes, back handling, navigation effects, or adaptive list-detail layout.
---

# Android Navigation

The app uses Navigation Compose with `@Serializable` route types. Do not migrate to
Navigation 3 during feature work.

## Navigation Owners

- `:app` owns the root `NavHost` and the route types. Feature modules expose
  `XxxRoute(...)` composables with navigation callbacks; they never receive a
  `NavController`.
- Screen composables emit `onEvent` only; navigation is a ViewModel Effect or a
  route callback.

## Route Wiring

- Resolve route ViewModels with `koinViewModel()`; pass stable IDs with
  `parametersOf(...)`.
- Collect State lifecycle-aware and Effects with `CollectEffect` in the route.
- Make "screen shown" events idempotent; a destination may re-enter.

## Back Stack Decisions

- Name the intended history behavior before using `popUpTo`, `launchSingleTop` or
  state restoration. Do not use `popUpTo(0)` without an explicit reason.
- Test entry, back, process recreation and deep links where relevant.

## Adaptive Layout

Keep the same route types so phone and wide layouts share ViewModels and back
semantics. Add list-detail layouts only when the rebuilt screens need them.