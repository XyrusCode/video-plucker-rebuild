# Video Plucker Rebuild design system

Video Plucker Rebuild uses the **Oc** design system inherited from the OpenCode Mobile chassis: neutral greys, hairline borders, small radii, and a sparing accent. The full token and component contract lives in [`docs/design-system.md`](docs/design-system.md). This document summarizes the system as implemented in this app.

## Source of truth

- Tokens and theme: `android/core/ui/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/ui/theme/`
- Shared components: `android/core/ui/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/ui/components/`
- Full spec: [`docs/design-system.md`](docs/design-system.md)

Feature code should use `OcTheme` tokens and `Oc*` components; do not hard-code colors outside `theme/OcColors.kt`.

## Theme and tokens

- `OcTheme(darkTheme, openCodeTheme) { }` provides `LocalOcColors`, Material 3 mappings, typography, and shapes.
- `OcTheme.colors` exposes the full `OcColors` token set (backgrounds/layers, text, borders, icons, accent, scrim, agent colors, diff/markdown/syntax/ansi palettes).
- State colors use `OcStateColors(fg, bg, border)` for `success`, `warning`, `danger`, and `info`.
- Neutral badge pattern (`mutedState`): for held/neutral states (for example queued/cancelled), use `OcStateColors(fg = OcTheme.colors.textMuted, bg = OcTheme.colors.layer02, border = OcTheme.colors.borderMuted)` instead of a semantic success/warning/danger color.
- Spacing and radii: `OcSpacing` (`xxs`..`xxxl`, `gutter`, `contentMaxWidth`) and `OcRadius` (`xs`..`sheet`).

## Components (core/ui)

| File | Components |
|---|---|
| `OcButton.kt` | `OcButton` (`OcButtonVariant`: `Primary`, `Secondary`, `Ghost`, `Danger`, `Inverse`), `OcIconButton`, `OcRoundIconButton` |
| `OcSurfaces.kt` | `OcCard`, `OcDivider`, `OcSectionHeader`, `OcBadge`, `OcProjectAvatar`, `OcPulsingDot`, `OcSpinner`, `OcSkeleton`, `OcContentWidth`, `OcStatusDot`, `OcCaption`, `OcVSpace` |
| `OcControls.kt` | `OcChip`, `OcTopBar`, `OcSwitchRow`, `OcSliderRow`, `OcListRow` |
| `OcTextField.kt` | `OcTextField`, `OcPasswordField`, `OcSearchField` |
| `OcBottomSheet.kt` | `OcBottomSheet` |
| `OcStates.kt` | `OcEmptyState`, `OcErrorState`, `OcConfirmDialog`, `OcTextInputDialog`, `OcInfoDialog` |
| `OcLogo.kt` | `OcLogo` |
| `OcProviderInitial.kt` | `OcProviderInitial` |

Markdown rendering uses the theme-aware markdown/syntax tokens exposed by `OcTheme` (see `docs/design-system.md` for the full markdown/syntax mapping).

## Navigation pattern

The app uses simple state-based routing with `Home` as the root:

- `Home` (`PluckRoute`) is the main download/queue screen.
- Sub-routes opened from Home: `Settings`, `Cookies`, `History`, `Bookmarks`, `Browser`, `Anime`.
- Sub-routes navigate back to `Home`.
- History can open Browser for a URL; Browser can return a picked URL to Home for plucking.

## Feature screens

| Feature | Main screen(s) | Purpose |
|---|---|---|
| `feature/pluck` | `PluckRoute` / `PluckScreen` | URL intake, metadata preview, format selection, download queue/progress |
| `feature/cookies` | `CookiesRoute` / `CookiesScreen` | Per-platform cookie status, in-app browser login, cookies.txt import, custom domains |
| `feature/history` | `HistoryRoute` / `HistoryScreen`, `BookmarksRoute` / `BookmarksScreen` | Download history and bookmarks |
| `feature/browser` | `BrowserRoute` / `BrowserScreen` | In-app browser for sign-in and page capture |
| `feature/anime` | `AnimeRoute` / `AnimeScreen` | Anime source search/detail/stream resolution and download |
| `feature/settings` | `SettingsRoute` / `SettingsScreen` | Appearance, app lock, updates, backup/restore, walkthrough, terms, beta flags |

## Accessibility and testing

- Interactive controls should keep stable, domain-specific `testTag` values.
- Touch targets are at least 48dp where practical.
- Use string resources for user-visible text.
