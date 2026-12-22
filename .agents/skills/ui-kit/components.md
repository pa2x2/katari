# Kit components by job

Every public composable in `app.katari.presentation.kit`, found by the job it does. Search this file for what the UI does, not for a name. Each component's doc comment in `presentation-core` has the details and its parameters.

The Component column holds only kit composables, in backticks; `checkUiKitBoundaries` checks it against the kit in both directions, so a new kit composable gets its row in the same change.

## Screens and bars

| Job | Component | Notes |
|---|---|---|
| A screen: bars, floating action, snackbars, insets, room for the dock, how wide content grows | `Scaffold` | Pick the content width with its `frame` (see `adaptive-layout`). The screen's main actions, such as Restore or Save, go in `actions` as `ScreenAction`s, the main one last: a bottom bar that stacks them when a label doesn't fit, or the end of the `AppBar` in a short window. Never a `BottomActionBar` of buttons by hand |
| A screen's top bar, with an action mode while items are selected | `AppBar`, `AppBarTitle`, `UpButton` | `UpButton` takes another icon where "up" closes something, such as a full-screen editor |
| The bar's actions: icons with tooltips, the rest in one "More" menu | `AppBarActions`, `AppBarAvatarButton` | The avatar button ends the actions, such as the active profile; an action's `spin` turns its icon while its work runs, or only its `arrows` over a still icon, such as sync's cloud; `showsProgress` for a title that follows work under way, which accessibility services read as it was moments ago |
| Filter chips or a summary line under the app bar, in the same top bar | `AppBarExtension` | Filled like the bar (`actionMode` for a bar in action mode); never a `Surface` or row of your own under the bar |
| The bar of a screen that exists to be searched (Library, History, Browse, a catalog): a search field in the title's place | `SearchAppBar` | Up, Back and a second Esc close the search on a home tab |
| An app bar that turns into a search field | `SearchToolbar`, `searchAppBarAction` | The action opens it and folds into ⋮ like any other |
| A full-screen viewer's controls along its top or bottom edge, such as a reader's title bar or its slider and tools, or the player's | `ViewerPanel` | Every viewer's top and bottom panels share its placement, across the window's width, so their edges line up; an `AppBar` or `SearchToolbar` inside draws no fill of its own. `attached` floats a pill on its inner side at its width, such as a return pill or Search all chapters; panels follow the theme, opaque over pages and see-through over video (`backdrop`), where a soft rim of its opaque colour around its text and controls sets them off from the picture, and the media content colours inside are the panel's own, so a timeline or volume control reads on it as over video |
| Something that stands in for a viewer panel or lines up with its edge, such as a locked player's lone Unlock or a skip button over the bottom panel's end | `ViewerPanelArea` | The room a `ViewerPanel` along that edge takes, without drawing the panel |
| What a full-screen viewer shows in place of its picture while it has none, such as the player's loading or problem screen | `ViewerStandIn` | Follows the theme as `ViewerPanel` does; the media content colours inside are its own, so controls shared with the picture's overlays read on it |
| Controls along a full-screen viewer's side, such as a reader's side slider, lined up with its panels | `Modifier.viewerSidesPadding` | The larger side inset on both sides, as `ViewerPanel` keeps |
| The screen's main action, floating | `FloatingActionButton`, `SmallFloatingActionButton` | The small one is a secondary jump stacked above the main one; `loading` shows the wait indicator in place of the icon while what the action opens is still being checked |
| A control with states of its own beside the floating action, such as download beside Resume | `FloatingControl` | Holds the control, such as a `DownloadIndicator`; a plain icon action is a `SmallFloatingActionButton` |
| A prompt and its actions raised from the bottom edge, such as unsaved changes | `BottomActionBar` | Its contents line up with the screen's frame. A screen's main actions go in `Scaffold(actions)` instead |
| Actions on a selection | `SelectionActionBar`, `SelectionAction` | Raised from the bottom in narrow windows, floating from Medium |
| A screen with no app bar names itself to the window | `ReportScreenTitle` | App bars report their own title |
| A screen whose whole content is empty | `EmptyScreen` | Pon, a message and optional actions; its `EmptyReason` says whether nothing was added, nothing happened lately or nothing matched, and Pon shows it |
| A screen still loading | `LoadingScreen`, `LoadingSubject` | `message` names the step it waits on, `progress` adds a bar, `action` offers a way past the wait, `subject` shows what is being opened, such as a film's cover and title; the indicator never moves. `onMedia` over video or artwork |
| A full screen saying what was opened can't be shown | `ProblemScreen` | `ProblemCard` for a problem inside content that keeps showing |
| A screen's content, under its bars, saying something failed, such as a source that can't be reached | `ProblemContent` | Pon's error pose, an optional heading, the message and actions, the first one main. Never an `EmptyScreen` for a failure |
| A full screen that explains something and asks to accept it, such as a crash report | `InfoScreen` | Headed by a `PageArt`: an icon, or Pon for a page that speaks for Katari itself, such as the crash report |
| A guide of several pages gone through in order, such as the first-run setup | `GuideScreen` | A progress bar and "2 of 6" at the top; each page's heading slides in with its content; an optional Skip before Next |

## Navigation

