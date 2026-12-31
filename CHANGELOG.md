# Changelog

## [Unreleased]

### Added

### Changed

- **Settings:** The main settings list shows the names of its pages without descriptions, and keeps the lines that report something, such as the sync status.

### Improved

- **Settings:** Settings and choices whose names say enough have no description below them.
- **Migration:** *Cancel* stops a migration of one title while it runs.
- **App:** Text in a search field stays clear of the rounded end when there is little room.
- **App:** The wave of a progress bar stands still while the bar fills, and moves only while the amount isn't known.

### Removed

### Performance

- **Migration:** Migrating a title with thousands of chapters finishes sooner, and its old downloads are deleted afterwards in the background.
- **Downloads:** Deleting the downloads of a book with thousands of chapters is faster.

### Fixed

- **Statistics:** The calendar under a year recap's total marks the days you read or watched, instead of days counted from January 1.
- **Migration:** Taps no longer reach the page behind while a title is migrating.
- **Feeds:** The count of new items shows again for items that arrive while you are partway through earlier new ones.
- **Feeds:** A feed keeps your place when the title you stopped at moves up in the source's list.
- **Book reader:** Blank lines between paragraphs show in web novel chapters that put them between spaced paragraphs.
- **Book reader:** The space between paragraphs is as large as the chapter asks for.
- **Book reader:** A dividing line with blank lines around it no longer goes missing.
- **Book reader:** Books and chapters with very long style sheets, deeply nested pages or very wide tables open instead of failing.
- **Book reader:** A chapter no longer turns bold or italic throughout because the site wraps it in a tag it then undoes.
- **Book reader:** Text sizes, headings, indents and margins a book sets are followed, including those given in percent.
- **Book reader:** Pictures inside links and lists no longer go missing.
- **Book reader:** Pictures keep the size the book gives them and stay sharp.
- **Book reader:** Paragraphs inside list items, table cells and bold text no longer run together.
- **Book reader:** Line breaks a book keeps through its styles no longer disappear.
- **Book reader:** Text a book hides stays hidden, and text it adds through its styles shows.
- **Book reader:** Lists show the numbers and bullets the book chose, or none.
- **Book reader:** Tables keep their own borders, colours and text alignment.
- **Book reader:** Framed text such as system messages and chat bubbles keeps its place on the page and the space inside its border.
- **Book reader:** Uncoloured text on a light box is easy to read in dark themes.
- **Entry page:** Opening *About* shows the description at once, instead of pushing the rest of the page down a moment later.

## [3.18.0] - 2026-12-30

### Highlights

- **Sync:** Katari asks before many titles go because another device removed them, and fixes many cases where progress or titles got lost.
- **Backups:** Katari backs up your data before big changes, and a restore can bring back what was removed since.
- **Settings:** Search finds a setting by words in any order, forgives typos, and works within a page.

### Added

- **Library:** With *Continue button* on, every book in *Shelf* that has something to continue shows the button.
- **Browse:** Animiru and Aniyomi extensions built with the release candidate of extensions-lib 18 are supported.
- **Sync:** Katari asks before many titles, or a profile with many, go from this device because another one removed them.
- **Backups:** Katari makes a backup before a restore, a profile's deletion, a first sync and large removals, under *Made before big changes*.
- **Backups:** On a device that syncs, *Bring back what was removed since* makes a restore return titles and profiles removed after the backup.
- **Settings:** Settings pages that fill the window have a search button, which lists what it finds on that page before other settings.

### Changed

- **Library:** *Shelf* shows the title read last as a spine in its sorted place, instead of its cover at the front.
- **Sync:** A profile you stop syncing stays on the device, unless you use *Remove from this device*.
- **Sync:** Categories, extension repositories and fonts you delete while this device keeps them to itself come back once they sync again, instead of being deleted everywhere.

### Improved

- **Library:** The type badge on covers has a neutral colour, so that the unread count stands out.
- **Updates:** Titles of unread updates are bold, and read ones fade into the page, cover included.
- **Browse:** Searching a source's filter options lists similar words only when none match exactly.
- **Entry page:** Once you have read or watched everything available, the title, season or volume you're at is open, instead of all being closed.
- **Entry page:** Titles of unread chapters and episodes are bold, and read ones fade into the page, picture included.
- **Entry page:** The dot of a chapter or episode you have started is half full.
- **Downloads:** The mark of a downloaded chapter or episode is a filled circle, and the ring of one that isn't is fainter.
- **Video player:** With a keyboard, the arrow keys reach the timeline, where left and right seek.
- **Sync:** A new device gets all your titles and their categories first, before chapters and history, with sync server 1.7.0 or later.
- **Sync:** A title you open during a long sync gets its chapters and progress at once, instead of after the sync.
- **Sync:** A server older than the app, but at least 1.2.0, no longer stops sync: only what the server doesn't support waits, and *Sync* says so.
- **Sync:** *Library* shows how far a new device's first download is, and offers *Use mobile data* when it waits for Wi-Fi.
- **Sync:** Changes that couldn't reach your server over mobile data sync as soon as Wi-Fi is back, instead of at the next scheduled try.
- **Sync:** The next chapter or episode downloads while you read or watch when only your server has it, unless the network is metered.
- **Sync:** Clearing history or resetting per-series reader settings says when it happens on every linked device too.
- **Settings:** Search finds a setting by words in any order, including the name of its page, and ignores accents and hyphens.
- **Settings:** Search forgives a typo or two when nothing matches what you typed exactly.
- **App:** Copying text on Android 12 or older shows just *Copied to clipboard*, instead of adding a shortened piece of the text.
- **App:** An update that can't be downloaded because the storage is full says so.

### Performance

- **Sync:** Local titles with thousands of files upload several times faster.

### Fixed

- **Updates:** A chapter or episode its source opens later than planned no longer waits for the next library update.
- **Browse:** The settings of a source that fails to take a change show the error instead of closing Katari.
- **Browse:** Source languages you chose are no longer reset when you add your first extension store.
- **Entry page:** The unread count above a season, volume or merged title leaves out locked chapters.
- **Entry page:** A merged title no longer shows as new on a date that is still to come.
- **Entry page:** *Start* and *Resume* no longer show when every unread chapter or unwatched episode is locked.
- **Entry page:** A custom cover stays as it was when a new one can't be saved whole, such as when storage is full.
- **Comic reader:** Long strip pages no longer go blank for a moment when you quickly scroll back, or read on after jumping to an earlier page.
- **Comic & Book readers:** Progress from another device that arrives while a chapter opens is no longer missed.
- **Video player:** In mpv, videos that some sites disguise as pictures no longer fail to start.
- **Video player:** A video left paused no longer replaces a newer position from another device.
- **Video player:** *Play* at the end of an episode starts it over, instead of leaving it paused at the start.
- **Video player:** Going back from *Subtitle settings* closes them, instead of the player.
- **Sync:** Local titles of more than 100 files upload in one go, instead of stopping for up to an hour partway.
- **Sync:** A change that waits for Wi-Fi no longer keeps sync running.
- **Sync:** Titles and merges that a profile lost when its sync was turned off and on again come back.
- **Sync:** *Roll back the whole account* no longer empties what the backup doesn't hold, or your devices when it fails.
- **Sync:** Categories of the same name from two devices keep all their titles on every device.
- **Sync:** A title moved to another profile keeps its history and choices on your other devices.
- **Sync:** Progress made offline reaches a title's new place when another device moved or migrated it meanwhile.
- **Sync:** Progress is no longer lost when a source changes its chapters' addresses and then changes them back, or lists a chapter again.
- **Sync:** *Keep profile* brings a profile back with its merged titles and all its reading time.
- **Sync:** A profile you keep to one device stays off the account when you sign in again or the server starts over.
- **Sync:** A setting you sync again takes the latest value of the side you pick, your account's or this device's.
- **Sync:** Turning *Custom covers* back on no longer replaces newer covers with older ones, or removes covers whose file is missing here.
- **Sync:** Reading or watching while *Before the first sync* waits for your answers no longer makes a second profile of the same name.
- **Sync:** Changes made while a device's clock was ahead reach your other devices once it is right, with sync server 1.7.0 or later.
- **Sync:** The time left on a *Link a device* code no longer skips seconds as it counts down.
- **Backups:** A profile in a backup restores into the one of the same name on this device, instead of becoming a second one.
- **Backups:** *Backups to keep* no longer deletes the newest backup when the clock was wrong before.
- **Settings:** Search opens the right one of two settings with the same name on a page, such as *Split wide pages*.
- **Settings:** Search finds *Sync*, and its options on a device that syncs.
- **Notifications:** The notification of new chapters goes away once you read them, here or on another device.
- **App:** Downloads, sync and library updates limited to Wi-Fi also run over a network cable, instead of waiting for Wi-Fi.

## [3.17.0] - 2026-12-29

### Highlights

- **Library:** Your titles can stand on shelves as books, and a missing cover is drawn from the title's name.
- **Entry page:** A title's own artwork, or its cover printed in dots, opens its page, and *Resume* shows how far you are.
- **Video player:** Katari's look up of intros and credits is enabled by default, and an episode counts as watched once its credits start.

### Added

- **Library:** The display mode *Shelf* stands titles on shelves as books, in your library, sources and feeds.
- **Library:** *Open covers to show what's next*, once you turn it on, opens the cover of a library title you rest on with a mouse or keyboard.
- **App:** A nightly has an icon of its own, with a moon around the logo.

### Changed

- **Updates:** In *Upcoming*, the date stands beside what comes out that day, and stays in view while you scroll through it.
- **History:** The date stands beside what you read or watched that day, and stays in view while you scroll through it.
- **Feeds:** Chronological feeds check for new items each time you open *Feeds* or return to the app there, not only the first time.
- **Entry page:** A chapter or episode with a title of its own shows its number in the line under it.
- **Entry page:** A series' background art shows clear at the top of its page instead of blurred and faint.
- **Entry page:** A title without background art has its cover printed in dots at the top of its page instead of blurred.
- **Entry page:** The title is set in heavy type, smaller the longer it is.
- **Entry page:** Comics offer a preview of their first pages, and videos stills when their source has them, unless you turned previews off.
- **Comic reader:** *Progressive image loading*, which shows a page while it downloads, is on unless you turned it off.
- **Book reader:** A book opens in the reading mode its source suggests until you pick one for it.
- **Comic & Book readers:** *Tap zones* is *Disabled* unless you picked a layout, so a tap only shows the menu.
- **Video player:** An episode counts as watched when its credits start, or shortly before its end when they aren't known, instead of at 90%.
- **Video player:** *Find intro and credits times online* is on unless you turned it off, and sends series titles to AniList, Wikidata and TVmaze, and episode numbers to AniSkip, TheIntroDB and IntroDB.
- **Video player:** *Seek preview* is on unless you turned it off.
- **Video player:** *Enter picture-in-picture when leaving the app* is on unless you turned it off.
- **Statistics:** Recaps stack your top five titles as books in the colours of their covers.
- **Settings:** *Enable extensions auto-update* is on unless you turned it off.
- **Settings:** *Also compare descriptions and authors* is on unless you turned it off, so Katari finds more duplicates, and some that aren't.
- **Appearance:** Tabs and the dock have rounded corners instead of fully round ends.
- **Appearance:** Cards are lighter than the page in the light *Default* theme.
- **App:** While something loads, a leaf turns into a book, a play button and a comic panel.
- **App:** The update channel *Pre-release* is called *Nightly*, and a new version comes out on it every night something changed.

### Improved

- **Library:** A title whose cover is missing or doesn't load gets one drawn from its name.
- **Updates:** The calendar in *Upcoming* shows the covers of what comes out each day.
- **Entry page:** *Resume* fills with colour as far as you have read or watched what it opens.
- **Entry page:** The page of a film or another single title shows its cover beside the title when it has background art.
- **Entry page:** The chart in *Your activity* shows dates along its whole length.
- **Statistics:** Recaps fill a wide window as an open book.
- **Appearance:** Icon tiles, notices and the empty part of progress bars no longer have the colour of selected items.
- **Appearance:** Errors and delete buttons are a clear red in the dark *Default*, *Strawberry Daiquiri* and *Yotsuba* themes.

### Fixed

- **Comic & Book readers:** Going back with a swipe no longer turns the page while *Page turn* is *Book* or *E-ink screen* is on.
- **Comic & Book readers:** With *Chapter transition* on *When needed*, the card between two chapters no longer disappears while you look at it.
- **Downloads:** A chapter you retry no longer gets stuck in the queue while another source downloads.
- **Browse:** Details you remove from a *Local source* title no longer stay on its page.
- **Appearance:** The drawings of the display modes no longer blend into their background in some themes.
- **App:** The notes of an update cover every version since yours, even when yours is several weeks old.

## [3.16.0] - 2026-12-27

> Before updating: Syncing needs sync server 1.5.0, so update your server first, or this device stops syncing until you do.

### Highlights

- **Browse:** *Local source* takes your own books, anime and films beside your comics.
- **Sync:** You can open what is in one device's *Local source* on all your devices.

### Added

- **Browse:** *Local source* opens books in EPUB and PDF.
- **Browse:** *Local source* plays anime and films, with the subtitles and audio tracks you put beside them.
- **Browse:** Folders inside a title in *Local source* group its chapters by volume or season.
- **Browse:** A details.json file in a *Local source* title sets its details and the names and order of its chapters.
- **Book reader:** PDF books open as text you can resize, unless they are scans.
- **Sync:** *Local source* on the Sync page sends your own files to your server, and your other devices download the ones you open.
- **Sync:** A device can keep all files of one *Local source* title, or everything on the server, to open offline.
- **Sync:** Your server's web page adds titles to *Local source* from any computer, and changes their details and chapters.
- **Sync:** *Delete from server* removes a *Local source* title from the server, and from all your devices if you choose.
- **Sync:** Each device can keep its own subtitle settings for a series, such as where the subtitles sit.
- **Sync:** A source's settings, *Categories*, *Extension stores* and the layout of *Statistics* show whether they sync, with a switch to stop it.

### Changed

- **Browse:** *Local source* no longer copies the cover and ComicInfo.xml of a chapter into your folders.
- **Migration:** A show that its source splits into seasons moves as a whole instead of season by season.
- **Sync:** The quality you pick for a series stays on the device unless *Preferred quality* syncs.
- **Sync:** Turning off *Title choices* stops syncing how you filter and sort a title's chapters.
- **Sync:** What you choose in the player for a series reaches your other devices only once you update them.

### Improved

- **Book reader:** Pictures share a page with the text around them instead of each taking a page of its own.
- **Video player:** Subtitles without a name go by their language, such as French, instead of its code.
- **Entry page:** The chart in *Your activity* shows the days, weeks or months you spent on the title instead of always twelve months.
- **Browse:** Sources with the same name say which store they come from wherever the app names them.
- **Sync:** Files such as fonts and upscaling models continue from where they stopped when the connection drops.

