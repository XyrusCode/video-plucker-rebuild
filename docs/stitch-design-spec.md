# Video Plucker Rebuild — Stitch design spec

Status: committed before implementation. This file is the durable record of the
visual rework so the work survives context loss.

## Source

| Item | Value |
|---|---|
| Stitch project | `2121406605423092015` — "COPY of Universal Video Downloader" |
| URL | https://stitch.withgoogle.com/projects/2121406605423092015 |
| Exported screens | 12 (7 desktop, 5 mobile) |
| Design system | **Video Plucker — Cobalt & Obsidian**, version **3.0.0** |
| Iteration used | **Cobalt & Obsidian v3.0.0** — the only design system and iteration present in the project. "Plucker Noir" and "Vivid Velocity" are historical names with no residue in the current screens or tokens. |

Mobile reference screens: Pluck, New Download (sheet), Discover, Files,
Settings. Desktop reference screens guide the tablet/large-window layout. The
Stitch HTML is a visual reference only; it is not shipped code.

## Design tokens

### Colour (dark)

| Role | Hex |
|---|---|
| background | `#0B0D14` |
| surface | `#171B2B` |
| surface-dim | `#111420` |
| surface-container | `#20263B` |
| surface-container-high | `#2A324D` |
| border | `#262D45` |
| outline | `#343D5C` |
| border-subtle | `#1D2236` |
| text-primary | `#F8FAFC` |
| text-secondary | `#A3B1CC` |
| text-muted | `#6B7A99` |
| primary (cobalt) | `#4F7DFF` |
| primary-hover | `#6891FF` |
| on-primary | `#FFFFFF` |
| primary-container | `#1A2B5C` |
| on-primary-container | `#DBEAFE` |
| secondary (teal) | `#14B8A6` |
| secondary-container | `#113836` |
| on-secondary-container | `#5EEAD4` |
| tertiary (amber) | `#F59E0B` |
| tertiary-container | `#3D2B10` |
| on-tertiary-container | `#FCD34D` |
| error | `#F43F5E` |
| error-container | `#3B1520` |
| success | `#22C55E` |
| success-container | `#123622` |

### Colour (light)

Stitch mocks dark only; this app has a persisted Light/Dark/System setting, so
a complete light palette is kept with the same hues and contrast-safe
foregrounds: background `#F4F6FB`, surface `#FFFFFF`,
surface-dim `#EDF0F7`, surface-container `#F1F4FA`,
surface-container-high `#E4E9F4`, border `#DDE3EF`, outline `#CBD3E4`,
text-primary `#0F1420`, text-secondary `#4A5568`, text-muted `#6B7A99`,
primary `#2F5FE0`, primary-container `#E1E9FF`,
on-primary-container `#12265C`, secondary `#0F766E`, tertiary `#B45309`,
error `#C0284A`.

### Type

**Hanken Grotesk** for UI; **IBM Plex Mono** stays for URLs, file names, sizes
and speeds (functional monospace, a deliberate deviation). Scale: display-lg
48/1.2/700, headline-lg 32/1.25/700, headline-md 24/1.25/600, headline-sm
20/1.3/600, title-lg 18/1.3/600, body-md 15/1.5/400, body-sm 13/1.5/400,
label-lg 14/1.4/500, label-md 13/1.4/500, label-sm 12/1.4/500. Tabular
figures for live numbers.

### Space, radius, motion

- Spacing unit 8: 4, 8, 16, 24, 32; screen gutter 16, content max 840.
- Radius: 4, 6, 8, 10, 14, 18, full. Cards 18, inputs 14, buttons 10, chips 8, pills full.
- Motion: fast 150 ms ease-out, standard 250 ms ease-in-out.

## Component mapping (Stitch -> `core:ui`)

