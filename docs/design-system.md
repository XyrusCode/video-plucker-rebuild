# Video Plucker Rebuild design system

The app uses a dense but calm design language inherited from the OpenCode Mobile chassis:
neutral greys, hairline borders, small radii and a sparing accent. Everything lives in
`android/core/ui` (`code.xyrus.ytpluckerrebuild.core.ui`). Feature code uses only these tokens
and `Oc*` components; no hard-coded colors outside `theme/OcColors.kt`. The downloader screens
are still being rebuilt; this document is the contract for the surviving design system.

## Theme entry points

| API | Purpose |
|---|---|
| `OcTheme(darkTheme, openCodeTheme) { }` | Provides `LocalOcColors` and a Material 3 `ColorScheme`, typography and shapes mapped from the tokens. `openCodeTheme` is the id of an OpenCode theme (below); null keeps the app's own colors. |
| `ThemeMode.isDark()` | Resolves `AppSettings.theme` (System / Light / Dark): the requested mode. |
| `isDarkTheme(openCodeTheme, dark)` | Whether the app is actually dark: an OpenCode theme with a single mode keeps it. System bar icons follow this (inside `OcTheme`, `OcTheme.colors.isDark`). |
| `OcTheme.colors` | Full token set (`OcColors`), including state, agent and diff colors, and the markdown, syntax and terminal colors of an OpenCode theme. |
| `OcTheme.markdown` | The markdown colors of the active OpenCode theme, null without one. |
| `OcTheme.mono` | IBM Plex Mono styles: `code`, `codeSmall`, `label`. |
| `OcSpacing`, `OcRadius` | Spacing and corner scales. |

Material components keep working because the token set is mapped onto `MaterialTheme.colorScheme`
(`primary = bg-accent`, `surface = bg-base`, `background = bg-deep`, `outlineVariant = border-base`,
`error = danger.fg`, ...). Prefer `OcTheme.colors.*` in app code for anything beyond Material defaults.

## Color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `bgDeep` | `#FAFAFA` | `#080808` | Window / page background |
| `bgBase` | `#FFFFFF` | `#161616` | Surfaces, top bars, cards, composer |
| `layer01..04` | `#FAFAFA` `#F2F2F2` `#EEEEEE` `#DBDBDB` | `#242424` `#2E2E2E` `#3A3A3A` `#5C5C5C` | Nested surfaces, code blocks, search field, skeletons |
| `bgInverse` / `textInverse` | `#161616` / `#FAFAFA` | `#FFFFFF` / `#161616` | High-contrast buttons (Scan QR, send, Allow once, FAB) |
| `bgAccent` / `onAccent` | `#3B5CF6` / white | `#3B5CF6` / white | Primary actions, switches, focus caret |
| `textBase` / `textMuted` / `textFaint` | `#161616` `#5C5C5C` `#808080` | `#FAFAFA` `#AEAEAE` `#808080` | Text hierarchy |
| `textAccent` | `#3B5CF6` | `#A2BCFF` | Links, "Add server", show more |
| `textCodePath` / `bgCodePath` | `#2C47C8` / `#E2F7FB` | `#C3D4FD` / `#00353F` | Paths, commands, permission resources |
| `borderBase` / `borderMuted` / `borderStrong` | `#0000001A` `#00000014` `#00000033` | `#FFFFFF1A` `#FFFFFF14` `#FFFFFF33` | Hairlines, dividers, outlined controls |
| `borderFocus` | `#7698FD` | `#7698FD` | Focused text fields |
| `iconBase` / `iconMuted` | `#3A3A3A` / `#808080` | `#DBDBDB` / `#808080` | Icons |
| `userBubbleBg` / `userBubbleText` | `#ECF1FE` / `#2C47C8` | `#021945` / `#C3D4FD` | User prompts (info palette, like the web UI) |
| `success` fg/bg/border | `#198B43` `#E7F9EA` `#B8E9C1` | `#6BD586` `#14361D` `#1D783C` | Connected, completed tools, Active badge |
| `warning` fg/bg/border | `#8F6E1E`* `#FEFAEC` `#F7E5B5` | `#F2CF76` `#4B4025` `#AC8833` | Interrupted, reconnecting, permission card |
| `danger` fg/bg/border | `#B82D35` `#FCECEB` `#F2BBB7` | `#F17471` `#461516` `#97252B` | Errors, failed tools, destructive actions |
| `info` fg/bg/border | `#3250DF` `#ECF1FE` `#C3D4FD` | `#7698FD` `#021945` `#2C47C8` | Running dot, informational states |