### Removed

- **Merged entries:** The name of the next part no longer shows above *Resume*.

### Fixed

- **Browse:** Ordering *Local source* by *Date* no longer sorts it by title.
- **Browse:** Refreshing a *Local source* title while its folder is missing no longer removes its chapters.
- **Entry page:** Episodes named like S01E05 get their own number instead of the season's.
- **Downloads:** A cancelled download no longer keeps showing as running or failed.
- **Downloads:** New downloads no longer stay paused after you pause the queue and then empty it.
- **Sync:** A setting you changed for one title no longer shows as synced while *Title choices* is off.

## [3.15.2] - 2026-12-26

### Changed

- **App:** The messages after removing a feed, or after downloading from a title outside Library, close on their own after 10 seconds.

### Improved

- **Video player:** Notices such as *Skipped intro* go away after 4 seconds instead of 8.
- **Video player:** Notices stay longer when Android's *Time to take action* setting asks for it.
- **App:** Messages that say why something failed stay for 10 seconds instead of 4.

### Fixed

- **Entry page:** Chapters that lack a number, or share a date in a list sorted by date, are read oldest first instead of newest first.
- **Entry page:** A new chapter no longer takes the read mark of another with the same name, such as one from a second scanlator.
- **Comic reader:** *Skip duplicate chapters* no longer skips chapters without a number.
- **App:** The label of a selected filter no longer looks cut off.

## [3.15.1] - 2026-12-25

### Added

- **App:** A source that lacks a setting, such as an API key, offers *Source settings* to fill it in on the spot.

### Fixed

- **Viewer settings:** Buttons moved with *Arrange tools* no longer jump back to their old places after *Done*.
- **App:** The on-screen keyboard no longer covers part of the text field you type in.

## [3.15.0] - 2026-12-25

### Highlights

- **Entry page:** A series shows far more of what its source knows, from its other names and rating to volumes and languages.
- **Viewer settings:** The buttons of the readers and the video player go where you want them.

### Added

- **Viewer settings:** *Arrange tools* moves the buttons of the readers and the player between their bars and the ⋮ menu, or hides them.
- **Viewer settings:** The color filter and *Publisher styles* can be set for every series in Settings.
- **Entry page:** A series shows its other names, and Library search finds it by any of them.
- **Entry page:** A series shows its rating, followers, views, original language and links to other sites when its source gives them.
- **Entry page:** Chapters are grouped by volume when their source says which one they belong to.
- **Entry page:** A series with chapters in several languages shows the ones you use sources in, until you choose others under *Languages* in the filter.
- **Entry page:** Chapters locked at their source show a lock or when they unlock, and don't count as unread.
- **Entry page:** Films, books and other titles that are always one chapter have a page without a chapter list.
- **Entry page:** *Updates* shows when Katari checks a series next, or why it doesn't.
- **Library:** Marking titles or chapters as read or unread can be undone, which brings back your places in them.
- **Browse:** *Highest content rating* hides titles their source rates above *Everyone*, *Teen* or *Mature*.
- **Browse:** Titles that are always one chapter open straight to their content, unless you change that under *Single titles*.
- **Browse:** Mihon extensions built with extensions-lib 1.7 are now supported.
- **Global search:** Pasting a link to a title or chapter opens it.
- **Migration:** *Search manually* finds a replacement when none of the matches is right.
- **Migration:** Series move on their own when their source's extension gives them a new place.
- **Comic reader:** Chapters play the music their source gives them.
- **Comic reader:** Volume keys, auto-scroll and which chapters to skip can be set for each series.
- **Book reader:** Hiding or replacing text can be undone.
- **Text-to-speech:** *Speed* sets how fast the voice speaks, from 0.25x to 3x.
- **Downloads:** *Use mobile data* lets downloads waiting for Wi-Fi go ahead once.
- **Downloads:** *Data and storage* shows how much space your downloads take.
- **Notifications:** A notification says which chapters failed to translate or enhance, and why.
- **App:** A notification, sent through Google, says when a new version of Katari is out, even while the app is closed.

### Changed

- **Library:** Removing a title always asks first, and deletes its downloads unless you untick that.
- **Library:** *Latest item found* replaces the *Last update check* and *Item fetch date* sorts.
- **Library:** *See all* in search shows the rest of a category without leaving the search.
- **Library:** *Duplicate detection* has one switch, *Also compare descriptions and authors*, instead of weights and *Minimum match score*.
- **History:** Clearing History keeps *Statistics* and recaps unless you choose to clear them too.
- **History:** Removing a title takes all of its chapters off the list, not only the last one.
- **Entry page:** The page is split into *Chapters* and *About* tabs, with *Related entries* and *Time spent* under *About*.
- **Entry page:** Selecting a genre of a series opened from a source lists it there, and going back returns to the series.
- **Comic reader:** A series opens in the reading mode its source suggests until you pick one for it.
- **Book reader:** Closing a search stays at the match and offers the way back.
- **Video player:** *Resume* opens the episode you watched last instead of the first one left unfinished.
- **Video player:** *Reset settings for this series* keeps the dub, server and quality you chose.
- **Image enhancement:** Choices tried in *Compare on a picture* change your settings only with *Use for every series*.
- **Translation:** Changes in Translation settings apply at once, without *Save*.
- **Downloads:** *Queues* lists only the open profile's downloads and counts those of other profiles.
- **Browse:** Extensions keep working after you delete the store they came from.
- **Browse:** Selecting a source on its extension's page opens it, and only its switch turns it off.
- **Profiles:** Switching profile closes a video in picture-in-picture.
- **App:** Katari counts the installations in use, even with *Allow analytics* off, unless you turn off *Count this installation*.
- **App:** Sharing a link to Katari opens its title instead of the translator.
- **App:** Books, mixed lists and settings say read and unread instead of seen and unseen.
- **App:** What moves on screen settles with a slight bounce.

### Improved

- **Downloads:** A failed download says why it failed and offers *Retry* and *Cancel*.
- **Downloads:** Episodes can be downloaded in any quality their source has, each with its approximate size.
- **Downloads:** Downloads wait while the storage folder is missing or read-only, instead of failing.
- **Downloads:** Deleting downloads says what goes with them and which other profile loses them.
- **Translation:** A failed translation says what is wrong, such as a refused API key, with a button to fix it.
- **Translation:** A chapter whose translation stops partway keeps its finished pages and goes on from there.
- **Translation:** *Translate new chapters* lists what translation still needs, each with a button to set it up.
- **Translation:** Chapters translated by a server wait for a network instead of failing without one.
- **Translation:** When Android's translator lacks a language, the message names it and says how to add it.
- **Settings:** Search finds settings pages, the choices inside a setting and everyday words such as "fingerprint".
- **Settings:** *Advanced* asks before it clears cookies, WebView data, trusted extensions or per-series settings.
- **Video player:** An episode stopped near its end, or partway through watching it again, continues from where you left it.
- **Video player:** *Playback quality* lists every quality the site has.
- **Video player:** Skipping the closing credits automatically goes straight to the next episode.
- **Video player:** The controls stay on screen while a screen reader is on.
- **Video enhancement:** Its settings offer the mpv add-on when it isn't installed.
- **Entry page:** The chapter list says what hides chapters, such as excluded scanlators or filters, and can show them again.
- **Entry page:** The main button offers to install or trust a title's extension, or to sign in, when that keeps the title from opening.
- **Entry page:** Deleting your own cover can be undone.
- **Comic & Book readers:** The *Table of contents* shows long chapter names whole and names each chapter's group when there are several.
- **Library:** Library and History say how many titles are hidden because their sources are off.
- **Library:** An empty category names the filters hiding its titles and can clear them.
- **Library:** Updating a single title or part of the library says how it went, and why a title failed.
- **Library:** The duplicate warning recognises a title by its other names.
- **Updates:** Episodes show a picture from their source, with the series cover in its corner.
- **Browse:** Searching *Sources* finds the ones you turned off and offers to turn them on.
- **Browse:** *Local source* says why a series, chapter or file doesn't show.
- **Global search:** A source that fails to answer offers *Retry*.
- **Migration:** The name you gave a series can move with it.
- **Sync:** *What syncs* lists every synced setting, including those set in a reader, in the player or while browsing.
- **Backups:** Google Drive, your sync server or a folder can be set up while creating or restoring a backup.
- **Profiles:** A profile can be deleted without archiving it first.
- **Appearance:** Text is easier to read on its background in every theme.
- **App:** The buttons for selected titles and chapters show their whole names, with the rest under *More*.
- **App:** Errors say when you are offline, a site can't be reached or a source took too long.
- **App:** A chapter or episode whose extension is missing or untrusted offers to install or trust it.
- **App:** On wide screens, going back from a page opened in the side menu returns to the series you were on.
- **App:** With a keyboard, a clear frame shows what is selected, and Tab reaches the buttons of the readers and the player.
- **App:** Screen readers say a cover's title and unread count, and whether a chapter is read.

### Fixed

- **Browse:** Clearing a source's search and filters shows *Popular* again.
- **App:** With *Require unlock* on, returning to an open chapter, book or video asks for the unlock.
- **App:** A video in picture-in-picture no longer keeps a locked app open.
- **App:** The app no longer freezes at launch when the storage folder is slow to answer.
- **App:** Katari returns to the page and search you left after Android closes it in the background.
- **App:** Buttons at the bottom of a page and messages with *Undo* stay above the on-screen keyboard.
- **App:** Buttons, choices and tab names are no longer cut off at large text sizes.
- **App:** Screen readers say a slider's name and value, and whether a switch is on.
- **App:** Selecting the search icon puts the cursor in the search field.
- **App:** "Just now" and "Today" keep up while a screen stays open.
- **Downloads:** Removing a title from one profile no longer deletes downloads another profile still has.
- **Sync:** Titles merged on one device stay merged on the others.
- **Sync:** Allowing mobile data starts a first download that was waiting for Wi-Fi.
- **Comic reader:** Choosing *Smart fit* or starting a zoomed page at its *Center* no longer crashes the app.
- **Comic reader:** A zoomed page no longer shows around the edges of the pages beside it.
- **Comic reader:** A chapter picked from the *Table of contents* opens where you left off in it.
- **Comic reader:** Turning back into a chapter or dragging the slider to its end no longer marks it as read.
- **Comic reader:** Going to a chapter that can't load says why and offers *Retry*, instead of doing nothing.
- **Comic reader:** Pages no longer go blank for a moment as they finish loading.
- **Comic reader:** Translated text shrinks to fit its speech bubble.
- **Book reader:** *Retry* is offered whenever a book or chapter couldn't be loaded from its source.
- **Book reader:** Footnotes in some books no longer lose their first words.
- **Book reader:** A book left at a picture opens at that picture.
- **Book reader:** Back clears selected text instead of leaving the book.
- **Book reader:** A search match no longer hides behind the keyboard.
- **Video player:** In mpv, a video whose subtitles load slowly no longer ignores pause or plays on after you leave it.
- **Video player:** In mpv, an audio track you don't play no longer keeps a video from starting when it loads slowly or not at all.
- **Video player:** In mpv, the controls no longer cover styled and picture subtitles.
- **Video player:** In mpv, *Fill* no longer cuts off styled and picture subtitles.
- **Video player:** Opening another episode replaces the one in picture-in-picture.
- **Video player:** Chapters and notifications no longer open inside the picture-in-picture window.
- **Translation:** A chapter whose translator failed partway no longer counts as translated.
- **Translation:** Chapters no longer stay at *Waiting for download* after their download has finished.
- **Translation:** Translators that list each variant of a language, such as Chinese, no longer refuse it.
- **Text-to-speech:** Opening another profile no longer leaves it without a speech engine.
- **Entry page:** Chapters hidden by a filter are no longer counted as missing.
- **Entry page:** A series that stopped releasing no longer shows an expected release or appears in *Upcoming*.
- **Merged entries:** Unmerging after changing the main title gives each title back its own name and notes.
- **Merged entries:** A merge of versions stays in the version you are reading, with *Resume* and after marking a chapter as unread.
- **Merged entries:** The unread count in the library counts each chapter once when several sources have it.
- **Library:** Making a new category while adding titles no longer drops them.
- **Library:** Cover grids keep the same titles in view when the phone turns.
- **Notifications:** Download, translation and enhancement notifications no longer show titles from a locked profile.
- **Profiles:** Shortcuts and notifications open the right tab in a profile with its own theme.

## [3.14.2] - 2026-12-23

### Fixed

- **Browse:** Resetting a source's filters no longer crashes the app.

## [3.14.1] - 2026-12-21

### Performance

- **Library:** A large library opens faster.
- **Updates:** *Updates* opens faster with a large library.

### Fixed

- **Feeds:** The count of new items at the top of a feed goes away once one of them is on screen, instead of when you reach the top.
- **Comic & Book readers:** The *Book* page turn follows slanted swipes like level ones.
- **Video player:** The skip button shows while the controls are locked.
- **Video player:** The brightness set in the player no longer applies to the loading and error screens.
- **Video player:** An episode keeps loading or playing when its source's extension updates.
- **Downloads:** An episode download carries on when its source's extension updates.

## [3.14.0] - 2026-12-19

### Added

- **Feeds:** Sources can offer feeds of their own, such as new chapters or the series you follow.
- **Feeds:** Feeds of new chapters show each release with its chapter and time.
- **Feeds:** *Add as feed…* turns a source's current search into a feed.
- **Feeds:** Each feed can have its filters edited and hide entries already in your library on its own.
- **Feeds:** Wide windows list your feeds in the sidebar.
- **Feeds:** The feed list counts each feed's new items.
- **Feeds:** The feed list shows when each feed last updated.
- **Feeds:** *Open in WebView* is offered when more items fail to load.
- **App:** Sources can ask you to sign in.

### Changed

- **Feeds:** Feeds is its own tab instead of part of Browse.
- **Feeds:** *Filtered feed…* adds a feed instead of only saving a preset.
- **Feeds:** Chronological feeds check for new items when opened.
- **Feeds:** Feeds whose source is turned off, not installed or no longer offers them are kept instead of deleted.
- **Feeds:** Pressing *Feeds* again opens the feed list.
- **Immersive view:** Tapping a clip pauses it, and holding it plays at 2x.
- **Immersive view:** Controls stay on screen.
- **Entry page:** *Related entries* moved from the ⋮ menu to the buttons under the details.
- **Merged entries:** All titles in a merged entry share the main title's viewer settings.

### Improved