| Job | Component | Notes |
|---|---|---|
| The home destinations | `FloatingDockHost`, `FloatingDock`, `FloatingDockItem` | One dock for the app; screens don't add their own |
| The home destinations down the start edge of an Expanded or wider window, labelled, with places under a destination, sections and a foot | `Sidebar`, `SidebarItem`, `SidebarSubItem`, `SidebarSectionLabel`, `SidebarFootButton` | Laid by `FloatingDockHost` at `DockPlacement.Sidebar`, such as the home's tabs, the feeds under Feeds, More's pages and the profile's menu at its foot |
| The dock's room for each screen a navigator swaps beside it, so a screen leaving in a transition keeps its layout | `DockedScreen` | Wraps each screen inside a `FloatingDockHost`, such as the root navigator's screens beside the home side dock |
| Content that fills the whole window instead of sitting beside the dock: an immersive feed, a story, a reader, the web view, a full-screen guide | `FullWindowContent` | Every dock around its screen hides while it shows, and it keeps no room for them; build any edge-to-edge view in it |
| A screen that keeps its layout but takes the window for a while, such as setup | `HideDocks` | |
| A selection whose action bar takes a floating dock's place | `HideDocksForSelection` | The sidebar stays, and picking a page from it ends the selection |
| Tabs over a fixed set of pages, such as Browse's sections or a sheet's tabs | `TabRow`, `Tab` | Close-set; where they don't fit the row scrolls and fades the edge tabs are hidden past |
| Tabs over pages the user defines, such as library categories | `PillTabRow`, `Tab` | Scrolls, fading the edge tabs are hidden past |
| Swipeable pages | `HorizontalPager`, `VerticalPager` | One page per wheel notch or touchpad swipe; never Compose's pagers |
| Which of a few swipeable pages is shown | `PageDots` | |
| A strip of letters along a list's end edge to jump through it | `IndexRail` | |
| A pill of controls floating over content, such as a feed's switcher | `FloatingToolbar`, `FloatingToolbarBox` | |
| A chip floating over a list that jumps through it, such as to new items or back to the top | `FloatingChip` | |

## Rows and row groups