\* The web token for light warning text is `#CB9F34`; it fails WCAG AA on `#FEFAEC`
(about 2.3:1), so the app darkens it to `#8F6E1E` (about 4.6:1). Background and border are unchanged.

### Agent colors

`OcTheme.colors.agents.forAgent(name)` maps known agents to the web palette and any other agent to
a stable palette slot.

| Agent | Light | Dark |
|---|---|---|
| build | `#3250DF` | `#C3D4FD` |
| plan | `#C83D8B` | `#F799C6` |
| explore | `#AC8833` | `#F7E5B5` |
| review | `#198B43` | `#B8E9C1` |
| writer | `#623BE2` | `#9E99F7` |

## OpenCode themes

The user can give the whole app the colors of one of the OpenCode terminal app's (TUI) built-in
themes, like `/theme` there. `OpenCodeThemes.all` lists them ("opencode", the TUI default, first,
then alphabetical); `OpenCodeTheme` has the `light` and `dark` `OpenCodeThemeTokens` and a
`preview(dark)` swatch for the picker. No theme (null) keeps the colors above, unchanged.

The colors are generated, never hand-written: `tools/themes` resolves the TUI's theme files (cached
in `tools/themes/assets` at the pinned OpenCode tag) with OpenCode's own `@opencode/theme`
(`migrateV1` for V1 files, `parseThemeDocument`, `resolveThemeDocument` per mode) and writes
`core/ui/.../theme/generated/OpenCodeThemes.kt`. A theme with only one mode has it in both, so it
stays dark (or light) whatever the app mode: `OcColors.isDark`, the Material scheme and the system
bars follow the theme. CI fails when the file is stale (`bun run check` in `tools/themes`); to
update, `bun add @opencode/theme@<version>` (exact version), `bun run refresh`.

`OpenCodeThemeTokens.toOcColors()` (`theme/OpenCodeColors.kt`) maps a theme like the TUI uses it:

