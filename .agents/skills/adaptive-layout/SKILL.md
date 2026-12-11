---
name: adaptive-layout
description: Rules every Katari screen follows so it works at any window size and through folding: where window facts come from, which kit layout types build a screen, insets, state that survives a fold, and the five windows to check. Use whenever UI work in Katari adds or changes a screen, tab, pane, list, grid, sheet, dialog, menu, app bar or navigation, and when `checkUiKitBoundaries` reports an adaptive-layout violation.
---

# Adaptive layout rules

Katari runs on phones, tablets, foldables, resizable windows and desktop windows. A book-style foldable shows a narrow portrait screen folded and a wide, nearly square one unfolded, both portrait, and switches between them while a screen is open. These rules let one screen work in all of them without per-screen fixes. The UI kit (`presentation-core`, `app.katari.presentation.kit`) owns every decision below; a screen supplies content and behaviour. They extend the `ui-kit` skill, which says how to find and use the kit's components.

## 1. Window facts come from the kit only

- Read the window through `currentWindowLayout()` (`kit/window/WindowLayout.kt`): `width` (`WindowWidth.Compact` < 600 dp, `Medium` < 840 dp, `Expanded` < 1200 dp, `Large` < 1600 dp, `ExtraLarge`), `isShort` (< 480 dp tall), `fold` (a `WindowFold`, with its position and whether it's half-open), `usesSideNavigation`, `usesSidebar` and `usesTwoPanes`. The Tablet UI setting ("Never") is already applied to them.
- Never read `LocalConfiguration`'s size or orientation, `LocalWindowInfo`, `Configuration.ORIENTATION_*`, display metrics or `WindowInfoTracker` outside the kit. Orientation says nothing about the room a screen has: folded and unfolded are both portrait.
- Never choose a layout from a width you measured (`BoxWithConstraints` plus a breakpoint). If a kit type should adapt, change the kit type.

## 2. Screens are built from the kit's layout types

| Job | Kit type |
|---|---|
| A screen: bars, FAB, snackbars, insets, room for the floating dock | `kit/navigation/Scaffold` |
| How wide the screen's content may grow | `Scaffold(frame = …)` with a `kit/layout/ScreenFrame`: `Rows` (the default: one column of rows, 640 dp), `ListDetail` (`TwoPanes` where the window holds them), `Wide` (card flows, up to 1600 dp), `Covers` (cover grids: all the room beside the dock, since a grid only adds columns), `Window` (web pages, pictures, shells around other screens). The frame is centred beside the dock; the app bar's contents, the kit layouts below and the FAB line up with it, so never centre or cap content yourself. The content padding holds only the room above and below the content: pass it on whole, or add to it with `+` |
| A vertical list of rows (row group cards, history, sources, settings) | `kit/layout/RowList`, with `RowListHeader` for a search field or other control that stays above it: rows capped at 640 dp, at the frame's start edge (a `Rows` frame is exactly that wide), with a scroll indicator while scrolling; `fastScroll = true` makes it a draggable thumb for long lists (`fastScrollTopPadding` when the first row runs under a transparent bar); `columnInset` in its scope lets a backdrop behind the first rows bleed to the list's edges. A list of row groups that may sit side by side (sources, extensions; not ordered lists such as history or settings) sets `wrapGroups = true`: once its frame holds two 400 dp columns, the rows `rowGroupItems` adds wrap into lines across each group's card and headers span the frame |
| A grid of entry covers | `kit/layout/CoverGrid` with `GridCells` from `kit/layout/coverGridCells(coverSize, wideCovers)` and the screen's `rememberCoverSizing`, so the person can resize covers on the grid; the column count follows the user's Cover size, which the kit scales up in Large and Extra-large windows so covers stay large beside a desktop screen. Never a fixed count or orientation |
| An entry's cover in a row, shelf or migration list | A shelf of search results or related entries takes `kit/layout/coverShelfWidth(coverSize)`; other covers take their size from `LibraryMetrics`, `BrowseMetrics` or `StatisticsMetrics` (named at phone size) multiplied by `kit/content/entryCoverScale()`, the scale grids use; never a fixed dp |
| Covers a phone shows one to a line (the comfortable list display mode) | `GridCells` from `kit/layout/coverListCells()`: covers 320 to 480 dp wide, one on a phone, side by side in wider windows; never `RowGridColumn`, which would leave one cover taller than the window |
| Entries shown as rows through a grid (list display modes) | `kit/layout/RowGridColumn(contentPadding) { columns, padding -> … }` around a `CoverGrid`: one column, placed like `RowList` |
| Cards of varying height (global search sources, statistics) | `kit/layout/CardFlow`: as many columns as keep each card 320 to 480 dp wide, one on a phone, or at most `maxColumns` where its sections are too short to fill more (the statistics dashboard shows two, and its cards widen to share the width); a wide card spans with `StaggeredGridItemSpan.FullLine`. Row group and dashboard cards bring their own side margin and gap, so the flow adds none. A dashboard's headline tiles go in `kit/layout/DashboardTiles`: one line where they fit, two to a line otherwise |
| Actions or chips that may not fit on one line | `ActionButtonRow` wraps onto more lines on every width, so an entry's actions all show at once; `ChipRow(wrap)` scrolls sideways in compact windows and wraps where the pane has room |
| List and detail side by side | `kit/layout/TwoPanes`, when `usesTwoPanes`: splits on a vertical fold; otherwise a start pane that widens with the window class beside an end pane of rows (at most 640 dp), centred together; start pane clear of the side dock. Its screen uses the `ListDetail` frame |
| Sheet, dialog, menu, selection actions | `Sheet`, `Dialog`, `DropdownMenu`, `SelectionActionBar`: each picks its own form (side sheet in medium windows, a centred panel from expanded windows on, as wide as its `frame` asks, one half of a half-open fold, floating selection pill from Medium). Every floating surface (sheets, dialogs, popovers, side and floating panels) takes its width from the window class in `kit/window/SurfaceWidths`; change a width there, never in the surface or the screen |

A raw `LazyColumn`, a `GridCells` or `StaggeredGridCells` built outside the kit, or a hand-built pane split is a structure of your own; use the type above or add one to the kit.

## 3. Navigation

- The home destinations float in one dock at the bottom in Compact windows (inside `HomeScreen`) and at the start edge in Medium ones; from Expanded windows on (`usesSidebar`) they are a full-height `Sidebar`. The side dock and the sidebar sit beside every screen of the root navigator (`ui/home/navigation/HomeSideNavigationHost`). Screens get the room through the kit `Scaffold`; don't pad for it.
- Content that fills the whole window rather than sitting beside the dock (an immersive view, a story, onboarding, the web view, the desktop readers and player) is built in the kit's `FullWindowContent`: the docks step aside by themselves while it shows, so a screen never asks for that separately. Any view that draws edge to edge goes in it.
- A screen or home tab that keeps its layout but takes the window for a while calls `HideDocks(hidden = …)`; one with a selection calls `HideDocksForSelection(selecting = …, onEndSelection = …)`, which hides the floating docks but keeps the sidebar, whose pages end the selection.

## 4. Insets

- The kit pads for system bars, the camera cutout and the dock. Backdrops and artwork run edge to edge (`ArtworkBackdrop(bleed = …)`), and only content is inset.
- The room on a screen's sides (system bars, cutout, side dock and the frame's margins) never reaches the screen: the `Scaffold` keeps it out of the content padding, and the kit's layouts (`RowList`, `RowListHeader`, `CoverGrid`, `RowGridColumn`, `CardFlow`, `TwoPanes`, `EmptyScreen`, `LoadingScreen`, `NoResults`) keep clear of it themselves. Content that isn't one of them, such as a page laid out as one column, tabs above a pager or a button over a list, goes in `kit/layout/FramedContent`, or `FramedScrollColumn` when it scrolls as one column whose artwork bleeds to the edges; kit layouts inside it don't keep clear of the room again.
- Rows under an app bar in the same top bar (filter chips, a summary line) go in `AppBarExtension`, which insets them like the bar's own contents: system bars, cutout and side dock.
- Don't add hand-picked padding for bars or cutouts, and don't consume insets a sibling pane still needs.

