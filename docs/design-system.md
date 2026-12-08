# Video Plucker Rebuild design system

The app uses **Cobalt & Obsidian**, the Stitch design language: obsidian-indigo
surfaces, one cobalt interactive accent, teal live/completed states, amber
queued/saved states and rose failures, in dense but readable lists. Everything
lives in `android/core/ui` (`code.xyrus.ytpluckerrebuild.core.ui`). Feature code
uses only these tokens and `Vp*` components; no hard-coded colors outside
`theme/VpColors.kt`. The Stitch export and screen mapping are in
[`stitch-design-spec.md`](stitch-design-spec.md).

## Theme entry points

| API | Purpose |
|---|---|
| `VpTheme(darkTheme) { }` | Provides `LocalVpColors`, `LocalVpTextStyles`, and a Material 3 `ColorScheme`, `Typography` and `Shapes` mapped from the tokens. |
| `ThemeMode.isDarkMode()` | Resolves the user setting (System / Light / Dark) in composition. |
| `VpTheme.colors` | The full `VpColors` token set. |
| `VpTheme.type` | `VpTextStyles`: `metric`, `metricSmall`, `overline`, `mono`, `monoSmall`. |
| `VpSpacing`, `VpRadius`, `VpMotion` | Spacing, corner and motion scales. |

Material components keep working because the tokens are mapped onto
`MaterialTheme.colorScheme` (`primary = accent`, `background = canvas`, `surface = surface`,
`outlineVariant = border`, `error = danger.fg`, ...). Prefer `VpTheme.colors.*` in app code.

## Color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `canvas` | `F4F6FB` | `#0B0D14` | Window and page background |
| `surface` | `#FFFFFF` | `#171B2B` | Cards, panels, navigation |
| `surfaceRaised` | `#FFFFFF` | `#20263B` | Fields, sheets, menus |
| `surfaceSunken` | `#EDF0F7` | `#111420` | Chrome, tracks, wells |
| `surfaceSelected` | `#E2E8F5` | `#2A324D` | Selected rows, segmented thumb |
| `textPrimary` | `#0F1420` | `#F8FAFC` | Titles and values |
| `textSecondary` | `#4A5568` | `#A3B1CC` | Supporting text |
| `textTertiary` | `#6B7A99` | `#6B7A99` | Overlines, hints, disabled |
| `accent` | `#2F5FE0` | `#4F7DFF` | Primary actions, focus, links |
| `accentContainer` / `onAccentContainer` | `E1E9FF` / `#12265C` | `#1A2B5C` / `#DBEAFE` | Active nav, tonal buttons, selected chips |
| `secondary` / `secondaryContainer` / `onSecondaryContainer` | `#0F766E` / `#D5F5F0` / `#0B4F4A` | `#14B8A6` / `#113836` / `#5EEAD4` | Live speed, ready, completed |
| `tertiary` / `tertiaryContainer` / `onTertiaryContainer` | `#B45309` / `#FEF0D6` / `#6B3D08` | `#F59E0B` / `#3D2B10` / `#FCD34D` | Queued, saved, quality |
| `border` / `borderStrong` / `borderMuted` | `#DDE3EF` / `#C4CCDC` / `#E9EDF5` | `#262D45` / `#343D5C` / `#1D2236` | Hairlines / outlines / subtle dividers |
| `icon` / `iconMuted` | `#3A4557` / `#76839A` | `#C3CCE0` / `#6B7A99` | Icons |
| `scrim` | `#66000000` | `#99000000` | Modal scrim |

### Transfer states

`VpStateColors(fg, bg, border)` is used for badges, progress fills and row accents.

| State | Light fg/bg/border | Dark fg/bg/border |
|---|---|---|
| `downloading` | `#0F766E` `#D5F5F0` `#9914B8A6` | `#5EEAD4` `#113836` `#6614B8A6` |
| `queued` | `#92400E` `#FEF0D6` `#99F59E0B` | `#FCD34D` `#3D2B10` `#66F59E0B` |
| `paused` | `#92400E` `#FEF0D6` `#99F59E0B` | `#FBBF24` `#2A2210` `#66F59E0B` |
| `completed` | `#15803D` `#DCFCE7` `#9916A34A` | `#22C55E` `#123622` `#3322C55E` |
| `failed` | `#B3261E` `#FDECEA` `#99F43F5E` | `#F43F5E` `#3B1520` `#66F43F5E` |

General semantics (`success`, `warning`, `danger`, `info`) repeat the same palette for
non-transfer states.

`JobStatus` maps through `vpStateColors()` / `vpIcon()` in `components/VpStatus.kt`:
RUNNING → downloading, QUEUED → queued, PAUSED → paused, WAITING_FOR_NETWORK → warning,
COMPLETED → completed, FAILED → failed, CANCELLED → queued. Never map a status by hand in a
feature.

## Typography

