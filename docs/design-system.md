# Video Plucker Rebuild design system

The app uses **Transfer Deck**, a downloader-first design language: dark-first neutral surfaces,
one interactive accent, semantic transfer states, dense but readable lists. Everything lives in
`android/core/ui` (`code.xyrus.ytpluckerrebuild.core.ui`). Feature code uses only these tokens
and `Vp*` components; no hard-coded colors outside `theme/VpColors.kt`.

The previous **Oc** system (inherited from the OpenCode Mobile chassis) was removed. Core UI now
keeps only the Transfer Deck components, `Modifier.exposeTestTags()`, the device authenticator
and the shared compose resources.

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
| `canvas` | `#F5F6F8` | `#0A0C0F` | Window and page background |
| `surface` | `#FFFFFF` | `#12151A` | Top bars, cards, navigation |
| `surfaceRaised` | `#FFFFFF` | `#1A1E25` | Sheets, menus, dialogs |
| `surfaceSunken` | `#EDEFF3` | `#0E1116` | Fields, progress tracks |
| `surfaceSelected` | `#E3E9F5` | `#222834` | Selected rows, segmented thumb |
| `textPrimary` | `#11151A` | `#F1F4F8` | Titles and values |
| `textSecondary` | `#5B6472` | `#A3ACB9` | Supporting text |
| `textTertiary` | `#8A93A0` | `#6B7480` | Overlines, hints, disabled |
| `accent` | `#2F5FE0` | `#5B8CFF` | Primary actions, focus, links |
| `accentContainer` / `onAccentContainer` | `#E4ECFF` / `#1B3FA8` | `#16264A` / `#A9C2FF` | Tonal buttons, selected chips |
| `border` / `borderStrong` | `#140A0D12` / `#290A0D12` | `#14FFFFFF` / `#29FFFFFF` | Hairlines / emphasized outlines |
| `icon` / `iconMuted` | `#3B4450` / `#7C8592` | `#D7DCE3` / `#7D8794` | Icons |
| `scrim` | `#66000000` | `#99000000` | Modal scrim |

### Transfer states

`VpStateColors(fg, bg, border)` is used for badges, progress fills and row accents.

| State | Light fg/bg/border | Dark fg/bg/border |
|---|---|---|
| `downloading` | `#0F7B4D` `#E3F7EC` `#A7DCC0` | `#4ADE80` `#0E2A1C` `#1F6B42` |
| `queued` | `#5B6472` `#EDEFF3` `#D6DAE1` | `#A3ACB9` `#1A1E25` `#2A313B` |
| `paused` | `#8A5A00` `#FFF6E0` `#EBD49B` | `#FBBF24` `#2A2210` `#6B5320` |
| `completed` | `#2E7D4F` `#E8F5EC` `#B7DCC5` | `#7CCB9B` `#14251C` `#2C5A3E` |
| `failed` | `#B3261E` `#FDECEA` `#F2B8B5` | `#F87171` `#2C1416` `#7A2A2E` |

General semantics (`success`, `warning`, `danger`, `info`) repeat the same palette for
non-transfer states.

`JobStatus` maps through `vpStateColors()` / `vpIcon()` in `components/VpStatus.kt`:
RUNNING → downloading, QUEUED → queued, PAUSED → paused, WAITING_FOR_NETWORK → warning,
COMPLETED → completed, FAILED → failed, CANCELLED → queued. Never map a status by hand in a
feature.

## Typography

- UI: **Inter** (400/500/600), bundled in `core/ui/res/font`.
- URLs, file names, speeds, ETAs: **IBM Plex Mono** via `VpTheme.type.mono` / `monoSmall`.
- Material scale: `headlineSmall` 20/26, `titleLarge` 18/24, `titleMedium` 16/22,
  `titleSmall` 14/20, `bodyLarge` 15/22, `bodyMedium` 14/20, `bodySmall` 12/16,
  `labelLarge` 14/18, `labelMedium` 12/16, `labelSmall` 11/14.
- Numeric styles use tabular figures (`tnum`) so live values do not shift: `metric` 24/28
  semibold, `metricSmall` 13/18 medium.
