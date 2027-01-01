---
name: ui-kit
description: How Katari UI is built from the presentation-core kit — finding the kit component for a job by its doc comment before writing any, picking text, colour and emphasis by role, containers by job, and adding to the kit when it lacks something. Use whenever work in Katari writes or changes Compose UI (a screen, sheet, dialog, menu, row, card, control or any composable, including a bug fix inside one), adds to `presentation-core`, or when `checkUiKitBoundaries` reports a violation.
---

# UI kit

`presentation-core` is the UI kit (`app.katari.presentation.kit`). Three owners share the UI, and each thing belongs to one of them:

- **The kit** owns whatever has to change with the window, the theme or the input device, and whatever two features share: bars, how lists scroll and are framed and grouped, sheets, dialogs, menus, rows, buttons, anything pressable, and the scales for colour, text, spacing and size.
- **A feature** owns what it shows and how that is arranged inside a kit container, including drawings only it has, such as the statistics charts. What only one feature uses lives with that feature, built from kit parts, with the sizes of its own drawings in one `…Metrics.kt` file. When a second feature needs it, it moves to the kit, or to `features/entry-ui` when it is about library entries, such as their covers, badges and categories.
- **A rendering engine** (book typesetting, manga pages, the video picture) lays out what it shows from its content and the reader's settings. Its toolbars, sheets and menus are screens like any other.

So a screen's structure (bars, list frames, headers, sections, where the main action sits) comes from the highest-level kit component made for that job. Putting that structure together again from smaller kit parts bypasses the kit, even when every part is the kit's.

For window sizes, panes, lists, grids and folding, also follow the `adaptive-layout` skill.

## 1. Find the component before writing UI

1. **Search the kit's doc comments for the job.** Every public kit composable has one that says what it does, where it is used and what to use instead. Search by what the UI does (warning, figures, banner, choice, wait, empty) and by two or three other words for it, not by the name you would give the component: the kit's name is often a different one (`DashboardTiles`, not `TileRow`; `NoticeCard`, not `WarningBanner`).

   ```sh
   grep -rniE '^ */?\*.*(warning|notice|problem)' core/presentation-core/src/commonMain/kotlin/app/katari/presentation/kit
   ```

   Then read the whole comment of each likely one. What shows an entry's covers, such as a cover grid's cells or the category dialog, is in `features/entry-ui`.
2. **See it in the gallery** (`tools/ui-kit-gallery`), which shows every component in its states. Its story under `stories/`, found by the component's name, is also how to call it. `./gradlew :tools:ui-kit-gallery:capture -Pstories=<story id>` draws it into the tool's `build/captures` without a display, in light and dark, with large text and right to left, worked by touch and with a mouse; `:run` opens it in a window.
3. **Open an existing screen of the same kind** (another settings screen, sheet, picker, dashboard) and follow how it uses the kit.
4. **Write only content and behaviour outside the kit.** A local composable that maps a domain value onto a kit component's parameters is fine, such as an engine status turned into a `StatusPill`'s text and tone, and so is one that arranges what only this feature shows. One that rebuilds a frame, row, tile, banner or button the kit has is not.
5. **A component you find elsewhere in the app is not precedent.** Check it against the kit; if it duplicates a kit component, use the kit one (and replace the duplicate when the change touches it).
6. **Only when no component fits, add to the kit** (section 3). Say in your reply which components you considered and why none fits.

## 2. Picking what the kit offers