- **Feeds:** Moving to where you were on another device can be undone.
- **Feeds:** *Add feed* marks the feeds you already have.
- **Feeds:** *Manage feeds* can turn on or install a feed's missing source.
- **Feeds:** *Undo* after removing a feed stays after *Manage feeds* closes.
- **Immersive view:** Titles without chapters show their cover instead of an empty page.
- **Immersive view:** Load failures and the end of the feed show on the last page.
- **Immersive view:** The library button offers categories and merging.
- **Immersive view:** Refreshing keeps your place.
- **Translation:** A language pair that can't be translated can be changed from the message.
- **Comic reader:** The *Book* page turn carries the background with pages whose edges match it.
- **App:** Messages can be swiped away.

### Performance

- **Comic reader:** Long strip pages show sooner.
- **Comic reader:** Pages open sooner with *Crop borders* or the *Auto* background.

### Fixed

- **Comic reader:** Animated pages play only while on screen.
- **Feeds:** Refreshing no longer loses new items below a series the source moved back to the top.
- **Feeds:** A newly added feed shows at once.
- **Feeds:** A place from another device that can't be found is no longer searched for on every open.
- **Comic reader:** GIF pages open.
- **Comic reader:** Animated pages play at their proper speed.
- **Book reader:** Chapters downloaded by older versions keep their source's language.
- **Video player:** The next episode no longer opens at the previous episode's position in certain cases.
- **Library:** *Shuffle again* and sort changes return to the top.
- **App:** Messages no longer run off the edge of medium-width windows.

## [3.13.1] - 2026-12-16

### Performance

- **Comic reader:** Pages appear sooner with *Scaling filter* on *Standard* and *Sharpening* off.

### Fixed

- **Comic reader:** Lifting one finger of a pinch before the other no longer scrolls the long strip away from where it was.

## [3.13.0] - 2026-12-16

> Before updating: Syncing needs sync server 1.4.0, so update your server first, or this device stops syncing until you do.
> Before updating: The update deletes downloaded text recognition models, and they download again the next time Katari recognises a page's text.

### Added

- **Image enhancement:** *Upscaling* enlarges comic pages with models that run on your device.
- **Image enhancement:** *Add a model* adds your own upscaler from a PyTorch, safetensors or ncnn file.
- **Image enhancement:** *Enhance* in a chapter's download menu upscales downloaded chapters in the background.
- **Image enhancement:** *Auto-enhance* upscales new chapters as they arrive and the chapters ahead of the one you read.
- **Comic reader:** Pages upscale as they open, the page on screen first, with a sparkle by its number while it works.
- **Comic reader:** On Android 13 and later, *Scaling filter* offers *FSR 1* for sharper enlarged pages.
- **Comic reader:** On Android 13 and later, *Sharpening* sharpens pages from 10% to 100%, in long strip and paged modes alike.
- **Video enhancement:** *Anime4K* upscales anime as it plays in mpv, with a *Mode* and *Strength* to pick in the player's *Picture* tab.
- **Video enhancement:** *Add a model* adds your own mpv .glsl shader to the upscalers.
- **Entry page:** *Updates* has *Download new chapters* and *Translate new chapters*, each set to *Library*, *Always* or *Never* for the series.
- **Browse:** *Filter sources* has a *Find a source* field that matches a source's name or language.
- **Sync:** Upscaling models you add sync to your other devices.

### Changed

- **Comic reader:** *Translate new chapters*, with *Library*, *Always* and *Never*, replaces *Translate downloads* in the text languages sheet.
- **Entry page:** A chapter's translation mark sits in the line under its title instead of on its download button.
- **Translation:** Translation servers on your local network can use plain HTTP.
- **App:** Katari requires Android 12 or later.

### Improved

- **Global search:** A line above the results counts the sources that have answered, in place of the thin bar under the search field.
- **Comic & Book readers:** The *Book* page turn carries the page's margins with it, such as the space under the status bar.
- **Comic & Book readers:** Page numbers move with their page as it turns.
- **Translation:** A text recognition model download that loses its connection waits for the connection to return and carries on instead of failing.
- **Video player:** Text and controls on the see-through panels have a soft outline, so they stay readable over bright pictures.

### Removed

- **Settings:** *App language* no longer offers Amharic, Burmese, Cebuano, Danish, Georgian, Javanese, Kannada, Khmer, Kurdish (Kurmanji), Malayalam, Marathi, Norwegian Nynorsk, Sakha, Southern Kurdish, Telugu and Uzbek, which were less than a tenth translated.

### Fixed

- **Profiles:** Opening another profile applies that profile's theme and its light or dark choice at once.
- **Comic reader:** A chapter that finishes translating in the background while it is open shows its translation without reopening it.
- **Translation:** Saving a different address for a translation server asks for your consent again before any text goes to it.
- **Translation:** Arabic text recognised on a page comes out in reading order.
- **Video player:** Streams played in mpv no longer jump to a quality the connection can't keep up with once they have buffered ahead.
- **Statistics:** *When you read* names the hour you usually read around, even when your busiest hours span two parts of the day.
- **Browse:** *Updates pending* on *Extensions* lists every extension update, even when a store or content type filter is on.

## [3.12.1] - 2026-12-12

### Changed

- **Video player:** The panels behind the controls are see-through, so the picture shows through them.

### Fixed

- **Appearance:** Dividers and card frames show on sheets in the dark *Default* theme.

## [3.12.0] - 2026-12-11

> Before updating: Syncing needs sync server 1.3.0, so update your server first, or this device stops syncing until you do.

### Added

- **Video player:** *Find online* in the player's *Subtitles & audio* tab finds subtitles for the episode on OpenSubtitles and adds the one you pick.
- **Video player:** *Audio timing* in *Subtitles & audio* plays the sound up to 10 seconds earlier or later, and each sound output, such as Bluetooth headphones, keeps its own.
- **Video player:** You can turn off *Hardware decoding* for videos that show green, black or broken pictures.
- **Comic & Book readers:** *Page turn* replaces *Animate page transitions*, and its *Book* choice turns pages like the leaves of a printed book under your finger.
- **Book reader:** *E-ink screen* turns pages without animation and refreshes the screen as you read to clear ghosting.
- **Book reader:** The *Ink* theme shows black text on pure white.
- **Book reader:** *Text weight* sets body text to *Regular*, *Semibold* or *Bold*.
- **Browse:** On a source without filters, a button with your search brings its results back after you switch to *Popular* or *Latest*.
- **Browse:** *Save as preset…* in a source's ⋮ menu saves the search on screen as a preset that *Add feed* lists.
- **Sync:** Subtitles you add to episodes sync to your other devices.
- **Sync:** *Keep mine* offers *Keep on every device*, which sends your value to your other devices, beside *Keep only on this device*.
- **Sync:** *Keep all mine* keeps your value for every setting one sync changed.
- **App:** Wide windows show a sidebar that names every tab and *More*'s pages, with your profile and sync status at its foot.

### Changed

- **Appearance:** The *Default* theme takes its colours from Katari's icon, with deep indigo and clay accents when dark and dark blue on cream when light.
- **Appearance:** Titles, headings and figures use the Murecho typeface.
- **Library:** Updating moved from the refresh icon in the bar into ⋮.
- **Updates:** *Update library* moved from the bar into ⋮.
- **Browse:** The search field in the bar searches all your sources, in place of the *Global search* button on *Sources*.
- **Browse:** Extensions have their own search field, *Find an extension*, above their list.
- **Browse:** A source's search field takes the title's place in its bar.
- **Entry page:** Actions are chips that wrap onto more lines instead of a row that scrolls.
- **Entry page:** The time spent on a title is a chip among its actions instead of a line above the description.
- **Comic reader:** The top and bottom bars float as panels set in from the screen's edges.
- **Comic reader:** *Flash on page change* became *E-ink screen*, which also turns pages and shows the reader's bars without animation.
- **Book reader:** The top and bottom bars float as panels set in from the screen's edges, in the reading theme's colours.
- **Video player:** The controls sit on panels in the app theme's colours, light in a light theme, instead of straight on the video.
- **Video player:** The loading and error screens take the app theme's background instead of black.
- **Video player:** With a mouse, the controls under the video are one bar with the timeline on top and the times at its ends.
- **Sync:** The notice that settings arrived from your other devices offers *Review*, which lists what that sync changed, instead of *Keep mine* for all of it.
- **Settings:** The settings pages are sorted into four named groups: *Reading and watching*, *Library and sources*, *Your data* and *App*.
- **Settings:** The search field at the top of the settings list shows matching settings in the list's place, instead of on a search screen of its own.

### Improved

- **Browse:** *Add feed* offers *Filtered feed…* only for sources that have filters.
- **Comic reader:** On e-readers such as Onyx BOOX, *E-ink screen* has the device refresh its whole screen instead of flashing the page.
- **Video player:** Subtitles rise above the controls while they show, instead of being covered by them.
- **Video player:** A video whose hardware decoder fails, at the start or partway through, carries on with another decoder instead of stopping.
- **Sync:** Settings your other devices changed that you haven't looked at yet put a dot on the sync icon and a row at the top of the *Sync* page.
- **App:** When a bar runs out of room, its icons fold into ⋮ before its title is cut short.

### Fixed

- **Browse:** A source without filters no longer shows a *Filter* button that opens an empty sheet.
- **Book reader:** Margins and indents stay on the side the book puts them when Katari's language is written right to left, such as Arabic.
- **Statistics:** A long top genre on a recap's summary card gets a line of its own instead of being cut short.
- **App:** The keyboard's search key closes the keyboard instead of opening it again.
- **App:** A title or the *Download queue* opened from a notification or a shortcut opens when the Library or More tab is hidden.

## [3.11.2] - 2026-12-10

### Changed

- **Downloads:** A downloaded chapter's button shows a check inside a ring instead of a filled circle.

### Improved

- **Updates:** A group's download button shows a piece for each chapter in every state, not only when it's partly downloaded.
- **Translation:** When the translate toolbar runs out of room, its tools fold into ⋮ before the languages are cut short.
- **App:** Notices in narrow windows and at large font sizes put their buttons under the text instead of squeezing it into a narrow column.

### Fixed

- **Video player:** Intro and credits marks on the timeline no longer take the played part's colour in themes such as *Strawberry Daiquiri* and *Yotsuba*.
- **Translation:** Translating or selecting text on a comic page no longer crashes Katari when the page's cached copy was cleared while you read.

## [3.11.1] - 2026-12-06

### Changed

- **More:** The app logo no longer sits above your profile at the top of *More*.
- **Notifications:** Going back from a chapter or episode opened from a notification shows its title's page instead of the library, when Katari was closed.

### Improved

- **Browse:** Sites see Katari as the Chrome version its WebView runs, with the browser details that version of Chrome sends.

### Fixed

- **Library:** A Random sort set to shuffle again *When I finish a title* draws a new order right after you finish a title in the reader, not the next time the library opens.
- **Comic reader:** A page whose download stalled loads again as soon as you turn to it, instead of after the download times out.
- **Browse:** Sites that need third-party cookies work in WebView.
- **Entry page:** Saving a cover that hasn't loaded, or an animated one, reports a failure instead of saying it was saved.
- **Entry page:** The *Release estimate* dialog no longer crashes Katari.
- **App:** Opening a system settings page the device lacks, such as *Install unknown apps* on Android TV, shows a message instead of crashing Katari.

## [3.11.0] - 2026-12-05

### Added

- **Browse:** A feed opens where you left it on another device, with the same *Seen before* line, when *Saved feeds* syncs.
- **Browse:** Your other devices show the feed you last picked when *Saved feeds* syncs.
- **App:** Dialogs with 20 or more choices, such as categories or scanlators, have a field that filters them.

### Changed

- **App:** Sheets open as a panel in the middle of a wide window, as tall as their content, instead of at its side.

### Improved

- **Browse:** *Add feed* lists sources beside the picked source's feeds in wide windows.
- **Migration:** The titles to migrate to show as cards with large covers in wide windows.
- **Entry page:** Possible duplicates of a title you add to the library show as cards with large covers in wide windows.
- **Viewer settings:** The settings panel in the readers and the player is wider in wide windows.
- **App:** Sheets with tabs, such as the library's settings, show their tabs side by side in wide windows.
- **App:** A dialog with more choices than fit its height spreads them across columns in wide windows.

### Fixed

- **Video player:** A show whose source lists each season as its own title finds intro times under the show's name, not under names such as "Season 3".

## [3.10.1] - 2026-12-03

### Improved

- **Browse:** An extension whose install waits on Android's prompt says *Waiting for you to confirm*, with a button that brings the prompt back.

### Fixed

- **Browse:** Katari no longer stops responding when Android's prompt to install an extension is left unanswered for a few minutes.
- **Browse:** An extension install started just before you leave Katari shows Android's prompt when you come back, instead of waiting without one.

## [3.10.0] - 2026-12-02

> Before updating: Katari stops loading extensions built with SDK 4.x, so check that their stores offer SDK 5.0 builds first.

### Added

- **Book reader:** Books written in vertical columns, such as Japanese novels, read that way, and *Writing* turns any book's text vertical or horizontal.
- **Book reader:** Readings such as furigana show in small text above the words, and *Show readings* hides them.
- **Book reader:** Emphasis dots show above the words a book marks with them.
- **Book reader:** *Paragraph spacing* and *First-line indent* can replace the book's own.
- **Book reader:** *Letter spacing* and *Word spacing* can widen the text.
- **Backups:** A destination's page lists the backups it keeps with their size, and each can be restored, saved as a file or deleted.
- **Backups:** The *Storage location* page has *Open folder*, and the *Sync server* page has *Open on the web*.

### Changed

- **Browse:** Extensions built with SDK 4.x need an update, since Katari loads only those built with SDK 5.0.
- **Browse:** The languages you pick in *Filter extensions* no longer count as a filter, and *Reset* leaves them alone.
- **Book reader:** Text settings have a *Text* tab of their own.
- **Book reader:** *Hyphenation* breaks long words at the end of a line in any text alignment, not only in justified text.
- **Book reader:** A book that turns its pages right to left opens turning that way in the sideways paged modes.
- **Book reader:** Paragraphs keep the spacing the book gives them, without the gap the reader added around each one.

### Improved

- **Updates:** *Upcoming* says when nothing new is expected from your library, instead of staying blank.
- **Browse:** *Filter extensions* lists *Your languages* above *Other languages*, and a language you tick stays in place until you reopen the filter.
- **Browse:** *Clear* unticks all of *Your languages* at once.
- **Browse:** *Filter extensions* picks stores with chips and leaves them out when you have one store.
- **Browse:** *Reset* sits beside *Done* in the filter sheets instead of in the ⋮ menu.
- **Global search:** A search that finds nothing in any source says so, instead of showing a blank page.
- **Backups:** The *Automatic backups* row shows each destination's state, such as a failed try.
- **Settings:** *Data and storage* opens with *Storage*, which names each disk and shows how much of it is free.
- **Settings:** Each cache in *Data and storage* has its own row with its size and a *Clear* button.
- **Settings:** Rows that open a page of their own end in an arrow.
- **App:** Language lists name each language in the app's language with its own name under it, in alphabetical order.
- **App:** Searching a language list finds a language by either of its names.

