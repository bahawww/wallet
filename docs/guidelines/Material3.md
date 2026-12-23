# Material 3 Expressive guidelines

One look: Material 3 Expressive with the Wallet scheme (lapis blue, one terracotta accent, near-neutral surfaces) and Google Sans Flex.
`MaterialTheme` is the source of truth. The legacy `UI.colors`, `UI.typo` and `UI.shapes` are aliases of it. Do not use them in new or rewritten code.
Reference screens: `HomeTab`, `HomeHero`, `MoreTab`, `AccountsTab`, `TransactionCard`.

## The idea

1. Each screen has one big number or one big title. It is the largest thing on the screen. Everything else is quiet.
2. Rows of one topic form one connected group. Groups are separated by space and a title, not by lines or boxes in boxes.
3. Color carries meaning. The brand block (`hero`) appears at most once on a screen.
4. Shape carries meaning too: see `IconShapes`.
5. Motion comes from the components (press shape morph, `MaterialTheme.motionScheme`). No looping decoration.

## Color roles

| Meaning | Role |
|---|---|
| The number the screen is about | `colorScheme.hero` / `onHero`, second chart color on it `heroAccent` |
| Primary action, selected | `primary` / `primaryContainer` |
| Income | `colorScheme.income` / `incomeContainer` / `onIncomeContainer`, amount with a leading `+` |
| Expense | `onSurface` (amount), `surfaceContainerHighest` (icon) |
| Transfer | `secondaryContainer` (icon), `onSurface` (amount) |
| Upcoming, near a limit | `colorScheme.warning` / `warningContainer` |
| Overdue, delete, over a limit | `error` / `errorContainer` |
| Secondary text and icons | `onSurfaceVariant` |
| Screen / row or card / raised | `surface` / `surfaceContainerLow` / `surfaceContainerHigh` |

- Always pair a container with its own `on…` color. For a color the user picked (account, category), use `contentColorOn(color)`.
- A user color fills an icon shape or a chart part. It never fills a whole card, bar or screen.
- Never write a hex color, `White`, `Black`, `Gray`, `Ivy`, `Green` or `Red` in a screen.
- No gradients, glow, colored shadows or blur.

## Components

| Need | Use |
|---|---|
| Frame of a screen opened over the tabs | `WalletScaffold` (large title that collapses, `BackButton`) |
| Rows, settings, transactions | `GroupedListItem` in a `Column`/`LazyColumn` with `GroupedListArrangement`, title `GroupTitle` |
| On/off row | `GroupedSwitchItem` |
| Icon of an account / category / feature | `AccountIcon`, `CategoryIcon`, `ShapedIcon` |
| Nothing to show / loading | `EmptyState`, `LoadingState` |
| Main action of a screen | `FloatingActionButton`, `ExtendedFloatingActionButton`, or one full-width `Button` (56dp) at the bottom |
| Other actions | `FilledTonalButton`, `OutlinedButton`, `TextButton`, `IconButton`, always with `shapes = ButtonDefaults.shapes()` / `IconButtonDefaults.shapes()` |
| Two to four exclusive options | connected button group: `ToggleButton` with `ButtonGroupDefaults.connected…ButtonShapes()` |
| Filters and tags | `FilterChip`, `AssistChip`, `InputChip` |
| Text input | `OutlinedTextField` with a label |
| Sheets | `IvyModal` (it wraps `ModalBottomSheet`) |
| Confirm | `AlertDialog` |
| Level against a limit | `LinearWavyProgressIndicator` with `waveSpeed = 0.dp` |
| Parts of a whole | row of 12dp round bars with 4dp gaps, as in `HomeHero` |

Expressive APIs need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.

## Type and layout

- Big number `displayMediumEmphasized` / `displaySmallEmphasized`, tab title `headlineSmallEmphasized`, group title `titleSmall`, row title `bodyLargeEmphasized`, row amount `bodyLargeEmphasized` or `titleMediumEmphasized`, secondary text `bodyMedium`, labels `labelLarge`.
- Weight comes from the emphasized styles. Do not set `fontWeight`. Sentence case only: no ALL CAPS, no emoji.
- Amounts read "amount CURRENCY" and use `FitAmountText`: tabular digits, and it shrinks instead of cutting the number.
- Side margin 16dp. Gaps 4, 8, 12, 16, 24dp. Corners come from `MaterialTheme.shapes`: hero `extraLargeIncreased`, card `extraLarge`, tile `largeIncreased`.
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