- **Text** by its job: `Text(role = TextRole.…)`. A null role takes the enclosing kit component's style.
- **Colour** by role: `tone = ContentTone.…` for content, `SurfaceContainer.…` for fills. Code that draws (charts, markup, schematics) reads its colours from `KatariTheme.chart` or `KatariTheme.markup`.
- **Emphasis** by colour role or `enabled`, never alpha.
- **Pressing** is part of the kit's rows, cards and buttons. Something a feature arranges itself takes `Modifier.pressable`, which brings the hand cursor.
- **Spacing and sizes** from `KatariTheme.spacing` and `KatariTheme.sizes`, or a kit component's parameters.
- **Motion** from `KatariTheme.motion`: `move()` for what moves or changes size, `moveSmall()` for a small part such as a label or an arrow, `fade()` for fades and colours. Items of a lazy list or grid take `itemMotion()`. Only what follows a finger, a clock or a page has a timing of its own.
- **Rows** come from the kit `list` package and pick their control from `LocalRowDensity` (a switch on screens, a checkbox in sheets).
- **Sheets, dialogs, menus, app bars and empty states** have one kit component each.
- **A rounded or raised container** is the kit component named for its job (`Card`, `GroupCard`, `NoticeCard`, `OverlayPill`, `OverlayPanel`, `ArtworkTile`, …), not a `Surface` with a chosen shape. A plain `Surface` is for a fill without a shape, such as a full-screen background.
- **Lines and labels between content**: the kit's plain dividers and section header are internal. Rows are split by their row group and sections by the gap between cards; any other line or label is the kit component named for it (`RowGroupHeader`, `RowGroupSubheader`, `RowGroupSeparator`, `PaneDivider`, `MarkerLine`, `DropdownMenuDivider`, `DialogScrollEdges`, `ButtonGroupDivider`).
- **Direction**: the app runs right to left in a language such as Arabic, with English titles and numbers in between.
  - Place from start to end, never by left and right. A drawing isn't mirrored by itself: draw it in `drawFromStart { }` or under `Modifier.drawnFromStart()`. An icon that points along the line, such as an arrow or a chevron, is added only to the icon pack's `autoMirroredRounded` folder.
  - What has sides of its own, such as a timeline, goes in `MediaDirection`, and what opens where the pointer is takes `Modifier.atPoint`.
  - Make a line of parts with `joinToLine`, `joinToNames` or `joinToSteps` (`tachiyomi.i18n.text`), and a sentence with a string's placeholders. A part drawn by itself beside others takes `setApart()`.
  - Write numbers and dates in `formatLocale()`.
  - Look at the captures that run right to left, and for a drawing of a feature's own, at its screen with the app in such a language.
- **Pagers** are the kit's `HorizontalPager` and `VerticalPager`, which turn one page per wheel notch or touchpad swipe. Only the readers in `entry-interactions` turn their own pages.

## 3. Adding to the kit

When two features need something the kit lacks, or it has to follow the window, theme or input device, add it to the matching kit package as a semantic component, parameter or token:

- Parameters say what something is, not how it looks: enums such as `ButtonStyle` or `StatusTone`, never colour, shape or text-style parameters.
- Values that come from data, such as user-picked or document colours, go through the narrow content APIs in `kit/content` and `kit/theme`.
- Name the component after its job, with a doc comment that starts with the job in the words someone would search for, gives an example of where it is used, and names the component to use instead where another is easily meant. Components are only found by it, so `checkUiKitBoundaries` fails while a public kit composable has none.
- Give it a story in the gallery (`tools/ui-kit-gallery/src/main/kotlin/app/katari/tools/uikitgallery/stories`), in every state it has, named in the story's list of what it shows. A new state or variant of a component goes in its story too. Capture the story and look at the pictures: text cut off, colours that don't read and edges that don't line up show there first. For a change that may reach other components, run `:tools:ui-kit-gallery:captureBefore` ahead of it and `compareCaptures` after it, which lists the pictures that changed and puts the changed parts in `build/captures-changed`. `checkUiKitBoundaries` fails while a component has no story; one that draws nothing by itself goes in `DRAWS_NOTHING` in `UiKitStoryRules.kt` instead.
- Replace the local copies the new component stands for in the same change, so they don't stay around as precedent.

## Enforcement

The compiler keeps Compose Material and the kit's own colours and shapes out of reach outside `presentation-core`. `checkUiKitBoundaries` covers what it can't, and runs with `spotlessCheck` (not with `spotlessApply` or `verifyTests`, so run `./gradlew spotlessCheck` before committing UI work). Outside `presentation-core` it rejects:

- names only the kit may use: raw `Dialog` and `Popup`, Compose's pagers, `BasicText`, `clickable` and its siblings, and the window reads, lists and grids listed in the `adaptive-layout` skill;
- placing by left and right (`absoluteOffset`, `AbsoluteAlignment`, `TextAlign.Left`) and `LocalLocale`;
- sizes and colours typed into a screen: `12.dp`, `Dp(12f)`, `Color(0xFF…)`, `Color.Red`. A feature's `…Metrics.kt` file may hold sizes.

Inside and outside the kit it rejects:

- an animation that names no motion, such as a bare `fadeIn()`, and Compose's own `animateItem`: both would quietly move with Compose's springs instead of the app's;
- a line of parts glued together with `joinToString(" · ")` or `"$title · $author"`, and a number formatted without a locale: both look right until the app runs right to left.

The directories of the rendering engines, listed in `UiKitBoundaryCheck.kt`, may type sizes and colours, page and handle presses themselves.

Look for the rest yourself when you review UI work: corner shapes, shadows and alphas a screen picks, and structure the kit already has.

Inside the kit, it checks that every public composable has a doc comment and a story in the gallery.