### Fixed

- **Browse:** A language that stores spell in different ways, such as Traditional Chinese, shows as one row.
- **Browse:** Turning a filter on no longer leaves its summary row scrolled out of view above the list.
- **Sync:** A show whose source splits it into seasons takes its seasons in when it joins the Library from another device, instead of standing beside them.
- **Appearance:** Cards and fields on a sheet stand out from it in the light *Default* theme.
- **App:** A search field on a sheet no longer blends into the sheet.

## [3.9.1] - 2026-12-01

### Changed

- **Backups:** A device's Google Drive folder takes the device's name in Katari and is renamed along with it.

### Improved

- **Backups:** A destination's page shows *Backing up…* while a backup to it runs.
- **Statistics:** A year recap opened on one device is no longer marked new on your other devices.
- **Statistics:** The year recap notification goes away once the recap is opened on any device.

### Fixed

- **Sync:** Reading sessions of a migrated title no longer keep syncing back and forth between devices.

## [3.9.0] - 2026-12-01

> Before updating: Syncing needs sync server 1.2.0, so update your server first, or this device stops syncing until you do.

### Added

- **Library:** *Shuffle again* sets when the Random sort draws a new order, from only when you choose it to every week or when you finish a title.
- **Library:** *Remove* lists the titles that leave with a merged entry.
- **Merged entries:** A merge is either *Versions of one story* or *Parts, one after another*.
- **Merged entries:** A merge of versions lists each chapter once and reads on in the version you read last.
- **Merged entries:** *Manage merge* names the merged entry that holds a season and offers *Move here*.
- **Merged entries:** A season its source stops listing stays in the show, unlocked and marked as no longer listed.
- **Merged entries:** *Merge* on titles that can't be merged says why and names them.
- **Merged entries:** Each match in a possible-duplicates warning can be merged with the title.
- **Backups:** Backups can go to Google Drive, which keeps them in a folder of your Drive, one per device.
- **Backups:** Your sync server can keep device's backups.
- **Backups:** *Restore backup* lists the backups each destination keeps, and each can be downloaded, saved as a file or deleted.
- **Backups:** Each destination has a page with its last backup, its latest failure, *Back up now* and how many backups to keep.
- **Sync:** A device can use the server only for backups and switch to syncing later.
- **Sync:** A password reset from the server hands over a code, and you choose the new password in Katari.
- **Sync:** A katari-sync link, from a message or a web page, opens Katari's code entry.
- **Setup:** The first page offers *I use Katari on another device* to link this device to your sync server.
- **App:** Rows in reorderable lists move one place with Alt and the up or down arrow, and to the top or bottom with Alt and Home or End.

### Changed

- **Library:** Each category keeps its own random order.
- **Merged entries:** *Merge with…* is the one action for merging, in the Library, on an entry page and in Browse.
- **Merged entries:** A new main title keeps the merged entry's name, notes and settings.
- **Merged entries:** *Merge* and *Manage merge* show the merged entry, its main title and what each change does.
- **Statistics:** A merged entry ranks as one title with all its time.
- **Notifications:** New items of a merged entry arrive in one notification.
- **Backups:** Automatic backups go to the destinations you choose.
- **Sync:** Invites go in the same code entry as a linked device's code.
- **Sync:** A disabled account pauses syncing until the server's admin enables it again.

### Improved

- **Library:** Search finds a merged entry by any of its titles.
- **Library:** The search field keeps its room in a narrow window, and buttons that don't fit move into the ⋮ menu.
- **Merged entries:** *Merge with…* lists the five *Likely matches* first, then every title of the same kind.
- **Merged entries:** A merged entry says how many of its titles couldn't refresh.
- **Sync:** *Changed on other devices* describes every synced setting.
- **Sync:** *Changed on other devices* names the profile each change belongs to.
- **Sync:** A reset or outdated server is explained, and syncing resumes by itself once it is set up or updated.
- **App:** Sheets with tabs open at the tab you used last while Katari runs.
- **App:** The update sheet lists the changes of every release since yours as one list per kind, with fixes folded.

### Performance

- **Library:** A large library loads faster.
- **Sync:** Syncing a large library finishes sooner.

### Fixed

- **Entry page:** Opening a long entry no longer ends in *Can't reach your other devices* while the server is fine.
- **Statistics:** The page stays at its top when the recap banner or goal strip loads in.
- **Statistics:** The year recap marks appear when a new day starts while the app is open.
- **Sync:** *Changed on other devices* no longer shows another setting's values, or crashes, as a menu's changes keep arriving.
- **Sync:** A show merged by its source arrives on your other devices with its season list.
- **Sync:** Disconnecting while the account is disabled still frees this device's place on the server.

## [3.8.0] - 2026-11-29

### ✨ Added

- Intro and credits times also come from IntroDB.

### 🔄 Changed

- Intro and credits settings have a page of their own in the anime player settings.
- A History row opens the chapter or episode it shows, not the next one.

### 🧩 Improved

- Viewer settings mark each setting a title changes, with its own reset.
- Resetting viewer settings can be undone.
- The video player names a marked intro or credits next to the time and in the seek preview.
- Each intro times service in the player lists the parts and times it found.
- Tabs sit closer together, and a tab row fades where more tabs are hidden.
- A new profile gets a colour that stands apart from the existing profiles.

### 🐛 Fixed

- When an intro times service fails, the player says so instead of blaming the connection.
- The card between chapters in the comic reader is readable on any page colour.

## [3.7.1] - 2026-11-29

### 🐛 Fixed

- Installing an extension with the Legacy installer no longer crashes the app.

## [3.7.0] - 2026-11-28

### ✨ Added

- Bring over turns a backup from Mihon, Aniyomi, LNReader or one of their forks into a Katari backup.

### 🔄 Changed

- Restore backup takes only Katari backups and sends another app's backup to Bring over.
- A new profile's name field starts empty, with the suggested name greyed in.

### 🧩 Improved

- Setup and the Library show a restore's progress and then its result.
- Setup's last page offers the extensions a restored library needs.
- Restore backup and Bring over show how much of a large file they have read.
- Restore backup names the chosen file and says plainly why it can't restore it.
- A partly downloaded group in Updates shows how much of it is downloaded.
- Buttons whose labels don't fit side by side stack instead of wrapping, and a screen's main buttons keep to its content column.
- Tonal buttons and info cards no longer outweigh the main button in the dark Default, Green Apple, Strawberry Daiquiri and Yotsuba themes.

### ⚡️ Performance

- A first sync writes about half as much to storage.

### 🐛 Fixed

- Chapters of a profile this device doesn't sync no longer reach the sync account.
- With sync on, restoring into a profile made after deleting another no longer fails.
- A backup restored into a second profile keeps its reading activity there.
- Start downloading now works on a group of chapters in Updates.
- A source whose name was never recorded shows its ID instead of a blank name.
- A web page a site serves in place of a cover is no longer saved as the cover.
- Reopening the app after Android closed it during setup no longer opens setup twice.
- In a wide window, screens opened from setup no longer show the navigation.

## [3.6.0] - 2026-11-25

### ✨ Added

- Default subtitle look settings.

### ⚡️ Performance

- Syncing a large library is much faster, most of all on a device's first sync.

### 🐛 Fixed

- A device new to sync shows the full chapter list of each library entry, and its first refresh no longer fills Updates with old chapters.
- The destination dragged in the navigation editor stays under the finger when settings show in two panes.

## [3.5.0] - 2026-11-24

### ✨ Added

- A Display panel on every cover screen: library, catalogs, feeds, library search, related entries and migration search.
- Pinch a cover grid to resize covers.
- Cover-only grid and cover size in catalogs, feeds and related entries.
- Extra small cover size.

### 🔄 Changed

- Catalogs and feeds share one layout, and a source can keep its own.
- The Auto cover size is replaced by Medium.

### 🐛 Fixed

- Covers from single-type sources no longer show a type badge, and type badges follow the Entry type badge setting.

## [3.4.5] - 2026-11-23

### 🧩 Improved

- Changed on other devices says what each change was, such as the old and new value or the filter that was turned on.

### 🐛 Fixed

- Signing in to sync no longer fails when you have reading time in chapters that were later deleted.
- Duplicate detection's settings show up in settings search, and What syncs lists them so you can choose them one by one.

## [3.4.4] - 2026-11-22

### ⚡️ Performance

- In the Long strip and Long strip with gaps modes, upcoming pages are decoded ahead, so tall pages show as soon as they scroll into view instead of staying blank during a fast scroll. Pages leaving the screen no longer make the scroll stutter.

## [3.4.3] - 2026-11-20

### 🐛 Fixed

- Recap pages that show covers appear at full size instead of shrunk.

## [3.4.2] - 2026-11-20

### ✨ Added

- The mpv add-on has a Check for updates row in the anime player settings.

### 🐛 Fixed

- Video no longer skips a stretch or falls out of step with its audio when the host briefly refuses a segment or stops sending one partway.
- The recap story fills the whole window. On wide windows the side navigation no longer stays beside it.

## [3.4.1] - 2026-11-17

### 🐛 Fixed

- You can pause a video while it is still loading.
- Extra dim does not skip big value on lowest level.

## [3.4.0] - 2026-11-16

### ✨ Added

- The player plays at any speed from 0.25x to 4x.
- Extra dim. Keep swiping brightness down past its lowest level to make the picture darker than the screen can go.

### 🔄 Changed

- Holding the video plays it at twice the speed you chose, instead of always at 2x.
- Manga, anime and books have new type icons.
- A full resync waits for Wi-Fi when changes do, unless Use mobile data for changes is on.

### 🧩 Improved

- Changes made offline sync as soon as the network is back.
- Disconnecting from sync takes effect at once, even offline. Your other devices stop listing this one once the server can be reached.
- Changes made while syncing is paused, or while they wait for Wi-Fi, count as unsent when you disconnect.
- The sync page says when synced changes wait because a device's clock is off. Setting the time automatically on every device fixes it.
- The sync page lists covers and fonts another device added that never reached the server.

### 🐛 Fixed

- Reading on a device whose clock is behind no longer loses to an older position synced from another device. At the first sync, the position read last is kept.
- An entry you add back, or migrate back to, after migrating away from it stays in the library on your other devices too.
- When two devices answer the same migration question differently, the later answer decides on every device.
- Changed on other devices lists a setting for 14 days after it reaches this device, even when the change itself is older.
- Keep mine is no longer offered for a setting you changed here after another device's change arrived.
- A chapter or episode renamed by its source or on another device keeps its download.
- The library's download badge counts only downloads of chapters and episodes the entry still has.
- Badges that don't fit beside a cover's unread count move to a second line instead of covering it.
- After the phone switches networks, the first requests to a source no longer hang until they time out.
- Video no longer plays out of step with its audio track after a short network drop. The player asks again for what failed, and if it still can't get it in time, playback stops with an error and keeps your place.
- Native crashes recorded while telemetry was off are no longer sent once it is turned back on.

## [3.3.3] - 2026-11-15

### 🧩 Improved

- Statistics is easier to read. Each section leads with one large figure, and the Overview groups its cards by what they cover: today, the chosen period, the last 12 months and the library.
- The period's total, its chart and its split by type share one card, which shows a bar's own figures when you tap it.
- Activity lists show each title once a day, under a header with the day's total. Tap a title's count for its episodes or chapters, or a day for its sessions. A title's own list shows each chapter or episode once a day and marks the ones finished that day.
- A title's Your activity sheet shows the time spent, your progress and the last 12 months, with See activity for each day.
- Recaps lists the years first, then each finished month with the time spent in it.

### 🔄 Changed

- Progress and By media are now one Library card, and Activity patterns is now When you read.
- With a daily goal set, today's time and the goal streak show at the top of the Overview instead of replacing the daily average.

### 🐛 Fixed

- Earlier, from history, adds up to the same total as its list of titles. A title with more recorded sessions than history no longer lowers the total or drops a type from it.
- Updating a few picked entries no longer changes when Updates says the library was last updated, and no longer hides a newer update of the whole library from another device.
- The player's skip button sits on the timeline instead of high above it, and moves down to the edge when the controls hide.

## [3.3.2] - 2026-11-13

### ✨ Added

- Subtitle timing in the player's settings moves subtitles earlier or later, in 0.1 s steps.

### 🔄 Changed

- A title's own reader or player value syncs only while its setting syncs on this device.

### 🧩 Improved

- Turning sync back on for a setting this device changed in the meantime asks whether to keep the account's value or this device's.
- What syncs lists the settings you chose one by one.

### 🗑️ Removed

- Swiping sideways on the video no longer seeks. Double tap a side or drag the timeline instead.

## [3.3.1] - 2026-11-12

### 🐛 Fixed

- Various sync fixes

## [3.3.0] - 2026-11-12

> Sync in this version needs sync server 1.1.0. Update the server first, or sync stops until you do.

### ✨ Added

- Download on another device asks another device on your sync account to download chapters. The other device downloads them once the entry is in its library and shows a notification for chapters it couldn't download. A device that is offline gets the request when it next syncs, within a week.
- Sync mode in the Sync settings offers Instant: Katari stays connected while closed, so changes and download requests from your other devices arrive at once.
- The top of Updates shows a running library update's progress and what it has found so far, with Cancel.

### 🔄 Changed

- A new General settings page holds the app language, the date and time formats, and the battery optimization settings, which were in Appearance and Advanced.

### 🧩 Improved

- The update report shows a running update's progress, the entries it is checking and Cancel. A finished report says how long the update took and how many entries it checked.
- When one error fails entries on several sources, the update report lists it once with one retry, and Failed offers Retry all.
- Update report rows show the entry's type and source, and new chapters are named and open as they do in Updates.
- "An update is already running" offers View, which opens the running update's report.
- The Sync page lists your devices as soon as it opens and marks the ones connected now.

## [3.2.1] - 2026-11-11

### ✨ Added

- A long press on the sync icon syncs at once.

### 🔄 Changed

- The Tablet UI setting in Appearance is now called Wide layouts.

### 🧩 Improved

- AniSkip and TheIntroDB find intro and credits times for later seasons, reading the season from the source's season groups or episode names.
- You change a service's intro times match on one page that picks the series, season and episode and shows its times before you use them.
- The player's episode list, the manga reader's chapter list and the book reader's table of contents open with the current item in the middle.