| Job | Component | Notes |
|---|---|---|
| Rows grouped on a card, in a lazy list | `RowGroupItem`, `RowGroupHeader`, `RowGroupGap` | Rows keep their padding against the card's edge; `RowList` scrolls them (see `adaptive-layout`) |
| A row of a card that can be dragged to a new place in a lazy list, such as a category | `ReorderableRowGroupItem` | Lifts the dragged row out as a card of its own and keeps the card whole around the place it would drop into; the row's `ReorderHandle` takes the scope's drag modifier. Never a `ReorderableItem` around a `RowGroupItem` |
| The header above a row group card that sums the group up, such as a day of activity with its total time | `RowGroupSummaryHeader` | A line under it for a small chart or a time span; `onClick` changes what the card shows, such as the day's sessions |
| A short group of rows composed in one piece, outside a lazy list | `RowGroup` | |
| Rows straight on a panel without cards, such as a side panel's editor | `PlainRows` | |
| A label naming rows inside one card that can't split into cards | `RowGroupSubheader` | |
| A line between parts of one row group slice | `RowGroupSeparator` | |
| A note between row group cards: how the rows below are used, or a card's stand-in when it is empty | `RowGroupNote` | |
| Another way on between row group cards, such as typing a code instead of scanning it | `RowGroupAction` | A text button lined up with the cards' edge; `menu` holds a menu it opens, placed at the button; never a `Button` in a padded `Box` of your own |
| A group that opens and closes, such as a volume of chapters, a report section or a filter group | `CollapsibleRowGroupHeader`, `CollapsibleRowGroupSubheader` | The subheader is a row inside a card. Optional icon, `error` tone, toned summary and `actions`; `opensPage` for a group shown on a page of its own. Never a clickable row with an arrow of your own |
| The base of every row: icon, title, subtitle, trailing control | `SettingsRow` | Use a more specific row below when one fits. `opensPage` for a row that opens a page of its own, such as a Settings section, which shows an arrow; never for a row that acts in place or opens a dialog, picker or link; `expanded` for a row that opens rows under it in its card, such as the changes behind a setting another device changed; `subtitleTone` for a subtitle that reports a state, such as a warning; `subtitleState` for a short state after the subtitle in its own tone, marked by a dot, such as Live on Sync's status; `iconAlert` for a row that tells of a problem its subtitle explains calmly; `showsProgress` for texts that follow work under way, such as Sync's status with a sync's percent, which accessibility services read as they were moments ago |
| Answers to the row above in the same card, such as which side of a conflict to keep | `RowActions` | The last is the proposed one and stands out; they wrap where the card is narrow |
| An on/off setting | `ToggleRow` | Switch on screens, checkbox in sheets, picked by row density; `leading` for a picture such as a profile's avatar; `onOpen` for a setting with a page of its own, such as a sync area: the text opens the page and only the switch toggles; `subtitleTone` and `iconAlert` as on `SettingsRow`, such as a backup destination's last failure |
| One of a set where any number can be picked | `CheckRow` | `avatar` for an item with one, such as a profile |
| One of a set where only one can be chosen | `ChoiceRow` | `avatar` for an option with one, such as a profile |
| A filter that includes, excludes or ignores | `TriStateRow` | |
| A sort option | `SortRow` | |
| A setting on a slider, its value in a pill | `SliderRow` | |
| A value stepped one meaningful step at a time | `StepperRow` | `StepperKind` says what it adjusts (A− A+ for a text size, − + otherwise); `StepperInput` types a decimal value, such as a speed |
| A labelled field opening a menu of options | `SelectRow` | |
| A row whose body the caller lays out, such as a segmented choice or a pair of buttons | `ControlRow` | `supportingText` under the body says what the choice does, with a tone for a warning |
| Chips under a group header, such as quick filters in a sheet | `ChipsRow` | Without a title, chips lined up with the cards on their own, such as a view switch under a status line |
| An explanation or note in a sheet or dialog | `InfoRow` | |
| How much of one kind of data came over from elsewhere, such as a row of what another app's backup brings over | `CoverageRow` | A mark for all, part or none, an amount line and a bar; `details` opens under it, such as the lists of what came over and what didn't |
| A part of a whole and how much it took, compact inside a card, such as an episode watched that day | `TallyRow` | An optional mark after the value, such as finished; `heading` for a row naming the rows under it, such as a session's span; `underCover` for rows unfolded under a `CoverRow` |
| A choice of colour swatches | `ColorChoiceRow`, `ColorSwatches` | Swatches alone where tabs already name the colour |
| A choice of one of nine places over a picture, three by three | `PositionChoiceRow` | Such as where subtitles rest; an action beside the title, such as putting them back |
| A choice of one number in a run, such as which episode of a season is playing | `NumberChoiceRow` | A run over 60 numbers shows 30 at a time, with buttons stepping through the rest and a field that goes to a typed number |
| A choice of fonts, each title drawn in its font | `FontChoiceRow` | |
| A choice of app themes, each drawn as a small screen | `ThemeChoiceRow` | |
| Sets a sheet's content to compact rows | `ProvideRowDensity` | Sheets set it; rows never pick density themselves |
| A chapter, episode or table-of-contents entry, on the entry screen or in a reader or player list | `ChapterRow`, `ChapterMarks`, `ChapterWorkMarks` | `progressFraction` adds a watched or read bar; the `preview` still keeps its shape, `previewAspectRatio`, framed by `previewSlotAspectRatio`, the shape most of the list's stills have; in a list of several titles' copies of one chapter, `copies` ends the row in a chip unfolding the others (each a row at `depth` 1) and `origin` names a copy's title; `workMarks` follow the details with an icon per kind of background work on the chapter, such as its translation, toned by its state; `hasMusic` ends the title in a music note that stays in view however long the title runs; a chapter locked at its source has a `lock` (`ChapterLock`), which leads the details and takes the trailing control's place; a source's `note` gets a line of its own; `ChapterWorkMarks` draws them after other text, such as an Updates row's chapter name |
| A row led by an entry's cover, such as an update or history item | `CoverRow` | `coverSlot = CoverRowSlot.Wide` when the list mixes landscape and book covers; `CoverRowSlot.Still` when the row leads with a chapter's `ChapterPreview` instead; `nested` (the default without a `cover`) continues the row above. Entries to choose between by their cover, such as a migration's candidates or a title's possible duplicates, go in a `RowList` through `coverChoiceItems`: these rows in a column of rows, cards with large covers where its groups wrap (`CoverChoiceDetail.Brief` many to a line with the cover above, `Full` two to a line with it beside) |
| A place a search found, with the match highlighted | `SearchResultRow` | |
| A row with actions on a swipe from either edge | `SwipeActionsRow` | |
| The grip a row of a reorderable list is dragged by, such as a category or a queued download, and the row's other ways to move | `ReorderHandle`, `ReorderMenuItems`, `Modifier.dragsWithMouse` | The grip takes the list's drag modifier and shows the move cursor with a mouse; given the row's `ReorderPosition` it takes focus and moves the row with Alt and the arrows, Home and End, and offers the moves to screen readers. `ReorderMenuItems` puts the moves in the row's ⋮ or right-click menu, with their keys in a window worked with a mouse; `dragsWithMouse` on the row lets a mouse pick it up anywhere. Never a `DragHandle` icon of your own |
| A line across a list marking a point in it, such as missing chapters | `MarkerLine` | |
| Tree lines from an expanded item to its children | `Modifier.treeStem`, `Modifier.treeBranch` | |
| Pulses an item to point the user at it, such as a setting opened from search | `Modifier.pulsingHighlight` | |

## Containers and surfaces

