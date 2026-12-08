# Video Plucker Rebuild design system

Video Plucker Rebuild uses the **Cobalt & Obsidian** design system from Stitch:
obsidian-indigo surfaces, a cobalt interactive accent, teal for live/completed
transfer states, amber for queued/saved, and rose for failures. It is dark-first
with a complete light palette, a Hanken Grotesk type ramp and dense, readable
transfer lists.

The full Stitch export, token tables, screen inventory and mapping live in
[`docs/stitch-design-spec.md`](docs/stitch-design-spec.md). The component and
token contract lives in [`docs/design-system.md`](docs/design-system.md).

## Source of truth

- Tokens and theme: `android/core/ui/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/ui/theme/`
  (`VpColors.kt`, `VpTheme.kt`, `VpTypography.kt`)
- Shared components: `android/core/ui/src/main/kotlin/code/xyrus/ytpluckerrebuild/core/ui/components/`
  (`Vp*.kt`)
- Spec: [`docs/design-system.md`](docs/design-system.md) and
  [`docs/stitch-design-spec.md`](docs/stitch-design-spec.md)

Feature code uses `VpTheme` tokens and `Vp*` components only; do not hard-code colors.

## Theme and tokens

- `VpTheme(darkTheme) { }` provides `LocalVpColors`, `VpTextStyles`, a Material 3 color
  scheme, Hanken Grotesk typography and the shape scale. Dark is the default on a dark system.
- `VpTheme.colors` exposes `VpColors`: canvas/surface/surfaceRaised/surfaceSunken/surfaceSelected,
  text hierarchy, cobalt accent and container, borders, icons, semantic states, and the
  teal `secondary` / amber `tertiary` families.
- Transfer states are first-class: `downloading`, `queued`, `paused`, `completed`, `failed`
  (plus `success`, `warning`, `danger`, `info`), each a `VpStateColors(fg, bg, border)`.
- `VpSpacing` (4dp scale, 16dp gutter), `VpRadius` (4..18dp, pill) and `VpMotion`
  (150/250/360ms).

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
| `VpThumbnail.kt` | `VpThumbnail` Coil image over a poster fallback, with an overlay slot |
| `VpBrand.kt` | `VpBrandLockup`, `VpStatusPill`/`VpPillTone` |
| `VpPreviews.kt` | Compose previews of the primitives |

## Navigation pattern

The shell in `app/.../AppRoot.kt` uses bottom navigation:

- **Pluck** (`PluckRoute`) with an active-transfer badge
- **Discover** (`BrowserRoute`)
- **Files** (`HistoryRoute`)
- **Settings** (`SettingsRoute`)

Bookmarks, Cookies and Anime open from the Pluck top-bar overflow as full-screen routes.
System back returns to Pluck. The add-download and transfer-detail flows are sheets inside
the Pluck hub.

## Feature screens

| Feature | Main screen(s) | Purpose |
|---|---|---|
| `feature/pluck` | `PluckRoute` / `PluckScreen` | Downloads hub: summary, filters, transfer rows, queue, inline add card, detail sheet |
| `feature/history` | `HistoryRoute` / `HistoryScreen`, `BookmarksRoute` / `BookmarksScreen` | Files grouped by date with search/selection, and saved-site bookmarks |
| `feature/settings` | `SettingsRoute` / `SettingsScreen` | Download defaults, storage, appearance, notifications, security, updates, backup, beta, about |
| `feature/cookies` | `CookiesRoute` / `CookiesScreen` | Per-platform login and cookies.txt import |
| `feature/browser` | `BrowserRoute` / `BrowserScreen` | In-app WebView browser for sign-in and page capture |
| `feature/anime` | `AnimeRoute` / `AnimeScreen` | Multi-source anime search, seasons and episode downloads |

## Accessibility and testing

- Interactive controls keep stable, domain-specific `testTag` values.
- Touch targets are at least 48dp.
- User-visible text lives in string resources; icons carry localized content descriptions.
- Layouts support font scale 1.3, RTL (start/end), and both light and dark themes.