| Stitch pattern | Existing Vp component | Change |
|---|---|---|
| Card container | `VpCard` | 18dp radius, 1dp border, surface fill |
| Primary/secondary/ghost/destructive button | `VpButton` | Cobalt primary, surface-container secondary, ghost, rose danger; 10dp radius |
| Icon button | `VpIconButton` | 48dp target |
| FAB | `VpFab` | Cobalt, 18dp radius |
| Pill / badge | `VpBadge` | Cobalt/teal/amber/rose containers |
| Status dot | `VpStatusDot` | Teal ready, amber queued, rose failed |
| Progress bar | `VpProgressBar` | Cobalt fill on surface-container track |
| Section eyebrow | `VpSectionHeader` | Uppercase label-sm, tracked |
| Filter pills | `VpFilterChip` | Cobalt active container |
| Segmented control | `VpSegmentedControl` | Surface-container track, cobalt selected |
| Switch row | `VpSwitchRow` | Cobalt track when on |
| Text field | `VpTextField` | 14dp radius, outline border, cobalt focus ring |
| Search field | `VpSearchField` | Same tokens |
| List row | `VpListRow` | 18dp card grouping |
| Sheet | `VpSheet` | 18dp top radius, surface-container |
| Top bar | `VpTopBar` | Brand lockup + subtitle + status pill |
| Bottom bar | `VpBottomBar` | Cobalt active pill, 4 destinations |
| Empty/error/loading | `VpEmptyState`, `VpErrorState`, `VpLoadingState` | Keep full state coverage |
| Thumbnail | `VpThumbnail` | **Keep Coil image + poster fallback** |
| Storage meter | `StorageMeter` (settings) | Promote to `core:ui` if reused |
| Brand lockup | new `VpBrandLockup` | 32dp cobalt tile + wordmark |

## Screen mapping

| Stitch | Rebuild screen | Notes |
|---|---|---|
| Pluck (Mobile) | `PluckRoute` hub | Header, quick pluck card, summary, filters, transfer rows, queue. **Keeps** inline Single/Batch input, per-item analysis, Pluck all, clear-after-all-plucked, thumbnails. |
| New Download (Mobile) | `AddDownloadCard` + analyze preview | Same embedded card; quality chips and duplicate warning preserved. |
| Discover (Mobile) | `BrowserRoute` | Top bar, quick-site rows, in-app browser. |
| Files (Mobile) | `HistoryRoute` | Search, grouped day sections, row actions. |
| Settings (Mobile) | `SettingsRoute` | Section cards, storage meter, segmented controls, switches. |
| Saved (Desktop) | `BookmarksRoute` | Bookmark cards with Pluck / Queue / remove. |
| Queue (Desktop) | Pluck queue section + `JobDetailSheet` | Active/queued/paused states. |
| Series Detail (Desktop) | `AnimeRoute` detail + `BrowserRoute` | Episode rows, selection, download. |
| Settings (Desktop) | Settings panes | Categories become sections. |
| Cookies (not in Stitch) | `CookiesRoute` | Restyled with the same tokens; no structural change. |

## Preserved behaviour (non-negotiable)

- Coil-backed `VpThumbnail` in the analyze preview, queue rows and bookmark
  rows, including the poster fallback. Never icon-only cards.
- Pluck keeps the inline Single/Batch input, per-item analysis, Pluck all, and
  clears the field only after every batch item is plucked.
- MVI is untouched: state down, events up, no logic in composables.
- Stable `testTag` values stay; previews are added for reworked components.
- All user-visible strings stay in string resources.
- 48dp touch targets, content descriptions, font-scale 1.3, RTL, light/dark
  contrast are preserved.

## VK Saved list

The Saved reader moves from scraping `m.vk.com/watch-later` to the VK API:
`fave.get` on `https://api.vk.com/method/fave.get` with the session token,
paginated (`offset`/`count`) and de-duplicated by object id, accepting either
the `remixsid` (vk.com) or `remixdsid` (vkvideo.ru) cookie. The existing
challenge ("VK is asking for a bot check") and rate-limit messages are kept.
Never log cookies or tokens.

## Accessibility

- WCAG 2.2 AA: 4.5:1 text, 3:1 large text and component boundaries.
- 48dp minimum interactive target.
- Icons carry localized content descriptions; decorative icons `null`.
- State is text + icon, never colour alone.
- Font scale 1.3 and RTL checked.

## Verification

- CI is the only build authority: `spotlessCheck`, `testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`.
- Unit tests for the VK JSON parser, pagination and de-duplication.
- Runtime screenshots on a device remain unverified in this environment (no
  local Gradle/device); the PR lists them as such.