| Job | Component | Notes |
|---|---|---|
| A rounded container for one item or group | `Card` | |
| A card holding a group of items, such as a shelf of entries; raised to float over content | `GroupCard`, `Modifier.groupCardBehind` | `groupCardBehind` draws the card behind items laid out one by one |
| One choice of a set shown as a card, such as an engine in a picker | `SelectableCard` | The kit owns the selected look |
| A notice or warning among a screen's or sheet's cards, such as an extension no store updates or a paused source | `NoticeCard` | `NoticeTone.Info` or `Warning` (a check mark `icon` on Info for work that finished well); `progress` adds a bar under the text for work it follows, such as the restore setup started; an optional action at its end, and `dismissLabel` for a way to put it off (Not now); the actions go under the text only where they would squeeze it. Never a `Card` or `Surface` with an icon of your own |
| A banner in a story's colours that opens the story | `StoryBanner` | |
| A dashboard section, its footer and headline tiles | `DashboardCard`, `DashboardCardFooter`, `DashboardTile` | Tiles go in `DashboardTiles` |
| The figure a dashboard section or sheet leads with, such as a period's total time | `LeadFigure` | Short `facts` at its end, such as sessions; `detail` under it, such as the change from the period before |
| Progress toward a daily target on a strip above a dashboard's sections, such as today against the daily goal | `DashboardGoalStrip` | A ring (Pon delighted once the target is reached), a title and a line, and a related figure at the end, such as the goal streak |
| Headline tiles side by side: one line where they fit, two to a line otherwise | `DashboardTiles` | Never a hand-built `Row` of weighted tiles |
| Short tiles of one size in as many columns as fit, such as a year's months on Recaps | `TileGrid` | Each a `DashboardTile`, which takes `onClick` to open what it counts |
| Figures laid out in columns inside a card | `FigureGrid` | |
| Facts read as label and value lines, such as when a title was last opened on its Activity sheet | `FactLines` | Each a `Figure`; a long value wraps at the end. `menu` opens what can be done with a pressed fact, such as searching for an author |
| A figure, such as a QR code, with the words that go with it, centred | `FigureWithText` | The words go under the figure, or beside it in a short window |
| Facts on tiles of their own, such as an extension's version and language | `InfoTileRow`, `InfoTile` | |
| A small rounded label for a value | `Pill` | With `onClick` it opens what sets the value, such as a list's filter summary opening the filter |
| A status as a toned label, such as an engine's readiness | `StatusPill` | |
| A plain fill with no shape, such as a full-screen background | `Surface`, `Modifier.background` | Not for cards, banners or pills: those are named components |
| Content in a container's colours without its fill | `ContentOn` | |
| A container's fill for platform views and the system bars | `SurfaceContainer.fillArgb`, `SurfaceContainer.isLight` | |
| The line between parts of one surface, such as two sides of a translation | `PaneDivider` | |
| A patch of background behind a small control that overlaps content | `Modifier.backgroundHalo` | |
| Fades what lies under an element into the background, such as text cut off mid-line | `Modifier.fadeIntoBackground` | |

## Buttons and actions

| Job | Component | Notes |
|---|---|---|
| The app's button, including destructive confirms | `Button` | Style by its `style` enum and `destructive`; `labelFromContent` for a label the person typed or picked (a search query), kept to one line |
| An icon button, with a tooltip and shortcut keys on hover | `IconButton`, `IconToggleButton` | `spin` turns the icon, the way its arrows point, while the work it stands for runs; with `arrows` drawn over a still icon, only they turn; `twinkle` glints an icon of separate stars in turn instead, such as the reader's upscaling sparkle while a page upscales; `badge` pins a `ButtonBadge`: a count of what waits behind the button, such as filters on, or a dot for something new to look at, such as settings another device changed; `repeatWhileHeld` acts on press and repeats, faster and faster, while held, for a button that steps a value; `showsProgress` for a description that follows work under way: the tooltip shows each change, accessibility services read it as it was moments ago |
| A button inside a line of text, drawn at the text's size, such as the sync mark after a setting's title | `InlineIconButton` | The line keeps its height; the touch target reaches around the icon |
| Lines between groups of icon buttons in one row, such as a formatting bar | `ButtonGroupDivider` | |
| An item's actions, wrapping onto more lines where they don't fit, such as an entry's library and web view actions | `ActionButtonRow`, `ActionButton` | |
| Equally weighted actions with the icon above the label, such as share and save | `StackedActionButton` | |
| A borderless button around content other buttons can't hold, such as an icon with a label over video | `ContentButton` | Not for an icon and a label in a row: check `ActionButton` and `StackedActionButton` first |
| A chapter's or group's download state as a button, a group's ring in one piece per chapter | `DownloadIndicator` | |
| Resume an entry from its cover or row, with its progress around the edge | `ResumeButton` | |
| A screen's refresh | `PullRefresh`, `RefreshButton`, `refreshAppBarAction` | Pull to refresh always comes with a button or app bar action. The pull shows Pon's head: surprised while pulled, looking hard in a spinning ring while refreshing |
| The ways on from a page that explains something before the person starts, such as setting up a feature | `PageActions` | Under its row group cards and as wide as them: the main one filled, the others outlined below it |

## Choices and input

