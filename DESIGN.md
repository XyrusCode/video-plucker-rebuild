# Video Plucker Rebuild design system

Video Plucker Rebuild uses the **Transfer Deck** design system: a dark-first, utility-focused
language inspired by download managers (uTorrent, qBittorrent, IDM, FDM, 1DM), rebuilt natively
for Android. Deep neutral surfaces, one interactive accent, and semantic transfer colors.

The inherited **Oc** system from the OpenCode Mobile chassis has been replaced and removed.
The full token and component contract lives in [`docs/design-system.md`](docs/design-system.md).

## Source of truth

- Tokens and theme: `android/core/ui/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/ui/theme/`
  (`VpColors.kt`, `VpTheme.kt`, `VpTypography.kt`)
- Shared components: `android/core/ui/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/ui/components/`
  (`Vp*.kt`)
- Full spec: [`docs/design-system.md`](docs/design-system.md)

Feature code uses `VpTheme` tokens and `Vp*` components only; do not hard-code colors.

## Theme and tokens

- `VpTheme(darkTheme) { }` provides `LocalVpColors`, `VpTextStyles`, a Material 3 color scheme,
  Inter-based typography and shape scale. Dark is the default on a dark system.
- `VpTheme.colors` exposes `VpColors`: canvas/surface/surfaceRaised/surfaceSunken/surfaceSelected,
  text hierarchy, accent, borders, icons and semantic states.
- Transfer states are first-class: `downloading`, `queued`, `paused`, `completed`, `failed`
  (plus `success`, `warning`, `danger`, `info`), each a `VpStateColors(fg, bg, border)`.
- `VpSpacing` (4dp scale, 16dp gutter), `VpRadius` (4..28dp, pill) and `VpMotion` (120/220/360ms).

## Components (core/ui)

| File | Components |
|---|---|
| `VpButton.kt` | `VpButton` (Primary/Secondary/Ghost/Danger/Tonal), `VpIconButton`, `VpFab` |
| `VpSurfaces.kt` | `VpCard`, `VpDivider`, `VpSectionHeader`, `VpBadge`, `VpStatusDot`, `VpSkeleton`, `VpContentWidth`, `VpCaption` |
| `VpControls.kt` | `VpFilterRow`/`VpFilterChip`, `VpSwitchRow`, `VpListRow`, `VpSegmentedControl`, `VpLeadingMark` |
| `VpProgress.kt` | `VpProgressBar`, `VpProgressRing` |
| `VpStatus.kt` | `JobStatus.vpStateColors()`, `JobStatus.vpIcon()`, `JobStatus.isActiveTransfer()` |
| `VpNavigation.kt` | `VpTopBar`, `VpBottomBar`, `VpNavItem` |
| `VpSheet.kt` | `VpSheet`, `VpSheetHeader` |
| `VpTextField.kt` | `VpTextField`, `VpSearchField` |
| `VpStates.kt` | `VpEmptyState`, `VpErrorState`, `VpLoadingState`, `VpConfirmDialog`, `VpInfoDialog` |
| `VpSpeedGraph.kt` | `VpSpeedGraph` sparkline |
| `VpThumbnail.kt` | `VpThumbnail` tinted poster with an overlay slot |
| `VpPreviews.kt` | Compose previews of the primitives |

## Navigation pattern

The shell in `app/.../AppRoot.kt` uses bottom navigation:

- **Downloads** (`PluckRoute`) with an active-transfer badge
- **Browser** (`BrowserRoute`)
- **Files** (`HistoryRoute`)
- **Settings** (`SettingsRoute`)

Bookmarks, Cookies and Anime open from the Downloads top-bar overflow as full-screen routes.
System back returns to Downloads. The add-download and transfer-detail flows are sheets inside
the Downloads hub.

## Feature screens

| Feature | Main screen(s) | Purpose |
|---|---|---|
| `feature/pluck` | `PluckRoute` / `PluckScreen` | Downloads hub: summary, filters, transfer rows, queue, add sheet, detail sheet |
| `feature/history` | `HistoryRoute` / `HistoryScreen`, `BookmarksRoute` / `BookmarksScreen` | Files grouped by date with search/selection, and saved-site bookmarks |
| `feature/settings` | `SettingsRoute` / `SettingsScreen` | Download defaults, storage, appearance, notifications, security, updates, backup, beta, about |
| `feature/cookies` | `CookiesRoute` / `CookiesScreen` | Per-platform login and cookies.txt import |
| `feature/browser` | `BrowserRoute` / `BrowserScreen` | In-app WebView browser for sign-in and page capture |
| `feature/anime` | `AnimeRoute` / `AnimeScreen` | Multi-source anime search, seasons and episode downloads |

## Accessibility and testing

- Interactive controls keep stable, domain-specific `testTag` values.
- Touch targets are at least 48dp (Material components enforce the minimum interactive size).
- User-visible text lives in string resources; icons carry localized content descriptions.
- Layouts support font scale 1.3, RTL (start/end), and both light and dark themes.