### 🐛 Fixed

- In the long strip, a page loading above the one you're reading no longer pushes it down, and a page you scroll back to keeps its height.
- Opening a chapter in the long strip no longer loads the previous chapter or switches to it.

## [3.2.0] - 2026-11-10

### ✨ Added

- The Library, the Extensions tab and the extensions sheet offer to install or uninstall the extensions you installed or uninstalled on your other devices. Installed extensions in What syncs turns this off.
- Katari loads extensions built with SDK 4.1, whose sources can use sites that only work with their scripts running.

### 🧩 Improved

- A chapter read or marked as read on another device has its download deleted by your after-reading settings, as one read on this device does.
- The automatic background reaches the long strip's sides, taking the colours of the gaps between panels down each page, and fills the space around a two-page spread.
- In the subtitle editor, you drag subtitles by their lines, they snap to guides, and a position grid has a Recenter button. Each title keeps where its subtitles rest, and they stay inside the video wherever you move them.
- A wide side sheet's content fills the sheet instead of a narrow column in its middle.

### 🐛 Fixed

- Long strip pages meet without a line between them at any zoom.
- With the page slider at the side, the reader's toolbar fits its buttons instead of stretching across the page with the buttons at one end.
- A source's immersive view hides the side dock in large windows.
- Previous and Next over a video now dim while another episode opens.
- With mpv, a stream with separate audio shows loading until its audio is in, instead of a still picture, and its subtitles no longer delay the start.

## [3.1.3] - 2026-11-10

### 🐛 Fixed

- The app no longer crashes when you open a chapter or episode from a title, or switch to another app while a title is open.

## [3.1.2] - 2026-11-09

### 🔄 Changed

- The immersive feed no longer saves progress or adds to History.

### 🧩 Improved

- Tablets, foldables and phones in landscape open sheets at the side of the window you pressed, each with a close button.
- In large windows, short choices such as the profile switcher open beside their button, and side sheets lay out their rows in two columns.
- The immersive feed shows a loading title's cover and name, loads the next two titles ahead, and offers Next title when media fails to load.
- Extension filter pills open the filter, and the filter can search languages.
- The player's skip button stays readable over dark credits.

### 🐛 Fixed

- With mpv, a video paused for several minutes no longer drops frames shortly after it resumes.

## [3.1.1] - 2026-11-09

### ✨ Added

- History names the other device a title was last read on.

### 🔄 Changed

- Background sync runs every 30 minutes unless you pick another interval.

### 🧩 Improved

- Changes reach your other devices closely to real-time instead of after a pause of several seconds.
- The sync status icon also shows on Updates, History and Statistics, and at the foot of the side dock on wide windows.

### ⚡️ Performance

- Sync no longer checks for changes every few seconds while the app is open with nothing to send, and each run reads less of the database.

### 🐛 Fixed

- An entry's cover in the merge sheet looks the same on every visit.

## [3.1.0] - 2026-11-09

### ✨ Added

- Each device chooses what it syncs: history, statistics, covers, fonts and other data, settings by area, and which profiles.
- Syncing can be paused, run in the background as often as you choose, and keep changes off mobile data.
- Settings rows show whether each setting syncs, and each Settings screen opens its sync choices.

### 🧩 Improved

- The sync status warns when synced changes wait for a Katari update.

### 🐛 Fixed

- Chapters a library update finds on one device now reach your other devices.
- A device's first library update no longer fills Updates with a title's old chapters.
- Opening the Sync page from a notification while it is already open no longer crashes the app.

## [3.0.1] - 2026-11-08

### 🧩 Improved

- The sync link and invite code fields take a code typed or pasted in any form and show it in dashed groups of four.

### 🐛 Fixed

- Syncing no longer hides statistics a device recorded before another device started counting, and statistics hidden this way show again.
- The offer to go where another device got further shows the place on its own line, so its name no longer breaks halfway.
- Episodes whose audio comes as a separate track no longer play without sound for their first moments.

## [3.0.0] - 2026-11-08

# DO NOT UPDATE IF YOU USE TRACKERS. TRACKERS WERE REMOVED IN THIS RELEASE. APP UPGRADE WIPES ALL DATA RELATED TO TRACKERS FROM APP'S DB

### ✨ Added

- Sync keeps your library, progress, history and settings the same on every device, through a sync server you run.
- The readers and the player offer to go where another device got further.
- The setup guide asks how you start, restores a backup inside the guide, and can link the device to sync.
- The library, the Extensions tab and backup restore offer to install the extensions your titles need.
- Intro and credits skip times also come from TheIntroDB.

### 🔄 Changed

- Every migration starts with everything to carry over selected, and only Delete downloads is remembered.
- The player shows the time and chapter in its button row, the skip button above the timeline, and the timeline's preview over the picture.
- Subtitles stay in place when the player's controls show or hide.
- The player's controls also hide after a while when paused.

### 🧩 Improved

- Migrating a title moves its reading time to the title that replaces it.
- While another episode opens, the player's loading pill can cancel it.
- Opening a book, chapter or episode shows which step it is on.
- When the speech engine can't speak, the readers and the speech preview say why.
- On wide windows, the Comfortable list display shows its rows in columns.

### 🗑️ Removed

- Tracker support, along with the tracking data it kept.
- Extensions built with Entry SDK 3.x no longer load.

### 🐛 Fixed

- The library and other screens keep updating after a database error instead of freezing until a restart.
- Migrating a merged title with seasons to a source that lists every episode together carries each season's progress to its own episodes.
- A dub or server the source doesn't offer for an episode says so instead of playing the previous one again.
- The subtitle editor's preview shows the subtitles where they will appear.
- Reopening a book in a scrolling mode returns to the line at the top of the screen, not half a screen further.
- At start, a locked profile asks for its unlock by its Lock when idle time, as switching profiles does, and the app lock waits until a profile is picked.
- Covers that fade in are no longer slightly blurry.
- Settings keep the open page and its dialogs when the window switches between one and two panes.

## [2.0.6] - 2026-11-06

### 🔄 Changed

- On wide windows, screens hold their content in a centred frame. The title, tabs, list and main button share one edge, and a wider window adds columns or panes rather than longer rows.

### 🧩 Improved

- On wide windows, the sources, extensions and migration source lists wrap their rows into columns.
- On wide windows, global search and the statistics dashboard show more cards in columns, and the dashboard's headline figures sit in one line when there is room.

### 🐛 Fixed

- In the manga reader's two-page spreads on wide windows, the page numbers no longer jump.

## [2.0.5] - 2026-11-05

### 🔄 Changed

- The library's refresh button sits in the app bar and updates the category shown, and Update entire library is in the menu.

### 🧩 Improved

- Screens you can pull to refresh also have a refresh button.

### 🗑️ Removed

- The Use legacy decoder for long strip reader setting.

### 🐛 Fixed

- The immersive view no longer crashes when a refresh returns fewer titles.
- A watched episode or read chapter starts from the beginning when opened again and stays watched or read.
- When Android's translation service refuses a language pair, the app asks you to download its languages again.
- Translate upcoming pages only while charging also counts a full battery on the charger.

## [2.0.4] - 2026-11-04

### 🔄 Changed

- On Android 10 and 11, the Dynamic theme uses calmer colours that match the system's own.

### 🧩 Improved

- On the Updates screen, a group's download indicator fills across all its chapters instead of following one at a time.

### 🐛 Fixed

- When an extension's code can't run in this Katari version, only that source fails, with "The source's code couldn't run".
- More Cloudflare checks pass on their own, including sites that follow a solved check with a second one.
- With mpv, an episode whose stream stops loading shows an error and keeps your place instead of ending.
- A manga chapter whose download fails before its pages start is marked failed instead of restarting over and over.
- A locked profile with Lock when idle set to Never asks for its unlock the first time it opens after the app starts.
- Restoring a backup that archives the open profile no longer switches to another profile without its unlock.
- Snackbars no longer overlap, and a message waits until the one showing closes.
- Settings search no longer freezes when the results change as they fade in.
- In wide windows, the side navigation also shows on a screen the app opens straight into, such as from a notification.

## [2.0.3] - 2026-11-02

### 🧩 Improved

- The time left on a title is estimated from that title's own episode runtimes and no longer borrows the pace of other titles.
- The chapter header shows the unread count even when there is no time estimate.

### 🐛 Fixed

- Tapping a statistics recap notification opens the recap.
- The crash screen no longer fails to appear when the app crashes while starting.

## [2.0.2] - 2026-10-27

### 🐛 Fixed

- Backgrounding the app on a tracking sheet or a migration screen no longer crashes it.

## [2.0.1] - 2026-10-27

### 🐛 Fixed

- Extensions built with Entry SDK 3.0 no longer crash the app when they use its WebView, storage, device and text helpers.

## [2.0.0] - 2026-10-26

Katari now installs Aniyomi extensions and LNReader plugins, and can play video with the optional mpv add-on.

### ✨ Added

- Aniyomi anime extensions can be installed from Aniyomi stores to browse, watch and download episodes.
- LNReader plugins can be installed from an LNReader plugin index to browse and read novels.
- Extensions › ⋮ › Extension compatibility lists which kinds of extension this Katari loads.
- Adding a store that doesn't sign its extensions asks first, and what it installs is marked Not signed.
- Allowed content warnings has a Not rated choice for extensions their store doesn't rate.
- Extension info has a Clear data action for the extension's settings and logins in the active profile.
- Source rows name the store an extension came from beside its language.
- Tapping the source of an entry whose extension isn't installed offers to install it or to migrate the entry.
- A Player row in the video player's settings picks Auto, Built-in or mpv for each title.
- Episodes can offer several servers, and the player moves on to the next one when a server fails.
- Episodes can have separate audio tracks, picked in the Audio row and kept in downloads.
- Intros, recaps, credits and previews can be skipped from the timeline, with times from the source or AniSkip.
- Skip intro and credits has a Show a button, then skip mode.
- Swiping sideways on the video seeks.
- The volume swipe can boost the volume up to 150%.
- The video player can Fit, Fill or pinch-zoom the video, remembered for each title.
- The episode's chapters show under the timeline and can be jumped to from the player settings.
- Picture-in-picture has previous and next episode buttons.
- Subtitle text can have an outline, a shadow or no edge.
- The video player's settings menu has a Default player settings shortcut.
- DASH episodes can be downloaded and watched offline.
- Titles that an extension splits into seasons open as one merged entry, with the seasons locked in Manage merge.
- The episode filter can hide filler episodes.
- The book reader can search the open chapter and all downloaded chapters.
- Text rules hide or replace text that repeats across a series' or a source's chapters.
- You can set the book reader's line spacing, margins and text alignment, including justified text.
- You can pick the book reader's font, including TTF and OTF files you import.
- You can make your own book reader colours from Theme › New colours….
- Show time and battery shows them under the book reader's page while the status bar is hidden.
- The book reader's top bar has a Bookmark button.

### 🔄 Changed

- When two extensions provide the same source, the first keeps it and the other is marked Conflict, with Use this one to switch.
- Video player problems offer the action their message suggests, such as Try another server, Change dub or Extensions.
- A slow episode load says what it is waiting for and lets you switch server, dub or quality.
- A switch that fails during playback shows a card with Retry and Change instead of a toast.
- The video player opens at the brightness you last set, unless Remember brightness is off.
- For merged entries, the video player's title names the series, with the season and episode under it.
- Interrupted HLS and DASH downloads resume where they stopped.
- Downloads pick the same stream the player would for the title.
- Books show their own colours, boxes, borders and layouts, which Theme › Publisher styles turns off.
- Books use the fonts their chapters name, including web fonts.
- Very long web novel chapters now open.
- Prepare next chapter is on by default in the book reader.
- When refreshing an entry fails, the error offers WebView.

### 🗑️ Removed

- Extensions built with Entry SDK 2.x or Tachiyomi extensions-lib 1.4 no longer load.
- The Split tall images download option.

### 🐛 Fixed

- Installed extensions that no store lists stay visible while a store filter is on.
- An extension that fails to update keeps its installed version.
- The Shizuku installer recognises Sui.
- The built-in player plays DASH videos instead of crashing.
- The video player no longer crashes on videos wider than 2.39:1.
- Videos with an unusual playlist address now play and download.
- A dub or quality that fails to play is no longer remembered for the title.
- Closing picture-in-picture pauses the video unless Keep playing in the background is on.
- An episode that fails to load no longer loses its saved length.
- With Auto-play next on, a next episode that fails to open is no longer reopened over and over.
- HLS downloads keep only the chosen quality instead of every quality.
- Episode downloads include the subtitle the player would show.
- Changing the dub in the download sheet lists that dub's qualities and subtitles.
- Downloaded episodes stay playable after their extension is uninstalled.
- Episode downloads from same-named sources in different languages no longer share a folder.
- An episode download that fails unexpectedly says why.
- A chapter that finishes downloading while Updates refreshes no longer shows as queued.
- A download dragged in the Download queue stays inside its source's card.
- Covers from book and video sources that need the site's headers now load.
- Book images now load when the site sends no file type or redirects to another server.
- AVIF images in books show on every Android version.
- A book chapter download no longer fails because one of its images is gone.
- Book chapters with an empty image open and show the image's description.
- Scrolling back up to a picture in a book no longer makes the page jump.
- Restoring a backup no longer removes titles you added to a merge after the backup was made.
- Typing in the merge target search no longer flashes "nothing matches".
- Resume, the video player's episode list and Skip filtered chapters follow the entry's chapter filters.
- Random library order stays put when an entry is hidden or added.
- Covers no longer reload when you remove an entry from the library.
- A successful chapter refresh clears the entry's failed checks in the Update report.
- A source's catalogue ends when a page brings nothing new instead of loading without end.
- Automatic backups, library updates and recaps run on time again after the device clock was set back.
- Future times such as Next automatic update no longer show as "just now".
- Automatic backups of different Katari builds sharing a folder no longer delete each other.
- WebView no longer crashes on sources that send an Origin header.
- WebView sends a source's headers only to that source's site.
- The screen stays on while a video plays in an immersive feed.
- Duplicate detection's Title exclusions no longer crashes when the list is empty.
- On narrow screens, rows move their controls under the title instead of breaking it mid-word.
- Rows that cut a long description end it with "…".

### ⚡️ Performance

- Backups of large libraries are created and restored much faster and no longer run out of memory.
- Library updates check the sources with the most entries first.
- HLS and DASH downloads fetch four segments at a time.
- Downloaded episodes open faster.
- Extensions load faster at startup when many are installed privately.

## Based on [Mihon 0.21.3](https://github.com/mihonapp/mihon/releases/tag/v0.21.3)

## [1.17.1] - 2026-10-22