| Job | Component | Notes |
|---|---|---|
| Mutually exclusive options as one connected row of equal buttons | `SegmentedButtons` | |
| The same, shown by icons alone beside the value they qualify in a narrow row, such as a sort's direction arrows | `SegmentedIconButtons` | |
| Options that can each be on or off, drawn as segments | `MultiSegmentedButtons` | |
| A scrolling row of connected toggle buttons, such as content types | `ConnectedToggleRow` | |
| A few connected options inline with other controls | `ConnectedToggleGroup` | |
| One choice of a setting shown as a picture of it | `ChoiceTile` | Bare tile; `PictureChoiceTile` when the choice is a picture over its name |
| One choice shown as a picture over its name, such as a tap-zone layout or reading mode | `PictureChoiceTile` | `tag` marks it, such as "default"; `applies` false dims a kept choice that doesn't apply now, such as a reading mode vertical text turns |
| The picture of a `PictureChoiceTile` | `ChoicePage`, `ChoiceIconPicture`, `TapZonePicture`, `PageBackgroundPicture`, `ReadingPalettePicture` | `ChoicePage` is a small page to draw a choice on; the others draw a reading mode's icon, a tap-zone layout, a reader background, reading colours |
| The choices of one setting shown as pictures of them, such as display modes | `ChoiceTileGrid` | Each a `ChoiceTile`; as many to a line as fit, lines balanced, all the same width and a line's the same height |
| Bare toggles, outside rows | `Switch`, `Checkbox`, `TriStateCheckbox`, `RadioButton` | Settings use the toggle and choice rows instead |
| A slider | `Slider`, `VerticalSlider` | `SliderRow` for a setting |
| A value stepped one meaningful step at a time | `Stepper` | `StepperRow` for a setting; `StepperKind` and `StepperInput` as for `StepperRow` |
| Chips side by side, scrolling or wrapping | `ChipRow` | |
| A chip that starts an action, such as opening a picker | `AssistChip` | |
| A chip that switches a filter on and off | `FilterChip` | |
| A chip for an entered or picked value, with remove | `InputChip` | |
| A chip offering a suggested value | `SuggestionChip` | |
| A chip that includes, excludes or ignores | `TriStateChip` | |
| A text field | `TextField`, `SecureTextField` | |
| A password field with a button that shows what is typed, such as a sign-in's | `PasswordField` | `contentType` tells autofill an existing password from a new one |
| A text field with a menu of suggestions | `AutocompleteTextField` | |
| A search field filtering a list or picker, or a query run on demand | `SearchField` | `SearchAppBar` or `SearchToolbar` when it lives in the app bar; `searchShortcut` for the field heading a screen's list (Settings), which Ctrl F focuses and Esc clears; `stickySearchField` in a `RowList`'s scope for the field over a sheet's rows, which stays at the top and scrolls there when focused |
| A frameless multi-line text area | `PlainTextField` | |
| A frameless editor for formatted text | `RichTextField` | |
| A camera picture framed for scanning a code, such as another device's QR code | `ScanFrame` | A `ScanFrameNote` stands in the picture's place while there is none, such as a camera that needs permission |
| A date | `DatePicker`, `DatePickerDialog`, `rememberDatePickerState`, `PickerCell` | |
| A time | `TimePicker`, `TimePickerDialog`, `rememberTimePickerState` | |
| A file or folder from the system's picker | `rememberDocumentPicker` | |
| Whether an item is in the selection, shown on the item | `SelectionMark` | |
| Mouse selection and right-click menus over a screen's items | `SelectableItems`, `Modifier.selectableItem` | |
| Drag and drop | `DragPreview`, `DropTargetPanel` | Modifier.dragSource picks an item up: at once with a mouse, after a long press by touch. Modifier.dropInsertionIndicator marks where it would land |

## Sheets, dialogs and menus

| Job | Component | Notes |
|---|---|---|
| A sheet | `Sheet`, `SheetHeader`, `SheetActions` | A bottom sheet in compact windows and a side sheet in medium ones; from expanded windows on, a panel in the middle of the window, as tall as its content. `frame` says what the content is, as a screen's does: `ScreenFrame.Rows` (the default) keeps the panel a row column wide, while `Wide`, `Covers` and `ListDetail` widen it, and its row groups wrap into as many columns as fit, text, cards and tiles taking the whole width. Give every sheet a `SheetHeader`; a side sheet's header ends with a close button; actions look like a dialog's, and in a two-column panel the pair keeps to the last half. A page opened inside a sheet passes `onBack` and an optional `subtitle` to its header. A sheet holding edits sets `enableImplicitDismiss = false` and asks before they are dropped from `onBlockedDismiss`, such as with a `ConfirmDialog` |
| A sheet of settings split into tabs | `TabbedSheet` | Its tabs are an enum; it opens at the tab of that enum shown last while the app runs. As a panel with room for them, its tabs stand side by side as titled columns |
| A viewer's settings over its pages or video, such as a reader's or the player's | `ViewerSettingsPanel` | Side panel outside a narrow upright window, half-height sheet inside one; its content starts afresh each time it opens. Given `overrides`, rows whose setting the open title has its own value for show a dot and a reset |
| What a viewer's settings panel shows | `ViewerSettingsPages` | A header naming whose settings they are, then tabs; its subpage, with a back button, takes the tabs' place, such as the list behind a "Change source" row |
| A sheet's list in two parts, such as a filter's options beside its long list of languages | `SheetSplitList` | Side by side in a large window's two-column sheet, one list otherwise |
| A sheet's list of things to pick from beside what the picked one holds, such as sources beside the chosen source's feeds | `SheetListDetail` | Side by side in a sheet with two columns of rows; otherwise only the list, which then shows the picked one's rows itself, such as unfolded under it |
| A sheet's list beside a summary of what it makes, such as a merge's titles beside the merged entry and its chapter list | `SheetSummaryList` | Side by side as halves, with a `preview` under the summary in a large window's two-column sheet; otherwise the summary leads the list and the preview is left out |
| A short choice opened from a button, such as the profile switcher or an entry's update choices | `Popover`, `rememberPopoverAnchor` | Beside its button from medium windows on, nothing dimmed; the button marks itself with `Modifier.popoverAnchor`. A sheet in compact windows or when the button isn't on screen |
| One thing picked from a short list opened from a button, such as the device a chapter downloads on | `PickerPopover` | A `Popover` of `PickerChoice` rows, headed by what the pick is for; a choice that can't be picked says why; `onBack` for a later step of the same pick, such as how much to download |
| A sheet that explains one item, such as an engine or a library | `DetailsSheet`, `DetailsSection` | Drawn in the pane beside the list when given as a `ListWithDetails`' details |
| A list to pick from with the details of one item, such as the translation engines and what one does with text | `ListWithDetails` | The details beside the list in a two-column sheet, showing the picked item's before any is asked for; elsewhere its `DetailsSheet` opens over the list when asked |
| What a source says about one chapter or episode | `ChapterSheet` | `previewAspectRatio` shows the still whole in its own shape; `lock` says the chapter is locked and how to unlock it, with `action` such as Open in WebView; `note` shows whole |
| A chapter's or episode's still, such as leading a chapter row or an update | `ChapterPreview` | `aspectRatio` is the still's shape, shown whole inside a frame of `frameAspectRatio` (16:9 without one); `cover` tucks the entry's cover into its corner where the still stands among other titles' chapters, such as in Updates. |
| A dialog | `Dialog`, `DialogActions` | `learnMore` for Learn more under the content, opening the website docs that say in full what the content says in short, such as what stopping sync keeps |
| One or more options picked from a list in a dialog, such as a setting's values or the categories an entry goes in | `ChoiceDialog` | A filter field above 20 or more options; options too many for the window's height widen it into a panel where they run across, then down |
| Confirm one action | `ConfirmDialog` | `learnMore` as on `Dialog` |
| A dialog's scrolling content, marked where more lies past an edge | `DialogScrollEdges` | |
| Block the screen while work the user waits for runs | `ProgressDialog` | |
| A window over the whole screen for a viewer | `FullScreenDialog` | |
| Cover the whole window until something is done, such as the profile picker over a profile that locked again | `LockScreen` | The screens under it keep their state but get no input, focus or shortcuts |
| A picture full screen, zoomable, dragged down to close | `PictureViewer` | |
| A web page something outside the app puts up, such as an extension's check | `WebPageDialog` | |
| A menu and its items | `DropdownMenu`, `DropdownMenuItem`, `CheckMenuItem`, `RadioMenuItem`, `NestedMenuItem`, `DropdownMenuDivider` | |
| A "More" button opening a menu | `OverflowMenu` | |
| A pill showing a menu's current choice that opens the menu | `MenuPill` | |
| A right-click menu | `ContextMenu`, `ContextMenuBox` | `ContextMenuBox` opens a row's ⋮ menu items at the pointer on a right-click anywhere on the row |