- Layouts are checked at font scale 1.3.

## Spacing, shape and motion

| `VpSpacing` | none 0 | xxs 2 | xs 4 | sm 8 | md 12 | lg 16 | xl 20 | xxl 24 | xxxl 32 | huge 48 | gutter 16 | contentMaxWidth 840 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|

| `VpRadius` | xs 4 | sm 8 | md 12 | lg 16 | xl 20 | sheet 28 | pill 999 |
|---|---|---|---|---|---|---|---|

| `VpMotion` | Fast 120ms | Base 220ms | Slow 360ms | `progress` linear-out-slow, `enter` fast-out-slow, `quick` |

Cards use a 1dp `border` hairline and no elevation; only sheets and the FAB carry Material
elevation. Touch targets are at least 48dp.

## Components (`core/ui/components`)

| Component | Notes |
|---|---|
| `VpButton(variant, size, loading, leadingIcon)` | Primary/Secondary/Ghost/Danger/Tonal; 48dp regular, 40dp compact (Material keeps the 48dp touch target). |
| `VpIconButton`, `VpFab` | 48dp icon targets; FAB for the hub's add action. |
| `VpCard`, `VpDivider`, `VpSectionHeader` | Hairline surfaces, dividers and uppercase overline headers with an optional action. |
| `VpBadge`, `VpStatusDot` | State pill and dot. |
| `VpProgressBar`, `VpProgressRing` | Animated transfer fill and large circular indicator with a content slot. |
| `VpSpeedGraph` | Sparkline of recent speed samples; flat line for 0–1 samples. |
| `VpThumbnail` | Tinted poster with an icon and an overlay slot for a future image loader or duration badge. |
| `VpFilterRow` / `VpFilterChip` | Horizontal filter pills with optional counts. |
| `VpSwitchRow`, `VpListRow`, `VpSegmentedControl`, `VpLeadingMark` | Settings/form controls. |
| `VpTopBar`, `VpBottomBar`, `VpNavItem` | App chrome; the bottom bar shows a count badge. |
| `VpSheet`, `VpSheetHeader` | Modal sheets for the add and detail flows. |
| `VpTextField`, `VpSearchField` | Outlined and compact search fields. |
| `VpEmptyState`, `VpErrorState`, `VpLoadingState` | Full state coverage with a recovery action. |
| `VpConfirmDialog`, `VpInfoDialog` | Destructive confirmation and acknowledged messages. |

Previews for the primitives live in `VpPreviews.kt`.

## App shell and screen patterns

- **Shell** (`app/.../AppRoot.kt`): bottom navigation with Downloads (active badge), Browser,
  Files, Settings. Bookmarks, Cookies and Anime are full-screen routes from the Downloads
  overflow. Back returns to Downloads. Add and detail flows are sheets.
- **Downloads hub** (`feature/pluck`): aggregate speed/counts card, filter chips
  (All/Active/Queued/Paused/Completed/Failed), transfer rows (thumbnail, title, host,
  percentage, speed, ETA, status badge, animated bar, pause/resume, overflow), queue section,
  empty states, add sheet (paste, analyze, preview, quality, duplicate warning, download/queue)
  and detail sheet (ring, speed graph, metrics, actions).
- **Files** (`feature/history`): grouped by day, search, selection mode, overflow actions.
- **Settings**: download defaults (quality, concurrency, auto-resume, TikTok fallback), storage
  meter, then appearance, sharing, notifications, security, updates, backup, beta and about.
- **Cookies**, **Browser**, **Anime**: top bar + restyled cards/lists with explicit loading,
  empty and error states.

## Accessibility and testing

- Every interactive control has a stable, domain-specific `testTag`; popups and dialogs apply
  `exposeTestTags()`.
- Headings use `semantics { heading() }`; state is discoverable without color (badges include
  labels and icons).
- Content descriptions are localized; decorative icons use `null`.
- Strings live in Android string resources (features) or compose resources (`core/ui`,
  `feature/settings`), with an English default. Keep translations in sync.
- Check TalkBack, font scale 1.3, RTL, and light/dark contrast on a device; CI verifies
  formatting, unit tests, lint and the debug build.