- UI: **Hanken Grotesk** (bundled, OFL), the Stitch face.
- URLs, file names, speeds, ETAs: **IBM Plex Mono** via `VpTheme.type.mono` / `monoSmall`.
- Material scale: `displayLarge` 48/58, `headlineLarge` 32/40, `headlineSmall` 24/30,
  `titleLarge` 20/26, `titleMedium` 18/24, `titleSmall` 15/20, `bodyLarge` 15/22,
  `bodyMedium` 14/20, `bodySmall` 13/19, `labelLarge` 14/20, `labelMedium` 13/18,
  `labelSmall` 12/16.
- Numeric styles use tabular figures (`tnum`) so live values do not shift: `metric` 24/28
  semibold, `metricSmall` 13/18 medium.
- Layouts are checked at font scale 1.3.

## Spacing, shape and motion

| `VpSpacing` | none 0 | xxs 2 | xs 4 | sm 8 | md 12 | lg 16 | xl 20 | xxl 24 | xxxl 32 | huge 48 | gutter 16 | contentMaxWidth 840 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|

| `VpRadius` | xs 4 | sm 6 | md 8 | lg 10 | xl 14 | xxl 18 | card 18 | sheet 18 | pill 999 |
|---|---|---|---|---|---|---|---|---|---|

| `VpMotion` | Fast 150ms | Base 250ms | Slow 360ms | `progress` linear-out-slow, `enter` fast-out-slow, `quick` |
|---|---|---|---|---|

Cards use a 1dp `border` hairline and no elevation; only sheets and the FAB carry Material
elevation. Touch targets are at least 48dp.

## Components (`core/ui/components`)

| Component | Notes |
|---|---|
| `VpButton(variant, size, loading, leadingIcon)` | Primary/Secondary/Ghost/Danger/Tonal; 48dp regular, 40dp compact (Material keeps the 48dp touch target). |
| `VpIconButton`, `VpFab` | 48dp icon targets; cobalt FAB for the hub's add action. |
| `VpCard`, `VpDivider`, `VpSectionHeader` | Hairline surfaces, dividers and uppercase overline headers with an optional action. |
| `VpBadge`, `VpStatusDot` | State pill and dot. |
| `VpStatusPill`, `VpPillTone` | Tone-coded pill (primary/secondary/tertiary/danger/neutral). |
| `VpBrandLockup` | Cobalt download tile, wordmark and optional version chip. |
| `VpProgressBar`, `VpProgressRing` | Animated transfer fill and large circular indicator with a content slot. |
| `VpSpeedGraph` | Sparkline of recent speed samples; flat line for 0–1 samples. |
| `VpThumbnail` | Coil image over a poster fallback, with an overlay slot. |
| `VpFilterRow` / `VpFilterChip` | Horizontal filter pills with optional counts. |
| `VpSwitchRow`, `VpListRow`, `VpSegmentedControl`, `VpLeadingMark` | Settings/form controls. |
| `VpTopBar`, `VpBottomBar`, `VpNavItem` | App chrome; the bottom bar shows a count badge. |
| `VpSheet`, `VpSheetHeader` | Modal sheets for the add and detail flows. |
| `VpTextField`, `VpSearchField` | Outlined and compact search fields. |
| `VpEmptyState`, `VpErrorState`, `VpLoadingState` | Full state coverage with a recovery action. |
| `VpConfirmDialog`, `VpInfoDialog` | Destructive confirmation and acknowledged messages. |

Previews for the primitives live in `VpPreviews.kt`.

## App shell and screen patterns

- **Shell** (`app/.../AppRoot.kt`): bottom navigation with Pluck (active badge), Discover,
  Files, Settings. Bookmarks, Cookies and Anime are full-screen routes from the Pluck
  overflow. Back returns to Pluck. Add and detail flows are sheets.
- **Pluck hub** (`feature/pluck`): summary card, filter chips, transfer cards (thumbnail,
  title, host, percentage, speed, ETA, status pill, animated bar, pause/resume, overflow),
  queue section, empty states, inline add card (Single/Batch, paste, analyze, preview,
  quality, duplicate warning, download/queue) and detail sheet (ring, speed graph, metrics,
  actions).
- **Files** (`feature/history`): grouped by day, search, selection mode, overflow actions.
- **Saved** (`feature/history/BookmarksScreen`): bookmark cards with Coil thumbnails,
  site pills, Pluck/Queue actions and filters.
- **Settings**: download defaults (quality, concurrency, auto-resume, TikTok fallback),
  storage meter, then appearance, sharing, notifications, security, updates, backup, beta
  and about.
- **Cookies**, **Discover**, **Anime**: top bar + card-styled lists with explicit loading,
  empty and error states.

## Accessibility and testing

- Every interactive control has a stable, domain-specific `testTag`; popups and dialogs
  apply `exposeTestTags()`.
- Headings use `semantics { heading() }`; state is discoverable without color (badges include
  labels and icons).
- Content descriptions are localized; decorative icons use `null`.
- Strings live in Android string resources (features) or compose resources (`core/ui`,
  `feature/settings`), with an English default.
- Check TalkBack, font scale 1.3, RTL, and light/dark contrast on a device; CI verifies
  formatting, unit tests, lint and the debug build.