| `OcColors` | OpenCode token |
|---|---|
| `bgDeep`, `bgBase`, `textInverse` | `background.base` |
| `layer01`, `bgCodePath`, `userBubbleBg` | `background.raised.base` (panels; the TUI's user message) |
| `layer02`, `borderMuted` | `background.raised.high` (menus) |
| `layer03` | `background.raised.max` |
| `layer04` | halfway between `background.raised.max` and `text.muted` |
| `textBase`, `bgInverse`, `iconBase`, `userBubbleText` | `text.base` |
| `textMuted`, `iconMuted` / `textFaint` | `text.muted` / `text.faint` |
| `bgAccent`, `textAccent`, `borderFocus` | `hue.interactive[200]` (the TUI's primary) |
| `onAccent` | `text.action.primary.focused` (text of a selected item on the primary color) |
| `textCodePath` | `markdown.code` |
| `borderBase` / `borderStrong` | `border.base` / `scrollbar.base` |
| `success`, `warning`, `danger`, `info` | fg `text.feedback.{success,warning,error,info}.base`; bg the fg at 15% over `background.base`, border at 45% |
| `agents` build, plan, explore, review, writer | `categorical[0..4][200]`, repeats removed, wrapping around |
| `scrim` | unchanged (the app's light or dark scrim) |
| `diff` | `diff.text.added/removed` (markers), `diff.text.hunkHeader`, `diff.background.*`, `diff.lineNumber.*`; code `text.base`, hunk rows `background.raised.high` |
| `markdown` | every `markdown.*` token (`OcMarkdownPalette`) |
| `syntax` | `syntax.*`; the highlighter's `code` = variable, `literal` = number, `metadata` = type, `mark` = operator (it has no function category) |
| `ansi` (`terminalAnsi`) | red, green, yellow, blue, purple (magenta), cyan at step 200, bright at 100; a missing hue falls back to `text.feedback.*` (yellow first to orange), blue to interactive, purple to accent. Black / white from the neutral hue: dark themes 900 / 200 (bright 500 / 100), light themes 100 / 400 (bright 300 / 500). The terminal background and text are `bgDeep` / `textBase`. |

Without a theme `diff` holds the colors the diff always had (state colors, `layer01`/`layer02`,
`textFaint` numbers) and `markdown`, `syntax` and `ansi` are null.

## Typography

- UI: **Inter** (regular 400, medium 500, semibold 600), bundled in `core/ui/res/font`.
- Code, tool names, paths, URLs: **IBM Plex Mono** via `OcTheme.mono`.
- Body is 14sp (`bodyMedium`) to match the web density; `bodySmall` 12sp for metadata,
  `labelSmall` 11sp for footers and badges, `titleSmall` 14sp/medium for top bars and section titles.
- All sizes are `sp`; layouts were checked at font scale 1.3.

## Spacing and shape

| `OcSpacing` | `xxs` 2 | `xs` 4 | `sm` 8 | `md` 12 | `lg` 16 | `xl` 24 | `xxl` 32 | `xxxl` 48 | `gutter` 16 | `contentMaxWidth` 760 |
|---|---|---|---|---|---|---|---|---|---|---|

| `OcRadius` | `xs` 4 | `sm` 6 | `md` 8 | `lg` 10 | `xl` 14 | `sheet` 16 |
|---|---|---|---|---|---|---|

Cards use `lg` radius with a 1dp `borderBase` hairline and no elevation; only the composer and FAB
have a subtle 2dp shadow. Touch targets are at least 48dp (icon buttons, rows) even when the visual
control is smaller (chips 32dp, round send button 36dp inside a 48dp target).

## Components (`core/ui/components`)

| Component | Notes |
|---|---|
| `OcButton(variant = Primary/Secondary/Ghost/Danger/Inverse, loading, leadingIcon, compact)` | 44dp (36dp compact), `md` radius, inline spinner while loading. |
| `OcIconButton`, `OcRoundIconButton` | 48dp targets; round variant for send/stop/jump-to-latest. |
| `OcTextField`, `OcPasswordField`, `OcSearchField` | Outlined, token colors, `mono` option for URLs/codes/paths; error text replaces supporting text. |
| `OcCard`, `OcDivider`, `OcSectionHeader`, `OcListRow`, `OcSwitchRow` | Hairline surfaces and settings-style rows. |
| `OcChip`, `OcSegmentedControl`, `OcAgentChips` | Filters, selectors (agent dot color), theme / auth method switchers (`Role.Tab`). |
| `OcBadge` | Small state pill (Failed, Interrupted, Active). |
| `OcProjectAvatar` | Rounded-square initial, like the web session list. |
| `OcPulsingDot`, `OcStatusDot`, `OcSpinner`, `OcSkeleton` | Running / connection indicators and loading placeholders. |
| `OcEmptyState`, `OcErrorState` | Centered icon + title + message + action (retry). |
| `OcConfirmDialog`, `OcTextInputDialog`, `OcInfoDialog` | Destructive confirmations, rename flows and acknowledged messages. |
| `OcBottomSheet` | Modal sheet with token colors, starts below the status bar. |
| `OcModelPicker` | Searchable model list grouped by provider with a "Recently used" section; with a `providerMark` slot rows show the mark and the short name. |
| `OcModelName`, `OcProviderInitial` | Short model name with its variant in the muted color (the variant ellipsizes first); initial of a provider without a logo. Short names come from `shortModelName` (`core/ui/text/ModelText.kt`). |
| `OcTopBar` | 56dp bar with optional back button, title accessory (status dot), subtitle or custom subtitle content, and actions; owns the status bar inset. |
| `OcLogo` | Canvas-drawn OpenCode-style mark. |
| `OcMarkdown` + `MarkdownCache` | mikepenz renderer with highlighted code fences (language header + copy button); parse cache keyed by item so only the streaming part re-parses. With an OpenCode theme the markdown takes its `markdown` tokens (`OcColors.markdown`) like the TUI: text, headings bold (h1 underlined), bold and italic text, inline code, link text underlined, quotes italic with their text and bar colored, bullets and numbers of lists, code block text, rules and table lines; styles nested in a quote keep their colors. Code is highlighted with the theme's `syntax` tokens. Without a theme it renders uncolored, with Atom One code. |
| `Modifier.exposeTestTags()` | Applies `testTagsAsResourceId` inside popups, dialogs and sheets (separate composition roots). |

Text helpers live in `core/ui/text`: `UiText` (localizable text for State), `Throwable.toUiText()`
(one message per `OpenCodeError` type), `formatDuration`, `formatCost`, `formatTokens`, `relativeTime`.

## Screen patterns

The agent screens (Connect, Sessions, Chat, Terminal, Files) were removed with the OpenCode
features. New downloader screens should reuse these tokens and components; `:feature:settings`
is the surviving reference for list/detail layouts and search. Record screen patterns here once
the rebuilt screens settle.

## Accessibility and testing

- Every interactive control has a stable, domain-specific `testTag`; the activity root and
  every popup expose them as resource IDs.
- Headings use `semantics { heading() }`; state and progress are discoverable without color;
  transient results are polite live regions.
- Strings are in Android string resources with an English default; keep every supported locale
  in sync.