### 🔄 Changed

- Messages about the current screen show as snackbars instead of toasts.
- Searching for a merge target puts the search field on top, lists results with covers, and says when nothing matches.
- Long-pressing a catalogue entry opens its actions as a menu at its cover.

### 🐛 Fixed

- Manga chapters that finished downloading just before the app closed no longer show as not downloaded.
- Book downloads no longer show "Checking downloads" while they load from their index.
- Dot badges on the dock show as small dots instead of empty pills.
- On a first merge, the merge editor lists the entry you are adding first, as it does for existing merges.

## [1.17.0] - 2026-10-21

### ✨ Added

- The video player can keep playing in the background with a media notification when Keep playing in the background is on.
- You can pick a video stream's audio track in the video player's settings. Only if stream provides multiple tracks.
- Tapping the video player's time switches it to the time remaining, and the choice is remembered.
- Backup and restore let you pick which profiles to include, and ask once to unlock locked ones.
- With more than one profile, the active profile's avatar sits in the top bar of each main screen and opens the profile switcher.

### 🔄 Changed

- Global UI overhaul of the application.
- A floating dock replaces the bottom bar.
- Updates and History show one card per day with portrait covers.
- An expanded update group lists its chapters under the entry's title instead of repeating the entry.
- The feed switcher floats above the dock as a pill.
- Every place that switches profiles opens the same sheet, and profiles are managed in Settings › Profiles.
- Speed, quality and subtitle picks in the video player apply on tap, and only a source change needs Apply source.
- In landscape, video player settings open as a side panel.
- Episode skipping, speed and subtitles moved under the video player's timeline.
- Brightness and volume swipes start anywhere on their half of the video player.
- The picture-in-picture button is always shown, and its setting only controls entering it when you leave the app.
- Video player errors explain what went wrong and offer Retry, WebView and Change source, with the details folded away.
- The feed's back-to-top button appears only after you scroll back up a good distance.
- The profile picker shows which profiles are locked, and the unlock prompt names the profile.
- Restoring a backup no longer switches the active profile, and its notification names the restored profiles.

### 🐛 Fixed

- When the next episode fails to open, the video player keeps the current one and shows a retry card.
- The video player's title, time and controls stay readable over bright scenes.
- The video player's episode list shows the time left on episodes in progress and no longer repeats the series title.
- The video player's title names the merged member that owns the episode.
- The unlock button stays in the lock button's place when the video player's WebView menu is open.
- Opening WebView from the video player no longer sends the video into picture-in-picture.
- Episodes from video sources that need their scanlator or source-specific data now play and download.

## [1.16.4] - 2026-10-20

### ✨ Added

- Chronological feeds show a row where a refresh stopped catching up, with a button to load the items it missed.
- Chronological feeds show a "Seen before" line above the newest item you had already seen.

### 🐛 Fixed

- Refreshing a chronological feed that fell far behind stops after 10 pages instead of paging without end, and shows new items as each page arrives.

## [1.16.3] - 2026-10-20

### ✨ Added

- Starting a library update while another profile updates queues it instead of refusing it.
- Each profile gets its own library update notification channel and summary.

### 🐛 Fixed

- Library updates and downloads stay on the profile that started them after you switch, and use that profile's extension logins.
- Tapping a notification that switches profile while Katari is open now opens its target.
- Global and migration search stay at the top while sources answer and results reorder.

## [1.16.2] - 2026-10-16

### 🐛 Fixed

- The book reader marks a chapter read once you reach its end, not only when the next chapter opens.
- A book chapter opened from the contents shows a loading screen, and a Retry dialog if it fails to load.
- After Android closes Katari in the background, the book reader reopens the chapter you were on instead of the one you started from.
- Links and contents entries in the scrolled book reader put their target at the top of the screen.
- The book contents list keeps untitled pages, such as the cover, in reading order and drops the quotes around their titles.
- Jumping to the spot already on screen no longer adds a return point in the book reader.
- Copy, Listen and Translate come first in the book reader's text selection toolbar instead of landing in its overflow menu.
- Tapping a book image follows the paged reader's tap zones instead of always showing or hiding the menu.

## [1.16.1] - 2026-10-15

### 🐛 Fixed

- Source headers in global search show their arrow again.
- In the manga reader's translate mode, the translation popup no longer covers the floating toolbar.

## [1.16.0] - 2026-10-15

This is a technical release. Metro replaces Injekt for dependency injection, the Feature graph is gone, and every screen now uses one UI kit.

### 🔄 Changed

- Settings rows, section headers and sheet content use the same side margin on every screen.
- Confirming a delete or discard shows a red button next to Cancel.
- Bottom sheets lost their drag handle, and details sheets lost their Close button.
- Navigation rows no longer end in an arrow.
- Text-to-speech, translation and text recognition settings are ordinary settings lists, each with the same engine card.
- Success, warning and chart colours are tinted toward the theme's primary colour.

### 🧩 Other

- A missing or conflicting dependency binding now fails the build instead of crashing the app.
- Extensions still look up their services through Injekt, which now reads them from the Metro graph and is read-only.
- Manga, anime and book register their features in keyed Metro maps instead of the Feature graph.
- Removing, migrating, merging and backing up entries call their follow-up steps directly, and so do media-session changes.
- `presentation-core` is now a strict UI kit. A build check rejects Material, raw colours, text styles and dp values in every other module.
- Reader chrome moved from `presentation-core` to its own module, `entry-viewer-chrome-ui`.

### ⚡️ Performance

- R8 can now merge app classes, and the baseline and startup profiles match the new code.

## [1.15.1] - 2026-10-14

### ✨ Added

- Translation, text recognition, profiles, merging and the Statistics layout editor have help buttons that open their guide page.

### 🔄 Changed

- Help links open Katari's guide on its website instead of Mihon's documentation.
- Loading indicators use the Material 3 Expressive style.

### 🗑️ Removed

- Mihon's donation screen and the donation prompt it showed every six months.

### 🐛 Fixed

- Manga downloads use Mihon's folder names, so Katari finds the downloads in a Mihon storage folder.
- Trackers other than Komga, Kavita and Suwayomi no longer mark chapters read from their progress.
- The arrows on the Statistics activity chart move by the whole selected period instead of one bar.
- The Settings action on the migration search screen opens the source's settings instead of the help site.
- Occasional manga reader crash that happened when you leave it or turn the screen off.

## [1.15.0] - 2026-10-13

### ✨ Added

- Merged library entries show their member count on the cover, which can be turned off.
- History and Updates rows name the merged member a chapter comes from.
- Members of a merged entry can be collapsed on the entry screen and in the player, and show their chapter counts and sources.

### 🔄 Changed

- Icons throughout the app use the rounded Material Symbols style.
- A merged entry's header shows its member count and opens Manage merge instead of listing every title.
- The Updates tab no longer shows a snackbar when an update finishes, since its header already sums it up.

### 🐛 Fixed

- Merged entries from several sources name those sources instead of showing "Multi".
- Chapters of a merged entry use their own member's page language and translation settings.
- Each profile keeps its own AniList score format, so logging in on one profile no longer changes another's.
- The entry screen offers to resume an entry read partway through its first chapter instead of starting it.
- Global search keeps every source's results when several finish at once, and drops results from a replaced search.
- Book chapters from some sources no longer fail to open.
- A newly added feed no longer crashes while loading.
- Snackbars keep their margin from the screen edges and show their action in the usual color.

## Based on [Mihon 0.21.2](https://github.com/mihonapp/mihon/releases/tag/v0.21.2)

## [1.14.2] - 2026-10-11

### 🧩 Improved

- The completion tile in Statistics and activity history names what it counts, such as chapters or episodes, instead of "Completed".
- In Statistics, that tile also shows the average time per chapter or episode, or the date you last finished one.

### 🐛 Fixed

- Refreshing a feed with many new items keeps your place instead of jumping to the newest ones.

## [1.14.1] - 2026-10-07

### 🧩 Improved

- The backup notification counts the entries backed up so far and shows when the file is being saved.

### 🐛 Fixed

- Library update results and snackbars on the entry and cover screens have a close button.

### ⚡️ Performance

- Backups are faster to create and smaller.

## [1.14.0] - 2026-10-06

### ✨ Added

- Statistics has yearly and monthly recaps that play as stories, listed under Recaps in its menu.
- A yearly recap notification arrives on December 1 with the year so far and on January 1 with the whole year.
- An optional notification after each month opens that month's recap.
- Recaps can hide chosen titles, and leave out 18+ titles unless you include them.
- Statistics can share a recap image of the shown period.
- Statistics can track a daily goal with today's progress and a goal streak.
- The entry screen shows your time spent on it, how long the unread chapters should take, and the time spent on each chapter.
- History day headers show that day's time spent and open its activity.

### 🔄 Changed

- Customize moved from the Statistics toolbar into its menu.

### 🐛 Fixed

- The app unlock prompt no longer closes right away and leaves a blank screen.
- App bar menus open below their button instead of covering it.

## [1.13.3] - 2026-10-03

### ✨ Added

- Sources can be paused for library updates for a day, 3 days, a week, or until a chosen date and time.
- The update report lists each paused source with its entries, and can resume it or check it once.
- An entry's Updates sheet shows which of its sources are paused and can resume them.

### 🧩 Improved

- The Updates tab names the sources paused for library updates.
- Settings > Library updates keeps paused sources listed and shows when each pause ends.
- Entries set to never check can be resumed from the update report.

## [1.13.2] - 2026-10-03

### ✨ Added

- The manga reader's translation popup can read the original and translated text aloud.

### 🔄 Changed

- Tapping the engine name in a translation popup changes the engine, replacing the menu button.

### 🧩 Improved

- Translation popups always name the engine that translated the text.
- Translation popups always offer fullscreen, not only when the text is cut off.

### 🐛 Fixed

- Leaving fullscreen returns to the translation popup instead of closing it.
- Changing the language or engine in fullscreen no longer drops back to the popup.

## [1.13.1] - 2026-10-02

### 🔄 Changed

- Updating selected entries or a single library page adds its results to the last full update's report and marks them as rechecked, instead of replacing the report.

### 🧩 Improved

- Failing sources in the update report expand to list their entries and can retry or migrate them together.

### 🐛 Fixed

- Pause buttons in the update report show what is paused and can be tapped again to resume.
- The update report no longer offers Migrate or WebView for entries where they can't work.
- Nothing new in the update report has a section header like the other groups.
- Uninstalled sources show their name from the extension repository instead of an id.

## [1.13.0] - 2026-10-02

### ✨ Added

- Settings > Library updates chooses which categories, sources, and entry types library updates check.
- Categories can have their own update schedule and skip rules.
- An entry's Updates button sets it to always or never be checked and shows what the last update decided for it.
- The latest library update has a report with retry, pause, and WebView actions for failed entries.
- Selected library entries can be checked for updates or given an update mode together.
- The Updates feed can be filtered by entry type and source.
- Upcoming marks entries that library updates won't check.
- App updates download and install inside Katari, with notes for every version since the installed one and an option to skip a version.
- About has a pre-release update channel and a switch for checking on launch.

### 🔄 Changed

- Library update settings moved from Library settings to their own screen.
- An entry in a category switched off for updates is no longer checked, even if it is also in a checked category.
- The library update failure notification opens the update report instead of a text log.

### 🧩 Improved

- A library update names what it covers and sums up the result when it finishes.
- The Updates feed groups three or more updates of an entry from one day into one expandable row.
- The Updates feed says how many updates its filters hide.
- Tapping the large-update warning opens the library update settings.

### 🐛 Fixed

- FOSS releases now include the in-app updater.
- Chapter actions and filters shared by mixed entry types say seen and unseen instead of consumed.

### ⚡️ Performance

- Loading a page in Browse, feeds, or search no longer rebuilds the library.
- Covers that fail to load share one error image instead of drawing it for each cover.

## [1.12.0] - 2026-09-30

### ✨ Added

- Downloaded manga chapters can be translated in the background from the chapter menu, the selection bar, or Updates.
- Chapters with a stored translation open with it already drawn over their pages.
- A series can translate every chapter it downloads, set with "Translate downloads" in the reader's series languages.
- Settings > Downloads > Auto-translate translates new downloads and upcoming chapters, optionally only while charging or on Wi-Fi.
- The download queue has a Translations tab to follow, retry, pause, or cancel chapter translations.
- DeepL is available as a translation engine, through the DeepL API or a compatible server of your own, and translates manga pages in context.
- The library shows a running update's progress and can cancel it.
- Library search shows matches from every group in one list and suggests search syntax.
- An empty library links to Browse sources and backup restore.
- Feeds can be renamed, and removing a feed can be undone.

### 🔄 Changed

- The manga reader's Fullscreen setting is replaced by separate Show status bar and Show navigation bar settings.
- The feed switcher is dragged sideways to change feeds, replacing the arrow buttons.
- Lower library grouping levels appear as chip rows that scroll with the grid.
- Reselecting the Library tab scrolls to the top before opening the settings sheet.

### 🧩 Improved

- Library unread and download badges are easier to tell apart.
- Library covers show their selection state while selecting.
- Library display modes are picked from preview tiles.
- Feeds show their source's language, and the add-feed sheet can search sources.
- Tabbed settings sheets no longer change height when switching tabs.

### 🐛 Fixed

- The filter sheet shows Popular or Latest as the selected preset when the filters match it.
- The Sources app shortcut opens the Sources page of Browse.
- The library's unread filter no longer reads "Unconsumed".
- The library's items-per-row slider follows the device orientation.

### ⚡️ Performance

- LibreTranslate requests no longer decrypt the saved API key every time.

## [1.11.0] - 2026-09-29

### ✨ Added

- The manga reader can recognize and translate text on pages. Turn on translate mode from the bottom bar, then tap a speech bubble or drag over an area to translate it. With "Show translations on the page", the reader translates every recognized text and draws the translation over the page. It can also prepare upcoming pages, optionally only on unmetered networks or while charging. The translate toolbar floats over the page and tucks into a screen edge.
- Text recognition runs on the device. Manga OCR reads Japanese, including vertical text and furigana. PaddleOCR reads English, Latin, Cyrillic, Korean, Chinese, Arabic, Devanagari, Thai, Greek, Tamil, and Telugu scripts. ML Kit is available in builds with Google Play services. Models download only after you approve them, and mobile data use is opt-in.
- Settings now have a Text recognition screen. It lets you choose the engine, see how each language is read and override it, try the settings on an image before saving, and review downloaded models with what each one is used for. Models that no engine needs anymore can be freed.
- Translation languages can now be set per series. Languages chosen in reader translation popups apply to that series, and "Use for all series" makes them the new default. Manga series also remember their page language, which starts from the source's language. Book reader settings show and change the book's translation languages. Settings > Translation > Series languages lists every series with its own languages and clears them one by one or all at once. Backups include these choices.
- Statistics has a twelve-month reading calendar and an activity patterns card with session counts, the usual time of day, and the busiest weekday. Summary tiles compare the period with the previous one and show the daily average and best streak.
- Statistics top titles show covers, completed chapters, and share of reading time, with a See all screen for the full ranking. The All range adds a Lifetime card, and the Earlier screen explains history that has no dates. Library insights show progress as stacked bars and break down genres, status, sources, downloads, and titles added per year.
- The source browse screen shows how many filters are applied, with a chip for each applied filter that removes it. Tapping a chip opens the filter sheet at that filter, and a Changed view lists only filters that differ from the source defaults.
- FOSS releases now include separate APKs for arm64-v8a and armeabi-v7a devices, and the FOSS in-app updater downloads the one that matches the device.