## Feedback

| Job | Component | Notes |
|---|---|---|
| A full-width strip saying what the app or a screen is doing, such as incognito mode or a library update | `StatusStrip` | A tone per mode, an optional wait indicator, progress bar and action; at the top it runs under the status bar (`StatusStripTone.isLight` picks the bar's icons) |
| A line at the top of a list saying how the work behind it stands and opening its details, such as when the library last updated on Updates | `StatusLine` | Scrolls with the list. Its action (such as Cancel) and the arrow keep their place at the end while the lines wrap beside them; `progress` adds a bar under the lines; `mascot` leads them with Pon's face for a state worth one, such as an update checking |
| A list, picker or sheet section with nothing to show | `NoResults` | `EmptyScreen` when the whole screen is empty |
| A problem inside content that keeps showing | `ProblemCard` | |
| A short note beside the screen's floating action about what it does right now, such as where Resume's progress came from | `FloatingNote` | Read, not pressed; it steps aside while a snackbar shows above the action. `FloatingChip` for a chip that jumps through a list |
| An offer floating over what is read or watched that stays until taken or dismissed, such as going where another device got to | `OfferNote` | Messages time out; its owner removes it once the offer stops applying |
| A message with the controls that act on it, in an overlay pill or panel or among a list's rows, such as a reader's text tools saying what they wait for, a translation problem with its fix, a player's notice or a feed's failed load with Retry | `MessageRow` | Controls stay beside the message while it keeps a readable line, else go in a row under it at the end; as wide as what it holds. Never a `Row` of text and buttons of your own |
| Messages and snackbars | `rememberScreenMessages`, `ScreenMessagesHost`, `ScreenMessagesOverlay`, `AppMessagesHost`, `SnackbarHost` | The overlay is for full-window screens without a `Scaffold`. A `MascotSnackbarVisuals` opens a snackbar with Pon's face for a result worth one, such as a finished library update |
| A tooltip on long press or hover | `Tooltip`, `HoverTooltip`, `PointerTooltip` | `PointerTooltip` follows the pointer over content that names its own |
| Wait without known progress | `LoadingIndicator` | The app's only indeterminate indicator |
| Progress as a ring or bar | `CircularProgressIndicator`, `LinearProgressIndicator`, `CombinedCircularProgressIndicator` | |
| Progress of long-running work such as downloads | `WavyProgressIndicator` | |
| How many parts of a whole are done, as a ring in one piece per part, such as a group of chapters' downloads | `SegmentedRing` | Sized and placed like a Material Symbols circle icon's ring, so an icon drawn over it sits inside |
| A placeholder for text or a detail still loading | `Modifier.skeleton` | |

## Text, icons and badges

| Job | Component | Notes |
|---|---|---|
| Text | `Text`, `ProvideTextRole` | Pick a `TextRole`; never a text style |
| One text whose parts keep their own tones | `TonedText` | |
| Text that opens what it names | `LinkText` | |
| Read-only formatted text the user wrote | `RichText`, `markdownStyle` | |
| An icon, alone or inside a line of text | `Icon`, `InlineIcon` | |
| A small icon on a round disc marking a step between items | `IconBadge` | |
| Katari's mascot in a one-off spot, such as a greeting on a guide's page or beside the Katari name | `Pon` | A `PonPose` in a `PonCut` (whole, bust); a `PonFace` for a head in a small spot. Empty and problem screens already draw Pon, so a screen picks one of those instead. Never over content |
| Katari's mascot standing on the row group under a heading, such as below the logo on About and More | `PonOnRows` | Place it as the list item just before the group: the group's card covers Pon below the shoulders |
| Badges, such as on a list row | `Badge`, `BadgeGroup` | |
| A badge that marks without a count, such as a film not watched yet on its library cover | `DotBadge` | As tall as the badges beside it |
| Badges along the top of a cover, such as a library cover's unread count and entry type | `CoverBadges` | End badges move below the start ones when both don't fit |
| A count or dot pinned to an icon or navigation item | `NotificationBadge`, `BadgedBox` | |
| Key caps for a shortcut, such as Ctrl and F | `ShortcutKeyCaps` | |
| Text as a QR code another device's camera reads, such as a link code | `QrCode` | Dark on a light tile in either theme, as scanners expect |

## Entries, artwork and avatars

| Job | Component | Notes |
|---|---|---|
| A cell of a cover grid around a cover and its title | `CoverCell` | Columns from `coverGridCells` |
| Clip anything to a cover's frame | `Modifier.coverFrame` | |
| How much covers grow in the current window | `entryCoverScale` | Multiply phone-size metrics by it |
| What artwork from data shows while it loads | `rememberArtworkPlaceholder` | |
| Artwork laid faintly behind a header | `ArtworkBackdrop` | |
| Landscape artwork leading a page at its full width, such as a film's still above its title | `LeadArtwork` | `LeadArtworkPlace.UnderAppBar` runs it edge to edge under a transparent app bar, `Card` keeps it in the content; `progress` shows how far the person got |
| An engine's or provider's artwork on a tile | `ArtworkTile` | |
| A logo from data, such as a source's icon | `LogoFrame` | |
| The first letter of a name standing in for a missing icon | `LetterTile` | |
| A profile's avatar | `AvatarTile`, `Avatar` | |
| An image that zooms with wheel, pinch and double tap | `ZoomableImage` | |
| A schematic drawing of a layout or setting | `Modifier.schematic` | |

## Media, readers and players

| Job | Component | Notes |
|---|---|---|
| A pill or panel floating over a full-screen view or media | `OverlayPill`, `OverlayPanel` | |
| A panel's row of tools after a label they work on, such as translate mode's languages and its tools | `OverlayToolRow` | The label keeps a readable width: icon actions that would squeeze it fold into ⋮, as an app bar's do; `end` always shows, such as Close |
| A pill for an action that runs by itself once it fills | `OverlayCountdownPill` | |
| A card floating where a provider places it, non-modal | `FloatingPanel` | |
| A card docked to the side over video or pages | `SidePanel` | Modal, with a scrim and a title row: `OverlayDrawer` |
| A modal side drawer over a reader or player, such as its episode list | `OverlayDrawer`, `OverlayListDrawer`, `OverlayDrawerHeader` | `OverlayListDrawer` adds the title row for a list |
| A tab tucked into a screen edge bringing hidden controls back | `EdgeTab` | |
| The background where media is loading or failed | `MediaBackdrop` | |
| A shade behind controls along an edge of media | `MediaScrim` | |
| Text straight over pages or video | `OutlinedMediaText` | `icon` hangs before it at the size of its letters, so the text never shifts as it comes and goes, its stars glinting in turn with `twinkle` while the work it stands for runs, such as the upscaling sparkle beside a page number; an empty text leaves the icon alone |
| Marks for something the person moves over media: its frame, the guides it lines up with and how to move it | `MediaPlacementMarks` | Such as subtitles in the subtitle editor; it takes no input |
| A row of tool buttons over media whose labels drop out when it runs short of room | `MediaToolbar`, `MediaToolbarButton` | `Modifier.mediaToolbarSlot` puts a button at the end, orders its label's dropping or gives it only the leftover room |
| A playback position bar over video | `MediaTimeline` | `markedSpans` tint the parts that can be skipped, such as an intro; `waiting` pulses it while the video hasn't arrived, such as a feed clip's, in place of a spinner |
| The playback time beside a player's timeline, which a click switches, such as to the time left | `MediaPosition` | Keeps the width of `widest` so the bar doesn't shift as the time runs |
| A still bar of the parts of a video marked to skip, such as a service's intro and credits times | `MediaMarksLine` | Tinted as on `MediaTimeline`; `setAside` parts greyed |
| A player's volume among its controls | `MediaVolumeControl` | `MediaVolumeSlider.WhilePointed` opens the slider only while the mouse points at a lone button, such as a feed clip's; `wheelStep` lets the wheel over it change the level |
| A level a gesture is changing, such as brightness | `MediaLevelIndicator` | |
| What touch, mouse or keys do in a viewer, the first time it opens | `InputGuide` | |
| Where a reader's tap zones are | `TapZoneOverlay` | |
| What the colours of tap-zone pictures stand for | `TapZoneLegend` | Under `TapZonePicture` tiles |
| The surface pages are read on | `PageCanvas` | |
| The paper round a reader's pages, margins included, that a turning leaf reaches across | `PagePaper` | Such as a book reader's whole screen, under the status bar; `PageCanvas` is one already |
| Marks for recognised text on a page | `PageTextMarks` | |
| Running text in a readable column | `ReadingColumn` | |
| Two pages side by side | `PageSpread` | |
| A reader's pages turned left or right, sliding or as the leaves of a printed book | `BookPager`, `rememberPageTurnState` | With `leaves`, a drag lifts and turns a leaf and `PageTurnState.turnTo` turns one by itself; one page turns about its `binding` edge, and two with `spread` about the split between them. A page turns whole unless it marks its leaf with `Modifier.pageLeaf`, as a comic marks its picture so the background around it stays, passing that background as the leaf's `paper` so the leaf's back and edges show it, and naming with `seamless` the sides where its picture runs on into that background, so a picture whose margins can't be told from it turns whole; a part near it, such as the page number, marks itself with `Modifier.joinsPageLeaf` to turn with the leaf while it overlaps it |
| A long strip of page images | `PageStrip` | With `maxWidth` it keeps the pages to a centred column, such as a strip previewed in the immersive feed |
| Title and actions beside media that leaves room for them, such as a tall page in a wide window | `PanelBesideMedia` | Over the media otherwise; the caller says how wide the media is drawn |
| A preview of reading colours | `ReadingPageSample` | |
| The colour a reader's colour filter makes over pages | `PageFilterSwatch` | At the end of the filter's `ToggleRow`, as its `preview` |
| A video stand-in while something shown over video is set, such as how subtitles look | `VideoFrameSample` | A drawn scene in a 16:9 frame; lay the preview over it in its content |

## Dashboards, charts and calendars

| Job | Component | Notes |
|---|---|---|
| Clips for chart marks | `Modifier.chartBar`, `Modifier.chartCell`, `Modifier.chartLegendSample` | Colours from `KatariTheme.chart` |
| The dot beside a legend's label | `LegendSwatch` | |
| A day of a calendar month with its events | `CalendarDayCell`, `EventDots` | |

## Lists, grids and panes

See the `adaptive-layout` skill for which to use at which window size.

| Job | Component | Notes |
|---|---|---|
| A vertical list of rows, and what stays above it | `RowList`, `RowListHeader` | Never a raw `LazyColumn`; `currentRow` opens it at a row of its first group, such as a table of contents at the chapter being read; `stickyRowGroupHeader` in its scope keeps a header at the top while its rows scroll |
| Entries shown as rows by a grid | `RowGridColumn` | |
| A scrolling grid of entries, such as a library page, catalog or feed | `CoverGrid` | Never a raw `LazyVerticalGrid`; `fastScroll = true` for long grids; its content is given the column count; `sizing` lets the person resize its covers on the grid |
| The cover size a grid shows, which the grid's own gestures and a control beside it both change, such as a display panel's slider | `rememberCoverSizing` | Ctrl + wheel, touchpad and touch pinches step the size with a pill saying how many fit per row; `columns` is the grid's count |
| Columns for a cover grid, and how many a grid lays out | `coverGridCells`, `GridCells.columnCount` | |
| How wide a cover on a sideways shelf is, such as a global search result | `coverShelfWidth` | Follows the cover size as grids do |
| Cards of varying height in columns | `CardFlow` | `firstItemKey` keeps a flow at its top there when content loads or sorts in above its first card |
| A screen's content that isn't one of these lists, grids or panes, such as a page laid out as one column, tabs above a pager or a button over a list | `FramedContent`, `FramedScrollColumn` | Keeps it in the screen's frame, clear of the side dock and system bars; `FramedScrollColumn` scrolls from edge to edge and lets artwork bleed with `columnInset` |
| Tabs whose pages scroll on their own under one header that scrolls away with them, such as a series' chapters and what it is about under its cover | `CollapsingHeaderPages`, `rememberCollapsingHeaderState` | The tabs stop under the app bar. `TabRow` names the pages; each page is a `RowList` or `FramedScrollColumn` that takes its own state |
| A lazy list or grid with a mouse scrollbar | `ScrollbarFrame` | |
| List and detail side by side | `TwoPanes` | |

## Mouse, keyboard and window

| Job | Component | Notes |
|---|---|---|
| The hand cursor over something a click acts on | `Modifier.clickCursor` | |
| The move cursor over something a drag moves | `Modifier.moveCursor` | |
| Zooming with a touchpad pinch | `Modifier.touchpadPinch` | Pinches that start over the element, with the pointer to zoom about; desktop only |
| A keyboard shortcut while something is shown | `KeyboardShortcutHandler`, `KeyboardShortcutScope` | |
| The window's layout facts | `currentWindowLayout` | |

## App roots and theming

Composed once by the app or a host, not by screens.

| Job | Component | Notes |
|---|---|---|
| The app's theme | `KatariTheme`, `KatariPreviewTheme` | |
| A reading surface or story themed from a palette | `ReadingPaletteTheme`, `StoryTheme` | |
| The window's layout and keyboard shortcuts | `ProvideWindowLayout`, `KeyboardShortcutsHost` | |
| Content on an e-ink screen, such as a reader with its e-ink setting on | `EInkScreen` | Waits show a still indicator and `KatariTheme.reducedMotion` is true inside, which content that moves on its own follows; overlay pills and panels are solid, edged with a hairline |
| A scope for animations code starts, such as a reader's page turns and zooms | `rememberMotionScope` | Like `rememberCoroutineScope`, but its animations end at once where motion is reduced |
