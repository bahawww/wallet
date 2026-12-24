# Material 3 Expressive guidelines

One look: Material 3 Expressive with the Wallet scheme (lapis blue, one terracotta accent, near-neutral surfaces) and Google Sans Flex.
`MaterialTheme` is the source of truth. The legacy `UI.colors`, `UI.typo` and `UI.shapes` are aliases of it. Do not use them in new or rewritten code.
Reference screens: `HomeTab`, `HomeHero`, `MoreTab`, `AccountsTab`, `TransactionCard`.

## The idea

1. Each screen has one big number or one big title. It is the largest thing on the screen. Everything else is quiet.
2. Rows of one topic form one connected group. Groups are separated by space and a title, not by lines or boxes in boxes.
3. Color carries meaning. The brand block (`hero`) appears at most once on a screen.
4. Shape carries meaning too: see `IconShapes`.
5. Motion explains where something comes from. Specs come from `MaterialTheme.motionScheme`. No looping decoration. See [Motion](#motion).

## Color roles

| Meaning | Role |
|---|---|
| The number the screen is about | `colorScheme.hero` / `onHero`, second chart color on it `heroAccent` |
| Primary action, selected | `primary` / `primaryContainer` |
| Income | `colorScheme.income` / `incomeContainer` / `onIncomeContainer`, amount with a leading `+` |
| Expense | `onSurface` (amount), `userColor(outline)` (icon) |
| Transfer | `userColor(secondary)` (icon), `onSurface` (amount) |
| Upcoming, near a limit | `colorScheme.warning` / `warningContainer` |
| Overdue, delete, over a limit | `error` / `errorContainer` |
| Secondary text and icons | `onSurfaceVariant` |
| Screen / row or card / raised | `surface` / `surfaceContainerLow` / `surfaceContainerHigh` |

- Always pair a container with its own `on…` color. For a color the user picked (account, category, loan), fill with `userColor(color)` and draw the icon in `OnUserColor`: icons are always white, and `userColor` darkens a color that is too light for them. Bars and charts use `userColor` too, so they match the icon.
- A user color fills an icon shape or a chart part. It never fills a whole card, bar or screen.
- Never write a hex color, `White`, `Black`, `Gray`, `Ivy`, `Green` or `Red` in a screen.
- No gradients, glow or colored shadows.
- Blur is only for what floats over scrolling content: the dock, the top bar and the page behind the add menu. Use `Modifier.backdropBlur`. It is solid before Android 12.

## Components

| Need | Use |
|---|---|
| Frame of a screen opened over the tabs | `WalletScaffold` (large title that collapses, `BackButton`) |
| Rows, settings, transactions | `GroupedListItem` in a `Column`/`LazyColumn` with `GroupedListArrangement`, title `GroupTitle` |
| On/off row | `GroupedSwitchItem` |
| Icon of an account / category / feature | `AccountIcon`, `CategoryIcon`, `ShapedIcon` |
| Nothing to show / loading | `EmptyState`, `LoadingState` |
| Main tabs and adding an entry | `BottomBar`: a floating dock with the add button beside it. The icon of the selected tab is filled: every tab has an outlined and a filled drawable |
| Main action of a screen | `FloatingActionButton`, `ExtendedFloatingActionButton`, or one full-width `Button` (56dp) at the bottom |
| Other actions | `FilledTonalButton`, `OutlinedButton`, `TextButton`, `IconButton`, always with `shapes = ButtonDefaults.shapes()` / `IconButtonDefaults.shapes()` |
| Two to four exclusive options | connected button group: `ToggleButton` with `ButtonGroupDefaults.connected…ButtonShapes()` |
| Filters and tags | `FilterChip`, `AssistChip`, `InputChip` |
| Text input | `OutlinedTextField` with a label |
| Sheets | `IvyModal` (it wraps `ModalBottomSheet`) |
| Confirm | `AlertDialog` |
| Level against a limit | `LinearWavyProgressIndicator` with `waveSpeed = 0.dp` |
| Parts of a whole | row of 12dp round bars with 4dp gaps, as in `HomeHero`. A ratio bar always has a text label (`SpentOfIncome`) |

Expressive APIs need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.

## Type and layout

- Big number: home tab `displayMediumEmphasized`, other hero blocks `headlineLargeEmphasized` (`AmountHero`), without a block `displaySmallEmphasized`. Tab title `headlineSmallEmphasized`, group title `titleSmall`, row title `bodyLargeEmphasized`, row amount `bodyLargeEmphasized` or `titleMediumEmphasized`, secondary text `bodyMedium`, labels `labelLarge`.
- Weight comes from the emphasized styles. Do not set `fontWeight`. Sentence case only: no ALL CAPS, no emoji.
- Amounts read "amount CURRENCY" and use `FitAmountText`: tabular digits, and it shrinks instead of cutting the number.
- Short amounts come from `shortenAmount` with their currency. Rupiah reads `10 jt`, `460 rb`, `3 M`, `2 T` in every language.
- Side margin 16dp. Gaps 4, 8, 12, 16, 24dp. Corners come from `MaterialTheme.shapes`: hero `extraLargeIncreased` on the home tab and `extraLarge` elsewhere, card `extraLarge`, tile `largeIncreased`.
- Touch targets are at least 48dp. Every icon-only button has a `contentDescription` from `strings.xml`.
- Long names use `maxLines` with `TextOverflow.Ellipsis`. An amount is never cut.
- Content is at most 640dp wide on large screens. `IvyUI` does this for every screen.
- Screens draw edge to edge. Bottom content respects the navigation bar and the keyboard.
- Lists pass the scaffold insets as `contentPadding = innerPadding + PaddingValues(...)`, so rows scroll under the system bars.
- Icons are 24dp in lists and 18dp in buttons and chips.
- Counts come from plurals (`R.plurals.transactions_count`), never from a joined string.

## Sheets

- `IvyModal` content has 24dp side padding. `ModalTitle` already includes it.
- Rows in a sheet are `GroupedListItem` with `groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh)` and 16dp side margin.
- To focus a field when a sheet or screen opens, use `FocusOnStart(focusRequester)`. An earlier `requestFocus()` misses the focus ring.

## Navigation

`NavigationRoot` gives each screen its own `ViewModelStore` and clears it when the screen leaves. Legacy screens share the activity store.

## Motion
- A row, card or button that opens a screen grows into it. Put `Modifier.containerTransform` on it and give the screen the same `containerKey`. Every other screen slides in from the edge, opaque, so texts never overlap.
- A screen shows its frame and the data it already has from the first frame. A spinner appears only when loading takes long.
- Screens share view models. A screen must never show the state of another one while it opens or closes.
- List items use `listItemMotion()` with stable keys, custom buttons use `pressScale()`, and chart bars use `animatedLevel()`.
- Read animated values while drawing (`graphicsLayer`, `drawBehind`), not in composition.
- Entrance animations start settled when `LocalInspectionMode` is on, so screenshot tests show the final state.