### 🔄 Changed

- Katari now targets Android 17. On Android 17, a connection to your local network, such as a self-hosted LibreTranslate server, asks for the Nearby devices permission. Without that permission the connection fails at once with an explanation instead of timing out.

### 🧩 Improved

- The filter sheet has a status header with the active preset and a count of changed filters. Sort filters show the current option with a separate ascending or descending control. Include/exclude groups appear as chip grids with a pinned search. Short single-choice filters appear as chip rows, and text fields have clear buttons and move to the next field from the keyboard.
- Filter group headers summarize the group's selection, and a reset action appears only when the group differs from its defaults. Invalid fields are marked where they are, a validation bar with Show stays above every filter page, and Apply states why it is blocked.
- Paged filter lists have a header like the rest of the sheet and a Done button that returns to it.
- Translation language pickers show recent languages, the app language, and the profile default first. Languages the current engine cannot translate into from the source are marked with the reason. The Translator tab reopens with the languages it last used.
- Translation and text-to-speech settings collect unsaved changes in a save bar and ask before you leave without saving.
- Manga pages that the reader scales down look smoother, and interlaced PNG pages need less memory to load.

### 🗑️ Removed

- Release APKs no longer support x86 and x86_64 devices. Published APKs, including the universal ones, are for ARM devices only.

### 🐛 Fixed

- Switching from a filtered search to Popular or Latest no longer discards the applied filters, and the filter chip returns to the search in one tap. Toolbar searches now use the applied filters instead of unapplied edits in the sheet.
- A source filter that throws an error no longer crashes the filter sheet. Only that filter reports that its summary and checks are unavailable.
- A failed filter suggestion lookup now says that suggestions could not be loaded instead of reporting an internal error.
- Screen readers now announce the role and state of include/exclude filter rows.
- The book reader now uses the book's declared languages when detecting the language of selected text.
- Snackbar actions stay readable in book reader themes whose accent color matches the text color.
- Cancelling a LibreTranslate translation now stops it even while the response is still downloading.

### ⚡️ Performance

- Translations shown in reader popups and on manga pages are cached on the device, so text translated before appears without asking the engine again, even after the app restarts.

## [1.10.2] - 2026-09-27

### ✨ Added

- Manga reader now has a table of contents in the bottom bar.

### 🐛 Fixed

- Sheets with text fields stay in place when the keyboard opens while they are still sliding in. They also keep the correct padding above system bars and the keyboard.

## [1.10.1] - 2026-09-25

### ✨ Added

- Manga reader options changed inside the reader now apply to that series only. Profile defaults stay in Settings. The dialog shows shared options in a Common tab, and Reset clears only the current series' overrides.

### 🐛 Fixed

- Entering a locked profile now follows its Lock when idle setting. Switching back within the delay no longer asks again, while longer gaps and restarts still require authentication.

## [1.10.0] - 2026-09-19

### ✨ Added

- Manga and book readers can now show the chapter transition card `Always`, only `When needed`, or `Hidden`. Hidden mode replaces the card between contiguous chapters with a compact loading indicator while the next chapter loads, keeping the full card for chapter gaps, load failures, and the end of content. Existing "always show chapter transition" choices carry over.
- The Translator's language pickers now show recently used languages as one-tap chips above the list, remembering the last six per profile.

### 🧩 Improved

- Translation language lists now show each language's native name beside its code, and searching matches native names and ignores accents, so `espanol` finds `Español`.
- The Translator's swap action now works from explicitly chosen languages even before a translation completes, and explains when the current pair cannot be swapped.

## [1.9.0] - 2026-09-17

### 🔄 Changed

- Library updates for manga, anime, and books now arrive in one grouped notification under a single Library updates channel.

## [1.8.6] - 2026-09-12

### 🐛 Fixed

- Paged source filters now stay in sync with edits and reloads instead of showing stale selections.

## [1.8.5] - 2026-09-10

### 🐛 Fixed

- Book reader text-selection menu now follows translation popups as they appear, grow, or close, and stays with the selected text when the popup is hidden.
- Book reader table of contents no longer shows a duplicate nested entry for the current chapter.

## [1.8.4] - 2026-09-10

### 🐛 Fixed

- Book reader text-selection menu no longer blinks when translation results arrive without changing its position.

## [1.8.3] - 2026-09-09

### 🐛 Fixed

- Book reader text-selection menu now moves when a growing translation popup would otherwise cover it near the top or bottom edge.

## [1.8.2] - 2026-09-07

### 🐛 Fixed

- Restored the book reader's text-selection menu when enabled, including the Copy action.
- Book reader page taps now keep working after an adjacent chapter finishes loading.
- Book table headers now preserve authored text direction, line spacing, and indentation without overlapping the next row.
- EPUB books now respect text and stylesheet encodings and correctly resolve resource names and links containing emoji or other supplementary Unicode characters.
- Failed manga chapter navigation now preserves the current page and the existing `Return` position.
- Editing filters or saving a preset after a new search now keeps that search instead of restoring the previously applied preset's query or listing mode.
- Download queue rows now reflect sorting and move-to-top or move-to-bottom actions, including while downloads are paused.
- Statistics month navigation now preserves the intended day across shorter months and restores the correct date when navigating back.
- Earlier activity in Statistics now identifies activity without detailed records instead of showing a misleading cutoff date.

## [1.8.1] - 2026-09-06

### 🐛 Fixed

- Book reader volume keys now keep turning pages after text selection.
- Book reader page counters no longer reset when switching between left-to-right, right-to-left, and vertical paged reading.

## [1.8.0] - 2026-09-06

### ✨ Added

- Read and download reflowable EPUB books from supported sources.
- Book reader now offers left-to-right, right-to-left, and vertical paged reading, with configurable tap zones, page transitions, and volume-key navigation.
- Book reader now has a position slider and direct page or percentage entry for jumping within a chapter or EPUB section.
- Book and manga readers now offer a `Return` action to restore the position before the most recent navigation jump.
- Statistics cards can now be reordered or hidden, with separate layouts for each profile and tab.
- Extensions can now be filtered by store.
- Supported source filters now offer date pickers with year, month, or day precision and validation before searching.

### 🧩 Improved

- Source filters now show active selections, collapsible group summaries, and group reset controls. Saved presets preserve selections across filter reordering and renaming when the source supports it, and prompt for repair when a saved selection no longer matches.

### 🔄 Changed

- The Statistics year chart now shows monthly totals, with partial months limited to the selected date range.

### 🐛 Fixed

- Queuing manga, anime, or books while another media type is downloading now starts the new downloads without interrupting the active transfer. Download queue rows also keep their progress up to date.
- Book translation now waits until you release the text selection and starts without an extra delay.
- Statistics durations shorter than a minute now display as less than a minute instead of zero minutes.

## [1.7.0] - 2026-09-01

### ✨ Added

- Added a home-navigation editor that lets you reorder destinations, move them between the primary bar, More menu, and hidden list, and choose a startup destination.
- Added Translator as an optional home destination for translating typed text with configurable languages and engines, detected source languages, result swapping, copy and share actions, and text-to-speech playback.
- Added Statistics as an optional home-navigation shortcut.

### 🧩 Improved

- Automatic language selection for book-reader translations now uses the selected text's context, the book's declared languages, and recently recognized languages for more reliable results.

### 🔄 Changed

- Katari now requires Android 10 or later.

### 🐛 Fixed

- Statistics activity-chart scales now update to match the visible period while scrolling.
- Translation popups now remain anchored to the selected text while their content is remeasured and no longer slide horizontally.

## [1.6.0] - 2026-08-28

### 🧩 Improved

- Reworked the Statistics dashboard with clearer activity and current-library sections, including media-specific progress and insight views, top titles, and session patterns.
- Activity charts now show clearly labeled daily, weekly, monthly, or yearly totals without a trend line.
- Book reader keeps the reading position stable while adjacent chapters load, and lets manual scrolling override pending navigation.
- Adaptive feed layouts and back-to-top controls now track the current window and scroll state, while Statistics, activity history, and the Upcoming calendar refresh their date formatting when the locale changes.
- Legacy extensions now load correctly on older Android versions.

### 🐛 Fixed

- Statistics and activity history no longer let accidental sessions shorter than 10 seconds inflate timed totals; consumption completions from short sessions remain visible in history and completion counts.
- In-app release notes now render GitHub line endings correctly and omit checksum and download-selection text intended for release downloads.
- WebView renderer termination now closes the affected page safely instead of leaving the app in a crashed state.
- External search and share intents now forward only supported data, while app data is explicitly excluded from Android cloud backups and device transfers.
- Upcoming category filters now follow the active profile immediately.

## [1.5.5] - 2026-08-27

### 🧩 Improved

- Statistics activity charts now scroll continuously between adjacent periods, preserve the stopping position, and keep date labels aligned with the displayed data.

## [1.5.4] - 2026-08-26

### 🐛 Fixed

- Statistics current streaks now remain active through an incomplete current day and continue across activity outside the selected date range.

## [1.5.3] - 2026-08-25

### 🐛 Fixed

- Statistics activity charts now keep the first and last activity bars inset from the chart borders for clearer edge spacing.

## [1.5.2] - 2026-08-24

### ✨ Added

- The all-time Statistics view now summarizes precisely recorded time, supports year-to-month drill-down for long histories, and labels chart bars as non-cumulative totals.

### 🧩 Improved

- Activity history sessions now include entry covers, session durations, completion badges, and detailed chapter, episode, or item breakdowns that can be expanded for longer sessions.
- Statistics progress now shows each library status with its count and proportional bar, making the breakdown easier to compare.

## [1.5.1] - 2026-08-24

### ✨ Added

- Added navigation through older and newer activity periods in the Statistics dashboard for 7-day, 30-day, and 1-year ranges, with swipe gestures, previous and next controls, accessibility actions, and a `Today` shortcut.
- Added clear visual treatment for periods before detailed activity tracking began, including `Not tracked` chart regions and period-specific loading and retry feedback.

### 🧩 Improved

- Statistics summary and insight cards now keep equal heights when displayed together.

### 🐛 Fixed

- Translation popups now stay clear of text-selection handles so their actions remain tappable.

## [1.5.0] - 2026-08-23

### 🌟 Highlights

Explore your reading and viewing habits with detailed activity trends, progress, streaks, completions, and media-specific insights in the rebuilt Statistics dashboard.

### ✨ Added

- Added detailed activity statistics for manga, books, and anime, including time spent, sessions, completions, active days, streaks, top titles, and selectable date ranges.
- Added activity drill-downs for individual date ranges and entries, plus a separate view of activity recorded before detailed Statistics tracking began.
- Added library coverage and progress breakdowns by media type, with genre, category, and source insights.

### 🔄 Changed

- Entry backups now preserve and restore detailed activity sessions and completion records used by Statistics.

## [1.4.1] - 2026-08-21

### 🔄 Changed

- Library selection pin actions now reflect the selected entries' current states and are hidden when a selection mixes pinned and unpinned entries.

### 🧩 Improved

- Pinned library display settings now include visual previews, and shelf layouts adapt to available space while showing the next entry when more are available.
- Library grid fast scrolling now tracks actual row sizes, preventing scrollbar jumps.
- Backup restoration now preserves the newer entry's pinned or unpinned state.

## [1.4.0] - 2026-08-20

### 🌟 Highlights

Pin library entries to keep them together at the top of your library, with a choice of tonal-group or horizontal-shelf display.

### ✨ Added

- Added bulk pin and unpin actions for library entries, keeping pinned entries prioritized across library sorting modes.
- Added configurable pinned-entry displays for list and grid layouts, with tonal-group and horizontal-shelf options.

## [1.3.12] - 2026-08-19

### 🐛 Fixed

- Book reader progress indicators now continue through chapter transitions and reach 100% at the chapter's terminal scroll boundary.

## [1.3.11] - 2026-08-16

### 🐛 Fixed

- Viewer settings tabs now remain stable while editing numeric values.

## [1.3.10] - 2026-08-15

### ✨ Added

- Added a book-reader option to keep the screen awake while reading.
- Added a book-reader option to control the standard text-selection menu.

### 🐛 Fixed

- Book reader themes now apply consistently to reader controls, translation popups, and text-selection colors.
- The text-selection menu now stays stable while translation results resize.

## [1.3.9] - 2026-08-15

### ✨ Added

- Added Paper and Dusk themes for the book reader.

### 🧩 Improved

- The book reader table of contents now shows read status, bookmarks, reading progress, and the current chapter.
- Reader controls now use larger touch targets in manga and book readers.

### 🐛 Fixed

- The book reader now shows feedback when an internal section link is missing or an external link cannot be opened.
- Saved per-entry reader settings now apply before reader content is rendered.

## [1.3.8] - 2026-08-15

### 🔄 Changed

- Immersive catalog and feed views now keep the system bars visible instead of hiding them.

## [1.3.7] - 2026-08-14

### ✨ Added

- Added an option to keep the navigation bar visible in the book reader when reader controls are hidden.

## [1.3.6] - 2026-08-14

### 🐛 Fixed

- Book-reader translation popups now remain visible and re-anchor while scrolling without conflicting with text-selection action menus.

## [1.3.5] - 2026-08-14

### 🐛 Fixed

- Book reader progress indicators now reflect the visible scrollable range accurately, preserve the actual resume position independently, and stay within rounded screen corners.

## [1.3.4] - 2026-08-13

### 🐛 Fixed

- Book reader text reflow no longer causes a delayed jump after changing text size.

## [1.3.3] - 2026-08-13

### ✨ Added

- Added adjustable book-reader text size from 80% to 200% in 10% steps, with direct value entry and reading position preservation when text reflows.
- Added configurable book-reading progress, including an option to hide it or choose percentage, edge fill rail, edge position marker, or bottom hairline styles.

### 🧩 Improved