## 5. The window changes while the screen is open

`MainActivity` handles size changes in place (fold, unfold, resize, multi-window), so the composition survives, but anything composed from scratch must not reset state.
- Keep open state (dialogs, sheets, selections, search text, scroll) in the view model or `rememberSaveable`.
- Close things only on real events observed where they happen (a profile switch in the view model), never in a `LaunchedEffect` keyed on a value that is simply read again on recomposition.
- Don't cache window facts at screen creation; read them where they are used.

## 6. Check on five windows

Before calling UI work done, look at it in each of these, on a foldable device or a foldable or resizable emulator, and a desktop window for the last:

| Window | What it catches |
|---|---|
| Compact portrait (a phone, or a foldable folded) | the bottom dock, bottom sheets, single panes |
| Short and wide (a phone or folded foldable in landscape) | `isShort` layouts, the side dock beside a low window, a side cutout |
| Expanded (a tablet, or a foldable unfolded) | the sidebar on pushed screens and during a selection, two panes on the fold, sheets as centred panels, centred row lists |
| Half-open book posture | dialogs and sheets kept to one half, nothing important across the bend |
| Extra-large (a desktop window maximised, 1600 dp and wider) | the screen frame: title, tabs, content and main action share one edge; no row or card stretched across the window; grouped rows and cards gain columns, and cover grids fill the window with larger covers |

Also change the window while a sheet, dialog, selection and search are open, by folding or resizing: each must stay open.

## Enforcement

`checkUiKitBoundaries` (runs with `spotlessCheck`) checks Compose files outside `presentation-core` and names this skill in its messages. It rejects:
- window size and orientation reads: `orientation`, `screenWidthDp`, `screenHeightDp` or `smallestScreenWidthDp` from `LocalConfiguration`, `Configuration.ORIENTATION_*`, `LocalWindowInfo`, `WindowInfoTracker` and display metrics (locale, `uiMode` and other configuration reads still pass);
- `LazyColumn`, `FastScrollLazyColumn` and `ScrollbarLazyColumn`;
- `GridCells` and `StaggeredGridCells` `Fixed`, `Adaptive` and `FixedSize`;
- `LazyVerticalGrid` and `LazyVerticalStaggeredGrid`;
- reading a padding's sides (`calculateStartPadding`, `calculateEndPadding`, `calculateLeftPadding`, `calculateRightPadding`).

Run `./gradlew spotlessCheck` before committing UI work.
