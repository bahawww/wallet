# UI guidelines (2.0)

`MaterialTheme` is the source of truth. The names below that Material does not have are extensions of it in `com.ivy.design.system` (`WalletColors.kt`, `WalletTextStyles.kt`). The legacy `UI.colors`, `UI.typo` and `UI.shapes` are aliases. Do not use them in new or rewritten code.
Reference screens: `HomeTab`, `AccountsScreen`, `TransactionsScreen`, `MoreTab`.

## The idea

1. Each screen has one skeleton: a bar, one big number or one title, then cards. Everything else is quiet.
2. Delete text that repeats what is visible. No subtitles, no helper text, no badge that is always there.
3. Only Beranda has a colored area: one solid blue panel with paper grain and white content, from the top to the end of its chart. Every other screen is neutral.
4. Color explains a chart, or marks income, an error or the chosen option. Icons are solid and neutral.
5. The whole row is the button. Nothing moves when a value changes.

## Color roles

| Meaning | Role |
|---|---|
| Screen / card / sheet and menu | `surface` / `surfaceContainerLow` / `sheet` |
| Text / secondary text | `onSurface` / `onSurfaceVariant` |
| Chosen option, tab or chip | `active` / `onActive` |
| Chips, neutral buttons, keypad keys | `chip` |
| Main action | `primary` / `onPrimary` |
| Icon circle | `iconCircle` / `onIconCircle` |
| Lines between rows, tracks of progress bars | `divider`, `track` |
| Blue panel / its text, labels, line, dots | `hero` / `onHero`, `onHeroVariant`, `heroAccent`, `heroDots`. Inside `OnBluePaper` the usual roles are white |
| Charts: spending, area below, average, income | `spending`, `belowSpending`, `usualSpending`, `incomeLine` |
| Parts of the total balance | `partOfTotal(index)`, four neutral tones |
| Income | `income`. Expenses are `onSurface`, transfers are `onSurfaceVariant` without a sign |
| Upcoming, near a limit / overdue, delete, over a limit | `warning` / `error` |

- A color that the user picked goes through `userColor(color)`, and only where it explains a chart on the same screen.
- Never write a hex color, `White`, `Black` or `Gray` in a screen. No gradients, glow or colored shadows.
- Blur is only for what floats over scrolling content: the tabs, the top bar and the page behind the add menu. Before Android 12 these are solid.

## Components

| Need | Use |
|---|---|
| Frame of a tab / of a screen over the tabs | `TabScaffold` / `WalletScaffold`. Both have the blurred `TopBar` |
| The number that the screen is about | `NumberHeader` |
| Card / rows of a card | `WalletCard` / `GroupedListItem`, title `GroupTitle` |
| On/off row | `GroupedSwitchItem` |
| Blue panel | `Modifier.bluePaper()` with `OnBluePaper` |
| Icon of an account / category / feature | `AccountIcon`, `CategoryIcon`, `IconCircle` |
| Parts of a whole | `PartsStrip` |
| Two to four exclusive options | `ConnectedChoice` |
| Chips: opens a choice / small action in a bar / option / active filter | `ChoiceChip` / `ActionChip` / `OptionChip` / `RemovableChip` |
| Main action / other actions | one full-width `PrimaryButton` / `NeutralButton`, `NeutralIconButton` |
| Tabs and the add button | `WalletFrame` owns them, above all screens. A screen never draws its own. The button is round, and wavy only while its menu is open |
| Sheets | `IvyModal`. Its rows use `onSheet = true` |
| No transaction at all / nothing to show / loading | `FirstTransactionRow` / `EmptyState` / `LoadingState` |
| Line charts | `LineChart`: hold, then drag to read. A quick swipe still changes the tab. Shapes may be softened with `softTotal` and `softDays`, shown numbers never |
| White status bar icons over a dark area | `DarkBelowStatusBar` |

## Type and layout

- Styles: `tabTitle`, `screenTitle`, `bigNumber`, `cardNumber`, `pairNumber`, `numberLabel`, `rowTitle`, `rowDetail`, `rowAmount`, `rowValue`, `action`. Do not set `fontWeight`. Sentence case only.
- Large text uses `growsLess()`, so a large font size does not push everything else away.
- Amounts use `FitAmountText`: tabular digits, and it shrinks instead of cutting the number. An amount is never cut.
- Short amounts come from `shortenAmount`. Rupiah reads `10 jt`, `460 rb`, `3 M`, `2 T` in every language.
- Side margin 16dp, text of a header or a group title 24dp. Cards have `CardRadius`.
- Every screen fits 360dp with a font scale of 1.3, and right-to-left.
- Touch targets are at least 48dp. Every icon-only button has a `contentDescription` from `strings.xml`.
- Content is at most 640dp wide on large screens. `IvyUI` does this for every screen.
- Lists pass the scaffold insets as `contentPadding`, so rows scroll under the bars.
- Counts come from plurals (`R.plurals.transactions_count`), never from a joined string.
- To focus a field when a sheet or screen opens, use `FocusOnStart(focusRequester)`. An earlier `requestFocus()` misses the focus ring.

## Navigation

`NavigationRoot` gives each screen its own `ViewModelStore` and clears it when the screen leaves. Legacy screens share the activity store.

## Motion

- Everything that moves uses `movement()`: one curve, no bounce. Material components get the same curve from `WalletMotion`. Only position and opacity change, so nothing is measured again.
- A page comes in from the end while the one below moves back a little. A screen with `rises` (a new transaction or planned payment) comes from the bottom. Back is the same movement in reverse, and the list is where it was. `NavigationRoot` does all of it, so a screen has no entrance animation of its own.
- The tabs and the add button stay on the display while the pages below them change.
- A new tap replaces the running animation. Nothing waits for an animation to end.
- Charts are drawn once per start of the app, see `rememberChartDrawing`.
- A screen shows its frame and the data it already has from the first frame. A spinner appears only when loading takes long.
- Screens share view models. A screen must never show the state of another one while it opens or closes.
- List items use `listItemMotion()` with stable keys.
- Read animated values while drawing (`graphicsLayer`, `drawBehind`), not in composition.
- Animations start settled when `LocalInspectionMode` is on, so screenshot tests show the final state.