- Immersive video controls now hide automatically after three seconds of active playback and reappear when you interact with playback controls.

## [1.3.2] - 2026-08-13

### 🧩 Improved

- Book downloads are now discovered and reflected in library and update counts progressively, and queued manga or book downloads resume after an app restart unless you explicitly paused them.

### 🐛 Fixed

- Leaving the entry notes editor now preserves the final text edit even when it occurs before the autosave delay completes.
- Translation pickers now size correctly, show a clear no-results message for language searches, and keep compact translation controls aligned.

### ⚡️ Performance

- Improved responsiveness when browsing large libraries, filtering or grouping them, searching merge targets, and loading related entries.

## [1.3.1] - 2026-08-11

### 🐛 Fixed

- Manga and book readers now keep retryable startup failures on screen with a `Retry` action instead of closing immediately.
- Webtoon auto-scroll now stops when you manually scroll, zoom, or drag the reader.
- Library tabs now preserve the selected page separately for each profile when switching profiles.

### 🧩 Improved

- Unread book chapters with saved partial progress now show a percentage read in chapter lists when available.

### ⚡️ Performance

- Improved responsiveness during profile startup and when browsing large libraries or entry chapter lists.

## [1.3.0] - 2026-08-10

### 🌟 Highlights

Listen to selected book passages and translation results with configurable speech engines and voices, while selecting text across whole book chapters for copying, translation, or speech.

### ✨ Added

- Added configurable text-to-speech for selected book passages and translation results, with selectable engines and voices, language-specific voice overrides, pitch controls, playback previews, and network-voice consent.
- Added chapter-wide text selection in the book reader (previously selection was possibly only inside one block).
- Added an optional book-reader status bar setting that keeps the status bar visible while reader controls are hidden.

### 🐛 Fixed

- Opening book-reader settings now preserves the current reading position.
- Translation picker dialogs now adapt their height to their content instead of occupying the full available height.
- Book reader navigation bars now match the reader appearance without an unwanted contrast overlay.

### ⚡️ Performance

- Book chapter transitions no longer interrupt continuous scrolling while adjacent chapters load.

## [1.2.1] - 2026-08-08

### ✨ Added

- Added a `Go to current chapter` action to entry screens that scrolls to the next chapter to
  continue reading and highlights it.

### 🔄 Changed

- Book reader progress stays visible when reader controls are hidden and moves above the controls
  when they are shown.

### ⚡️ Performance

- Improved responsiveness when loading large libraries or entry screens and moving between book
  chapters.

## [1.2.0] - 2026-08-08

### 🌟 Highlights

See supported manga images take shape while they download, with smoother book chapter transitions.

### ✨ Added

- Added optional progressive image loading for supported manga images, showing downloaded portions in
  manga readers and entry previews before the full image is available, including animated previews
  where supported. Experimental and available under Settings -> Advanced -> Progressive image loading.

### ⚡️ Performance

- Removed unnecessary work during Book chapter transition that caused noticeable lag
  for entries with large amount of chapters.

Based on [Mihon 0.20.4](https://github.com/mihonapp/mihon/releases/tag/v0.20.4)

## [1.1.4] - 2026-08-04

### 🐛 Fixed

- Restored the selected grouped library page after relaunch and kept grouped library pages isolated
  when switching profiles.

Based on [Mihon 0.20.3](https://github.com/mihonapp/mihon/releases/tag/v0.20.3)

## [1.1.3] - 2026-08-04

### ⚡ Improved

- Prefetch the first viewport of the next book chapter for smoother chapter transitions.

### 🐛 Fixed

- Restored tracking data correctly from backups.

## [1.1.2] - 2026-08-03

### 🌟 Highlights

Customize library grouping levels while navigating immersive manga and book readers more reliably.

### ✨ Added

- Configure the library grouping hierarchy by enabling and reordering category, entry type, and
  source levels, or view all entries without grouping.

### 🐛 Fixed

- Restored page navigation in immersive manga browsing while an image is zoomed in.
- Prevented chapter transition controls in the book reader from triggering reader tap actions.

## [1.1.1] - 2026-08-02

### 🌟 Highlights

Jump directly to any page while browsing manga in immersive mode with the new page scrubber.

### ✨ Added

- Added a bottom page scrubber to immersive manga browsing for quick navigation with haptic
  feedback while scrubbing.

## [1.1.0] - 2026-08-02

### 🌟 Highlights

Review and resume source migrations while replacement searches run in the background, with clearer
immersive-media loading and more reliable downloads.

### ✨ Added

- Source migration can search replacement entries in the background, with review filters,
  per-entry replacement selection, conflict handling, pause and resume controls, and progress
  notifications.

### ⚡ Improved

- Immersive manga and anime browsing now provides clearer loading and retry feedback, with preview
  backgrounds and download progress for manga pages while they load.

### 🐛 Fixed

- Grouped merged entries into a single merge target instead of listing each member separately.
- Queued BOOK downloads in reading order.
- Cleared selected chapters after they are queued for download.

[Unreleased]: https://github.com/pa2x2/katari/compare/v3.18.0...HEAD
[3.18.0]: https://github.com/pa2x2/katari/releases/tag/v3.18.0
[3.17.0]: https://github.com/pa2x2/katari/releases/tag/v3.17.0
[3.16.0]: https://github.com/pa2x2/katari/releases/tag/v3.16.0
[3.15.2]: https://github.com/pa2x2/katari/releases/tag/v3.15.2
[3.15.1]: https://github.com/pa2x2/katari/releases/tag/v3.15.1
[3.15.0]: https://github.com/pa2x2/katari/releases/tag/v3.15.0
[3.14.2]: https://github.com/pa2x2/katari/releases/tag/v3.14.2
[3.14.1]: https://github.com/pa2x2/katari/releases/tag/v3.14.1
[3.14.0]: https://github.com/pa2x2/katari/releases/tag/v3.14.0
[3.13.1]: https://github.com/pa2x2/katari/releases/tag/v3.13.1
[3.13.0]: https://github.com/pa2x2/katari/releases/tag/v3.13.0
[3.12.1]: https://github.com/pa2x2/katari/releases/tag/v3.12.1
[3.12.0]: https://github.com/pa2x2/katari/releases/tag/v3.12.0
[3.11.2]: https://github.com/pa2x2/katari/releases/tag/v3.11.2
[3.11.1]: https://github.com/pa2x2/katari/releases/tag/v3.11.1
[3.11.0]: https://github.com/pa2x2/katari/releases/tag/v3.11.0
[3.10.1]: https://github.com/pa2x2/katari/releases/tag/v3.10.1
[3.10.0]: https://github.com/pa2x2/katari/releases/tag/v3.10.0
[3.9.1]: https://github.com/pa2x2/katari/releases/tag/v3.9.1
[3.9.0]: https://github.com/pa2x2/katari/releases/tag/v3.9.0
[3.8.0]: https://github.com/pa2x2/katari/releases/tag/v3.8.0
[3.7.1]: https://github.com/pa2x2/katari/releases/tag/v3.7.1
[3.7.0]: https://github.com/pa2x2/katari/releases/tag/v3.7.0
[3.6.0]: https://github.com/pa2x2/katari/releases/tag/v3.6.0
[3.5.0]: https://github.com/pa2x2/katari/releases/tag/v3.5.0
[3.4.5]: https://github.com/pa2x2/katari/releases/tag/v3.4.5
[3.4.4]: https://github.com/pa2x2/katari/releases/tag/v3.4.4
[3.4.3]: https://github.com/pa2x2/katari/releases/tag/v3.4.3
[3.4.2]: https://github.com/pa2x2/katari/releases/tag/v3.4.2
[3.4.1]: https://github.com/pa2x2/katari/releases/tag/v3.4.1
[3.4.0]: https://github.com/pa2x2/katari/releases/tag/v3.4.0
[3.3.3]: https://github.com/pa2x2/katari/releases/tag/v3.3.3
[3.3.2]: https://github.com/pa2x2/katari/releases/tag/v3.3.2
[3.3.1]: https://github.com/pa2x2/katari/releases/tag/v3.3.1
[3.3.0]: https://github.com/pa2x2/katari/releases/tag/v3.3.0
[3.2.1]: https://github.com/pa2x2/katari/releases/tag/v3.2.1
[3.2.0]: https://github.com/pa2x2/katari/releases/tag/v3.2.0
[3.1.3]: https://github.com/pa2x2/katari/releases/tag/v3.1.3
[3.1.2]: https://github.com/pa2x2/katari/releases/tag/v3.1.2
[3.1.1]: https://github.com/pa2x2/katari/releases/tag/v3.1.1
[3.1.0]: https://github.com/pa2x2/katari/releases/tag/v3.1.0
[3.0.1]: https://github.com/pa2x2/katari/releases/tag/v3.0.1
[3.0.0]: https://github.com/pa2x2/katari/releases/tag/v3.0.0
[2.0.6]: https://github.com/pa2x2/katari/releases/tag/v2.0.6
[2.0.5]: https://github.com/pa2x2/katari/releases/tag/v2.0.5
[2.0.4]: https://github.com/pa2x2/katari/releases/tag/v2.0.4
[2.0.3]: https://github.com/pa2x2/katari/releases/tag/v2.0.3
[2.0.2]: https://github.com/pa2x2/katari/releases/tag/v2.0.2
[2.0.1]: https://github.com/pa2x2/katari/releases/tag/v2.0.1
[2.0.0]: https://github.com/pa2x2/katari/releases/tag/v2.0.0
[1.17.1]: https://github.com/pa2x2/katari/releases/tag/v1.17.1
[1.17.0]: https://github.com/pa2x2/katari/releases/tag/v1.17.0
[1.16.4]: https://github.com/pa2x2/katari/releases/tag/v1.16.4
[1.16.3]: https://github.com/pa2x2/katari/releases/tag/v1.16.3
[1.16.2]: https://github.com/pa2x2/katari/releases/tag/v1.16.2
[1.16.1]: https://github.com/pa2x2/katari/releases/tag/v1.16.1
[1.16.0]: https://github.com/pa2x2/katari/releases/tag/v1.16.0
[1.15.1]: https://github.com/pa2x2/katari/releases/tag/v1.15.1
[1.15.0]: https://github.com/pa2x2/katari/releases/tag/v1.15.0
[1.14.2]: https://github.com/pa2x2/katari/releases/tag/v1.14.2
[1.14.1]: https://github.com/pa2x2/katari/releases/tag/v1.14.1
[1.14.0]: https://github.com/pa2x2/katari/releases/tag/v1.14.0
[1.13.3]: https://github.com/pa2x2/katari/releases/tag/v1.13.3
[1.13.2]: https://github.com/pa2x2/katari/releases/tag/v1.13.2
[1.13.1]: https://github.com/pa2x2/katari/releases/tag/v1.13.1
[1.13.0]: https://github.com/pa2x2/katari/releases/tag/v1.13.0
[1.12.0]: https://github.com/pa2x2/katari/releases/tag/v1.12.0
[1.11.0]: https://github.com/pa2x2/katari/releases/tag/v1.11.0
[1.10.2]: https://github.com/pa2x2/katari/releases/tag/v1.10.2
[1.10.1]: https://github.com/pa2x2/katari/releases/tag/v1.10.1
[1.10.0]: https://github.com/pa2x2/katari/releases/tag/v1.10.0
[1.9.0]: https://github.com/pa2x2/katari/releases/tag/v1.9.0
[1.8.6]: https://github.com/pa2x2/katari/releases/tag/v1.8.6
[1.8.5]: https://github.com/pa2x2/katari/releases/tag/v1.8.5
[1.8.4]: https://github.com/pa2x2/katari/releases/tag/v1.8.4
[1.8.3]: https://github.com/pa2x2/katari/releases/tag/v1.8.3
[1.8.2]: https://github.com/pa2x2/katari/releases/tag/v1.8.2
[1.8.1]: https://github.com/pa2x2/katari/releases/tag/v1.8.1
[1.8.0]: https://github.com/pa2x2/katari/releases/tag/v1.8.0
[1.7.0]: https://github.com/pa2x2/katari/releases/tag/v1.7.0
[1.6.0]: https://github.com/pa2x2/katari/releases/tag/v1.6.0
[1.5.5]: https://github.com/pa2x2/katari/releases/tag/v1.5.5
[1.5.4]: https://github.com/pa2x2/katari/releases/tag/v1.5.4
[1.5.3]: https://github.com/pa2x2/katari/releases/tag/v1.5.3
[1.5.2]: https://github.com/pa2x2/katari/releases/tag/v1.5.2
[1.5.1]: https://github.com/pa2x2/katari/releases/tag/v1.5.1
[1.5.0]: https://github.com/pa2x2/katari/releases/tag/v1.5.0
[1.4.1]: https://github.com/pa2x2/katari/releases/tag/v1.4.1
[1.4.0]: https://github.com/pa2x2/katari/releases/tag/v1.4.0
[1.3.12]: https://github.com/pa2x2/katari/releases/tag/v1.3.12
[1.3.11]: https://github.com/pa2x2/katari/releases/tag/v1.3.11
[1.3.10]: https://github.com/pa2x2/katari/releases/tag/v1.3.10
[1.3.9]: https://github.com/pa2x2/katari/releases/tag/v1.3.9
[1.3.8]: https://github.com/pa2x2/katari/releases/tag/v1.3.8
[1.3.7]: https://github.com/pa2x2/katari/releases/tag/v1.3.7
[1.3.6]: https://github.com/pa2x2/katari/releases/tag/v1.3.6
[1.3.5]: https://github.com/pa2x2/katari/releases/tag/v1.3.5
[1.3.4]: https://github.com/pa2x2/katari/releases/tag/v1.3.4
[1.3.3]: https://github.com/pa2x2/katari/releases/tag/v1.3.3
[1.3.2]: https://github.com/pa2x2/katari/releases/tag/v1.3.2
[1.3.1]: https://github.com/pa2x2/katari/releases/tag/v1.3.1
[1.3.0]: https://github.com/pa2x2/katari/releases/tag/v1.3.0
[1.2.1]: https://github.com/pa2x2/katari/releases/tag/v1.2.1
[1.2.0]: https://github.com/pa2x2/katari/releases/tag/v1.2.0
[1.1.4]: https://github.com/pa2x2/katari/releases/tag/v1.1.4
[1.1.3]: https://github.com/pa2x2/katari/releases/tag/v1.1.3
[1.1.2]: https://github.com/pa2x2/katari/releases/tag/v1.1.2
[1.1.1]: https://github.com/pa2x2/katari/releases/tag/v1.1.1
[1.1.0]: https://github.com/pa2x2/katari/releases/tag/v1.1.0
[1.0.0]: https://github.com/pa2x2/katari/releases/tag/v1.0.0
