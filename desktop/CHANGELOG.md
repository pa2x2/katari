# Desktop Changelog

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
- **Migration:** Clicks no longer reach the page behind while a title is migrating.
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

## [1.15.0] - 2026-12-30

### Highlights

- **Browse:** Many sources that failed on the desktop work, and captchas and sign-ins they ask for open in a window.
- **Sync:** Katari asks before many titles go because another device removed them, and fixes many cases where progress or titles got lost.
- **Backups:** Katari backs up your data before big changes, and a restore can bring back what was removed since.

### Added

- **Library:** With *Continue button* on, every book in *Shelf* that has something to continue shows the button.
- **Browse:** Animiru and Aniyomi extensions built with the release candidate of extensions-lib 18 are supported.
- **Sync:** Katari asks before many titles, or a profile with many, go from this device because another one removed them.
- **Backups:** Katari makes a backup before a restore, a profile's deletion, a first sync and large removals, under *Made before big changes*.
- **Backups:** On a device that syncs, *Bring back what was removed since* makes a restore return titles and profiles removed after the backup.
- **Settings:** Settings pages have a search button in a narrow window, which lists what it finds on that page before other settings.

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
- **Comic reader:** Long strip pages go blank less often when you quickly scroll back, or read on after jumping to an earlier page.
- **Sync:** A new device gets all your titles and their categories first, before chapters and history, with sync server 1.7.0 or later.
- **Sync:** A title you open during a long sync gets its chapters and progress at once, instead of after the sync.
- **Sync:** A server older than the app, but at least 1.2.0, no longer stops sync: only what the server doesn't support waits, and *Sync* says so.
- **Sync:** *Library* shows how far a new device's first download is, and offers *Use this network* when it waits for an unmetered one.
- **Sync:** Changes that couldn't reach your server sync as soon as the computer is on a network that reaches it, instead of at the next scheduled try.
- **Sync:** The next chapter or episode downloads while you read or watch when only your server has it, unless the network is metered.
- **Sync:** Clearing history or resetting per-series reader settings says when it happens on every linked device too.
- **Settings:** Search finds a setting by words in any order, including the name of its page, and ignores accents and hyphens.
- **Settings:** Search forgives a typo or two when nothing matches what you typed exactly.
- **App:** Copying text shows just *Copied to clipboard*, instead of adding a shortened piece of the text.
- **App:** The update window opens again once the update is ready, if you closed it while it was downloading.
- **App:** The update window no longer opens over a reader or the video player.

### Performance

- **Entry page:** The first title you open no longer waits for your desktop's clock setting.
- **Sync:** Local titles with thousands of files upload several times faster.
- **App:** From the next update on, screens you open for the first time after an update no longer freeze the window for as long.

### Fixed

- **Updates:** A chapter or episode its source opens later than planned no longer waits for the next library update.
- **Updates:** A chapter or episode that was due to open while Katari was closed is checked for at the next start.
- **Browse:** Opening a text setting of a source, such as its address, no longer closes Katari with some extensions.
- **Browse:** The settings of a source that fails to take a change show the error instead of closing Katari.
- **Browse:** Videos of sources such as *Watchroo* and *HexaWatch* load instead of failing with *makeMeasureSpec*.
- **Browse:** Some sources no longer stall now and then while loading.
- **Browse:** Captchas that need a click open in a window, instead of failing with *Captcha cancelled*.
- **Browse:** Sources that ask for a password or a sign-in, such as *HanabiManga*, show their window instead of failing.
- **Browse:** Pages a source writes text on, such as translated bubbles and author's notes, load instead of failing.
- **Browse:** Chapters that are PDF files, as in *JabraScan*, open instead of failing.
- **Browse:** Books in RAR and 7z archives on a *Jellyfin* server open instead of failing.
- **Browse:** Browsing *Aquellos Que Traducen Scan*, *Epsilon Scan* and *ToonLivre*, and searching *Project Suki*, work instead of failing.
- **Browse:** Chapters of *MangaTek* and *ProComic*, and videos of *WIT ANIME*, open instead of failing.
- **Browse:** Videos on *Voe* play when it offers them only as a file to download.
- **Browse:** Pages a source puts back together no longer come out scrambled, or washed out where they are grey.
- **Browse:** Extensions no longer fail to install or update with the error *Insufficient maximum stack size*.
- **Browse:** Source languages you chose are no longer reset when you add your first extension store.
- **Browse:** Web pages and the checks of sites no longer take a few extra seconds to open on a busy computer.
- **Browse:** Katari no longer closes when the browser that shows its web pages crashes while a page opens or loads.
- **Entry page:** The unread count above a season, volume or merged title leaves out locked chapters.
- **Entry page:** A merged title no longer shows as new on a date that is still to come.
- **Entry page:** *Start* and *Resume* no longer show when every unread chapter or unwatched episode is locked.
- **Entry page:** A custom cover stays as it was when a new one can't be saved whole, such as on a full disk.
- **Comic & Book readers:** Progress from another device that arrives while a chapter opens is no longer missed.
- **Video player:** Videos that some sites disguise as pictures no longer fail to start.
- **Video player:** A video left paused no longer replaces a newer position from another device.
- **Video player:** *Play* at the end of an episode starts it over, instead of leaving it paused at the start.
- **Video player:** A single click on the picture-in-picture window no longer returns the video to the main window.
- **Video player:** Going back from *Subtitle settings* closes them, instead of the player.
- **Sync:** Local titles of more than 100 files upload in one go, instead of stopping for up to an hour partway.
- **Sync:** A change that waits for an unmetered network no longer keeps sync running.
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
- **Sync:** Signing in on a computer you copied Katari's data to no longer signs out the first one.
- **Sync:** The time left on a *Link a device* code no longer skips seconds as it counts down.
- **Backups:** A profile in a backup restores into the one of the same name on this device, instead of becoming a second one.
- **Backups:** *Backups to keep* no longer deletes the newest backup when the clock was wrong before.
- **Settings:** Search opens the right one of two settings with the same name on a page, such as *Split wide pages*.
- **Settings:** Search finds *Sync*, and its options on a device that syncs.
- **Notifications:** The notification of one title's new chapters goes away once you read them, here or on another device.
- **App:** An update that fails because the disk is full says so, instead of telling you to move Katari.

## [1.14.0] - 2026-12-29

### Highlights

- **Library:** Your titles can stand on shelves as books, and a missing cover is drawn from the title's name.
- **Entry page:** A title's own artwork, or its cover printed in dots, opens its page, and *Resume* shows how far you are.
- **Video player:** Katari looks up when intros and credits play, and an episode counts as watched once its credits start.

### Added

- **Library:** The display mode *Shelf* stands titles on shelves as books, in your library, sources and feeds.
- **Library:** *Open covers to show what's next*, once you turn it on, opens the cover of a library title you rest the mouse on or reach with the arrow keys.
- **Entry page:** Films and shows have stills on their page, when their source offers them.
- **App:** Enter takes what a message offers, such as *Undo*, and retries a chapter or episode that failed to load.
- **App:** A nightly has an icon of its own, with a moon around the logo.

### Changed

- **Updates:** In *Upcoming*, the date stands beside what comes out that day, and stays in view while you scroll through it.
- **History:** The date stands beside what you read or watched that day, and stays in view while you scroll through it.
- **Feeds:** Chronological feeds check for new items each time you open *Feeds* or return to the app there, not only the first time.
- **Entry page:** A chapter or episode with a title of its own shows its number in the line under it.
- **Entry page:** A series' background art shows clear at the top of its page instead of blurred and faint.
- **Entry page:** A title without background art has its cover printed in dots at the top of its page instead of blurred.
- **Entry page:** The title is set in heavy type, smaller the longer it is.
- **Entry page:** Comics offer a preview of their first pages unless you turned previews off.
- **Comic reader:** *Progressive image loading*, which shows a page while it downloads, is on unless you turned it off.
- **Book reader:** A book opens in the reading mode its source suggests until you pick one for it.
- **Comic & Book readers:** *Click zones* is *Disabled* unless you picked a layout, so a click only shows the menu.
- **Video player:** An episode counts as watched when its credits start, or shortly before its end when they aren't known, instead of at 90%.
- **Video player:** *Find intro and credits times online* is on unless you turned it off, and sends series titles to AniList, Wikidata and TVmaze, and episode numbers to AniSkip, TheIntroDB and IntroDB.
- **Video player:** *Seek preview* is on unless you turned it off.
- **Statistics:** Recaps stack your top five titles as books in the colours of their covers.
- **Settings:** *Enable extensions auto-update* is on unless you turned it off.
- **Settings:** *Also compare descriptions and authors* is on unless you turned it off, so Katari finds more duplicates, and some that aren't.
- **Appearance:** Tabs and the dock have rounded corners instead of fully round ends.
- **Appearance:** Cards are lighter than the page in the light *Default* theme.
- **App:** While something loads, a leaf turns into a book, a play button and a comic panel.
- **App:** When a newer version has changed your library, Katari says so and offers the download instead of opening it.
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

- **Comic & Book readers:** With *Chapter transition* on *When needed*, the card between two chapters no longer disappears while you look at it.
- **Downloads:** A chapter you retry no longer gets stuck in the queue while another source downloads.
- **Browse:** Details you remove from a *Local source* title no longer stay on its page.
- **Appearance:** The drawings of the display modes no longer blend into their background in some themes.
- **Appearance:** The frame around a link you reach with the keyboard no longer covers its letters.
- **App:** The notes of an update cover every version since yours, even when yours is several weeks old.

## [1.13.0] - 2026-12-27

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

## [1.12.2] - 2026-12-26

### Changed

- **App:** The messages after removing a feed, or after downloading from a title outside Library, close on their own after 10 seconds.

### Improved

- **Video player:** Notices such as *Skipped intro* go away after 4 seconds instead of 8.
- **App:** Messages that say why something failed stay for 10 seconds instead of 4.

### Fixed

- **Entry page:** Chapters that lack a number, or share a date in a list sorted by date, are read oldest first instead of newest first.
- **Entry page:** A new chapter no longer takes the read mark of another with the same name, such as one from a second scanlator.
- **Comic reader:** *Skip duplicate chapters* no longer skips chapters without a number.
- **App:** The label of a selected filter no longer looks cut off.

## [1.12.1] - 2026-12-25

### Added

- **App:** A source that lacks a setting, such as an API key, offers *Source settings* to fill it in on the spot.

### Fixed

- **Viewer settings:** Buttons moved with *Arrange tools* no longer jump back to their old places after *Done*.
- **Browse:** A web page an extension opens in a dialog resizes with the window.
- **App:** The tray icon and its menu no longer ignore clicks after Katari starts at login.

## [1.12.0] - 2026-12-25

### Highlights

- **Entry page:** A series shows far more of what its source knows, from its other names and rating to volumes and languages.
- **Viewer settings:** The buttons of the readers and the video player go where you want them.
- **App:** The keyboard reaches more in the app.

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
- **Migration:** *Search manually* finds a replacement when none of the matches is right.
- **Migration:** Series move on their own when their source's extension gives them a new place.
- **Comic reader:** Chapters play the music their source gives them.
- **Comic reader:** Auto-scroll and which chapters to skip can be set for each series.
- **Book reader:** Hiding or replacing text can be undone.
- **Book reader:** Ctrl+C copies the selected text, and Escape clears the selection.
- **Comic & Book readers:** Tab shows the bars and moves through them.
- **Video player:** Tab shows the controls and moves through them.
- **Text-to-speech:** *Speed* sets how fast the voice speaks, from 0.25x to 3x.
- **Downloads:** *Use this network* lets downloads waiting for an unmetered network go ahead once.
- **Downloads:** *Data and storage* shows how much space your downloads take.
- **Notifications:** A notification says which chapters failed to translate or enhance, and why.
- **App:** The arrow keys, Page Up, Page Down, Home and End move between titles, rows and buttons.
- **App:** Right-clicking a source, extension, feed, chapter group or cover in Browse, or a series' title, author or genre, opens a menu.
- **App:** The Menu key and Shift+F10 open the menu a right-click opens.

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
- **App:** Katari counts the installations in use, even with *Allow analytics* off, unless you turn off *Count this installation*.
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
- **Settings:** Search finds settings pages, the choices inside a setting and everyday words such as "fingerprint".
- **Settings:** *Advanced* asks before it clears cookies, WebView data, trusted extensions or per-series settings.
- **Video player:** An episode stopped near its end, or partway through watching it again, continues from where you left it.
- **Video player:** *Playback quality* lists every quality the site has.
- **Video player:** Skipping the closing credits automatically goes straight to the next episode.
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
- **App:** Going back from a page opened in the sidebar returns to the series you were on.
- **App:** A clear frame shows which title, row or button the keyboard is on.

### Fixed

- **Browse:** Resetting a source's filters no longer crashes the app.
- **Browse:** Extensions built for newer versions of Mihon no longer fail to load series.
- **Browse:** Sources that read their site through a hidden web page no longer get garbled text.
- **Browse:** Clearing a source's search and filters shows *Popular* again.
- **App:** Selecting the search icon puts the cursor in the search field.
- **App:** "Just now" and "Today" keep up while a screen stays open.
- **Downloads:** Removing a title from one profile no longer deletes downloads another profile still has.
- **Sync:** Titles merged on one device stay merged on the others.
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
- **Video player:** A video whose subtitles load slowly no longer ignores pause or plays on after you leave it.
- **Video player:** An audio track you don't play no longer keeps a video from starting when it loads slowly or not at all.
- **Video player:** The controls no longer cover styled and picture subtitles.
- **Video player:** *Fill* no longer cuts off styled and picture subtitles.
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
- **Library:** Cover grids keep the same titles in view when the window is resized.
- **Notifications:** Download, translation and enhancement notifications no longer show titles from a locked profile.

## [1.11.1] - 2026-12-21

### Performance

- **Library:** A large library opens faster.
- **Updates:** *Updates* opens faster with a large library.

### Fixed

- **Feeds:** The count of new items at the top of a feed goes away once one of them is on screen, instead of when you reach the top.
- **Comic & Book readers:** The *Book* page turn follows slanted swipes like level ones.
- **Video player:** An episode keeps loading or playing when its source's extension updates.
- **Downloads:** An episode download carries on when its source's extension updates.

## [1.11.0] - 2026-12-19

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
- **Immersive view:** Clicking a clip pauses it.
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

### Performance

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
- **App:** Shortcut keys in tooltips match the tooltip's colours.

## [1.10.0] - 2026-12-16

### Added

- **Image enhancement:** *Upscaling* enlarges comic pages with models that run on your device.
- **Image enhancement:** *Add a model* adds your own upscaler from a PyTorch, safetensors or ncnn file.
- **Image enhancement:** *Enhance* in a chapter's download menu upscales downloaded chapters in the background.
- **Image enhancement:** *Auto-enhance* upscales new chapters as they arrive and the chapters ahead of the one you read.
- **Comic reader:** Pages upscale as they open, the page on screen first, with a sparkle by its number while it works.
- **Comic reader:** *Scaling filter* offers *FSR 1* for sharper enlarged pages.
- **Comic reader:** *Sharpening* sharpens pages from 10% to 100%, in long strip and paged modes alike.
- **Video enhancement:** *Anime4K* upscales anime as it plays in mpv, with a *Mode* and *Strength* to pick in the player's *Picture* tab.
- **Video enhancement:** *Add a model* adds your own mpv .glsl shader to the upscalers.
- **Entry page:** *Updates* has *Download new chapters* and *Translate new chapters*, each set to *Library*, *Always* or *Never* for the series.
- **Browse:** *Filter sources* has a *Find a source* field that matches a source's name or language.
- **Sync:** Upscaling models you add sync to your other devices.

### Changed

- **Comic reader:** *Translate new chapters*, with *Library*, *Always* and *Never*, replaces *Translate downloads* in the text languages sheet.
- **Entry page:** A chapter's translation mark sits in the line under its title instead of on its download button.
- **Translation:** Translation servers on your local network can use plain HTTP.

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

## [1.9.2] - 2026-12-12

### Changed

- **Video player:** The panels behind the controls are see-through, so the picture shows through them.

### Improved

- **App:** An update installs only when it is signed with Katari's release key.

### Fixed

- **Appearance:** Dividers and card frames show on sheets in the dark *Default* theme.

## [1.9.1] - 2026-12-12

### Changed

- **Library:** Updating is the refresh icon in the bar again, instead of an item in ⋮.
- **Updates:** *Update library* is the refresh icon in the bar again, instead of an item in ⋮.
- **Browse:** *Check for updates* on *Extensions* is the refresh icon in the bar again, instead of an item in ⋮.
- **Browse:** Refreshing *Feeds* is the refresh icon in the bar again, instead of an item in ⋮.

## [1.9.0] - 2026-12-11

> Before updating: Syncing needs sync server 1.3.0, so update your server first, or this device stops syncing until you do.

### Added

- **Video player:** *Find online* in the player's *Subtitles & audio* tab finds subtitles for the episode on OpenSubtitles and adds the one you pick.
- **Video player:** *Audio timing* in *Subtitles & audio* plays the sound up to 10 seconds earlier or later.
- **Video player:** You can turn off *Hardware decoding* for videos that show green, black or broken pictures.
- **Comic & Book readers:** *Page turn* replaces *Animate page transitions*, and its *Book* choice turns pages like the leaves of a printed book, which you can drag by a corner.
- **Book reader:** The *Ink* theme shows black text on pure white.
- **Book reader:** *Text weight* sets body text to *Regular*, *Semibold* or *Bold*.
- **Browse:** On a source without filters, a button with your search brings its results back after you switch to *Popular* or *Latest*.
- **Browse:** *Save as preset…* in a source's ⋮ menu saves the search on screen as a preset that *Add feed* lists.
- **Global search:** A `katari://search?q=…` link, such as one from a browser keyword, opens a search of your sources for its words.
- **Translation:** Translating chapters in the background shows a notification with its progress, *Pause* and *Cancel all*.
- **Notifications:** A notification of new chapters for one title has buttons that mark them read or download them.
- **Sync:** Subtitles you add to episodes sync to your other devices.
- **Sync:** *Keep mine* offers *Keep on every device*, which sends your value to your other devices, beside *Keep only on this device*.
- **Sync:** *Keep all mine* keeps your value for every setting one sync changed.
- **App:** Wide windows show a sidebar that names every tab and *More*'s pages, with your profile and sync status at its foot.

### Changed

- **Appearance:** The *Default* theme takes its colours from Katari's icon, with deep indigo and clay accents when dark and dark blue on cream when light.
- **Appearance:** Titles, headings and figures use the Murecho typeface.
- **App:** Screens have a one-row bar with the title in the middle, instead of a large title that shrinks as you scroll.
- **Library:** Updating moved from the refresh icon in the bar into ⋮.
- **Updates:** *Update library* moved from the bar into ⋮.
- **History:** The search field takes the title's place in the bar.
- **Browse:** The search field in the bar searches all your sources, in place of the *Global search* button on *Sources*.
- **Browse:** Extensions have their own search field, *Find an extension*, above their list.
- **Browse:** A source's search field takes the title's place in its bar.
- **Entry page:** Actions are chips that wrap onto more lines instead of a row that scrolls.
- **Entry page:** The time spent on a title is a chip among its actions instead of a line above the description.
- **Comic reader:** The top and bottom bars float as panels set in from the window's edges.
- **Book reader:** The top and bottom bars float as panels set in from the window's edges, in the reading theme's colours.
- **Video player:** The controls under the video are one bar the window's width, with the timeline on top and the times at its ends.
- **Video player:** The controls sit on panels in the app theme's colours, light in a light theme, instead of straight on the video.
- **Video player:** The loading and error screens take the app theme's background instead of black.
- **Sync:** The notice that settings arrived from your other devices offers *Review*, which lists what that sync changed, instead of *Keep mine* for all of it.
- **Settings:** The settings pages are sorted into four named groups: *Reading and watching*, *Library and sources*, *Your data* and *App*.
- **Settings:** The search field at the top of the settings list shows matching settings in the list's place, instead of on a search screen of its own.

### Improved

- **Browse:** *Add feed* offers *Filtered feed…* only for sources that have filters.
- **Video player:** Subtitles rise above the controls while they show, instead of being covered by them.
- **Sync:** Settings your other devices changed that you haven't looked at yet put a dot on the sync icon and a row at the top of the *Sync* page.
- **Settings:** The *Data and storage* row says when an automatic backup failed or is waiting.
- **Statistics:** The recap stands still when your desktop is set to reduce motion.
- **App:** When a bar runs out of room, its icons fold into ⋮ before its title is cut short.

### Fixed

- **Browse:** A source without filters no longer shows a *Filter* button that opens an empty sheet.
- **Book reader:** Margins and indents stay on the side the book puts them when Katari's language is written right to left, such as Arabic.
- **Statistics:** A long top genre on a recap's summary card gets a line of its own instead of being cut short.
- **Notifications:** Buttons on notifications left from before Katari restarted, such as *Resume* or *Mark as read*, work.
- **App:** *Start at login* no longer leaves Katari's icon in the middle of the screen until you open the window.

## [1.8.3] - 2026-12-10

### Performance

- **App:** Katari starts faster after it has run a few times.

## [1.8.2] - 2026-12-10

### Changed

- **Downloads:** A downloaded chapter's button shows a check inside a ring instead of a filled circle.

### Improved

- **Updates:** A group's download button shows a piece for each chapter in every state, not only when it's partly downloaded.
- **Translation:** When the translate toolbar runs out of room, its tools fold into ⋮ before the languages are cut short.
- **App:** Notices in narrow windows and at large font sizes put their buttons under the text instead of squeezing it into a narrow column.

### Fixed

- **Video player:** Intro and credits marks on the timeline no longer take the played part's colour in themes such as *Strawberry Daiquiri* and *Yotsuba*.
- **Translation:** Translating or selecting text on a comic page no longer crashes Katari when the page's cached copy was cleared while you read.

## [1.8.1] - 2026-12-06

### Changed

- **More:** The app logo no longer sits above your profile at the top of *More*.

### Improved

- **Browse:** Sites see Katari as the Chrome version its built-in browser runs, with the browser details that version of Chrome sends.

### Fixed

- **Library:** A Random sort set to shuffle again *When I finish a title* draws a new order right after you finish a title in the reader, not the next time the library opens.
- **Comic reader:** A page whose download stalled loads again as soon as you turn to it, instead of after the download times out.
- **Entry page:** Saving a cover that hasn't loaded reports a failure instead of saying it was saved.
- **Entry page:** The *Release estimate* dialog no longer crashes Katari.

## [1.8.0] - 2026-12-05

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

### Performance

- **App:** Screens such as a title's page open without stalling the first time after Katari starts.
- **App:** Katari starts faster.

### Fixed

- **Video player:** A show whose source lists each season as its own title finds intro times under the show's name, not under names such as "Season 3".

## [1.7.0] - 2026-12-02

> Before updating: Katari stops loading extensions built with SDK 4.x, so check that their stores offer SDK 5.0 builds first.

### Added

- **Book reader:** Books written in vertical columns, such as Japanese novels, read that way, and *Writing* turns any book's text vertical or horizontal.
- **Book reader:** Readings such as furigana show in small text above the words, and *Show readings* hides them.
- **Book reader:** Emphasis dots show above the words a book marks with them.
- **Book reader:** *Paragraph spacing* and *First-line indent* can replace the book's own.
- **Book reader:** *Letter spacing* and *Word spacing* can widen the text.
- **Book reader:** Long words break at the end of a line with a hyphen, by the rules of the book's language, and *Hyphenation* turns this off.
- **Backups:** A destination's page lists the backups it keeps with their size, and each can be restored, saved as a file or deleted.
- **Backups:** The *Storage location* page has *Open folder*, and the *Sync server* page has *Open on the web*.

### Changed

- **Browse:** Extensions built with SDK 4.x need an update, since Katari loads only those built with SDK 5.0.
- **Browse:** The languages you pick in *Filter extensions* no longer count as a filter, and *Reset* leaves them alone.
- **Book reader:** Text settings have a *Text* tab of their own.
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

## [1.6.1] - 2026-12-01

### Changed

- **Backups:** A device's Google Drive folder takes the device's name in Katari and is renamed along with it.

### Improved

- **Backups:** A destination's page shows *Backing up…* while a backup to it runs.
- **Statistics:** A year recap opened on one device is no longer marked new on your other devices.
- **Statistics:** The year recap notification goes away once the recap is opened on any device.

### Fixed

- **Sync:** Reading sessions of a migrated title no longer keep syncing back and forth between devices.

## [1.6.0] - 2026-12-01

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
- **Video player:** S opens and closes the settings panel.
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
- **App:** Scrollbars show while you scroll or point at them, then fade out.

### Performance

- **Library:** A large library loads faster.
- **Sync:** Syncing a large library finishes sooner.

### Fixed

- **Video player:** Enter skips an intro or credits after you click a control such as *Settings*.
- **Entry page:** Opening a long entry no longer ends in *Can't reach your other devices* while the server is fine.
- **Statistics:** The page stays at its top when the recap banner or goal strip loads in.
- **Statistics:** The year recap marks appear when a new day starts while the app is open.
- **Sync:** *Changed on other devices* no longer shows another setting's values, or crashes, as a menu's changes keep arriving.
- **Sync:** A show merged by its source arrives on your other devices with its season list.
- **Sync:** Disconnecting while the account is disabled still frees this device's place on the server.

## [1.5.0] - 2026-11-29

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

## [1.4.0] - 2026-11-28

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

- A first sync writes about half as much to disk.

### 🐛 Fixed

- Chapters of a profile this device doesn't sync no longer reach the sync account.
- With sync on, restoring into a profile made after deleting another no longer fails.
- A backup restored into a second profile keeps its reading activity there.
- Start downloading now works on a group of chapters in Updates.
- A source whose name was never recorded shows its ID instead of a blank name.
- A web page a site serves in place of a cover is no longer saved as the cover.
- Screens opened from setup no longer show the navigation.

## [1.3.0] - 2026-11-25

### ✨ Added

- Default subtitle look settings.

### 🔄 Changed

- A manga page that fails to load opens in the app's web view instead of the browser.

### 🧩 Improved

- The mouse drags destinations in the navigation editor without holding first.
- Drag handles in reorderable lists show the move cursor.

### ⚡️ Performance

- Syncing a large library is much faster, most of all on a device's first sync.

### 🐛 Fixed

- A device new to sync shows the full chapter list of each library entry, and its first refresh no longer fills Updates with old chapters.
- The destination dragged in the navigation editor stays under the pointer when settings show in two panes.

## [1.2.0] - 2026-11-24

### ✨ Added

- A Display panel on every cover screen: library, catalogs, feeds, library search, related entries and migration search.
- Ctrl + wheel or a touchpad pinch resizes covers in a grid.
- Cover-only grid and cover size in catalogs, feeds and related entries.
- Extra small cover size.

### 🔄 Changed

- Catalogs and feeds share one layout, and a source can keep its own.
- The Auto cover size is replaced by Medium.
- Cover grids use the full window width.

### 🐛 Fixed

- Covers from single-type sources no longer show a type badge, and type badges follow the Entry type badge setting.

## [1.1.5] - 2026-11-23

### 🧩 Improved

- Changed on other devices says what each change was, such as the old and new value or the filter that was turned on.

### 🐛 Fixed

- Signing in to sync no longer fails when you have reading time in chapters that were later deleted.
- Duplicate detection's settings show up in settings search, and What syncs lists them so you can choose them one by one.

## [1.1.4] - 2026-11-22

### ⚡️ Performance

- In the Long strip and Long strip with gaps modes, upcoming pages are decoded ahead, so tall pages show as soon as they scroll into view instead of staying blank during a fast scroll. Pages leaving the screen no longer make the scroll stutter.

## [1.1.3] - 2026-11-20

### 🐛 Fixed

- Recap pages that show covers appear at full size instead of shrunk.

## [1.1.2] - 2026-11-20

### 🐛 Fixed

- Video no longer skips a stretch or falls out of step with its audio when the host briefly refuses a segment or stops sending one partway.
- WebView no longer repeats a site's check over and over once the pass from an earlier check has expired.
- Recap pages too tall for the system's fonts shrink to fit instead of cutting off their last lines.
- The recap story fills the whole window. On wide windows the side navigation no longer stays beside it.

## [1.1.1] - 2026-11-16

### 🐛 Fixed

- You can pause a video while it is still loading, by clicking the loading indicator or pressing Space.
- Signing in through a site's popup in WebView, such as Google's, works. The popup hands its result back to the site that opened it and closes when it is done.

## [1.1.0] - 2026-11-16

### ✨ Added

- The player plays at any speed from 0.25x to 4x.
- Extra dim makes the picture darker than the screen's own brightness. Set it in the player's settings, with Shift+↑ and Shift+↓, or with Shift and the scroll wheel.

### 🔄 Changed

- The AppImage carries Chromium again, so WebView, site checks and source pages work from the first start. There is no Set up WebView step, download or WebView engine settings page any more.
- Clear WebView data is back in Settings › Advanced › Network.
- Holding the video plays it at twice the speed you chose, instead of always at 2x. Holding Space does the same, and a short press still plays or pauses.
- Manga, anime and books have new type icons: a comic page, a TV and an open book.
- A full resync waits for an unmetered network when changes do, unless Use metered networks for changes is on.

### 🧩 Improved

- Changes made offline sync as soon as the network is back.
- Disconnecting from sync takes effect at once, even offline. Your other devices stop listing this one once the server can be reached.
- Changes made while syncing is paused, or while they wait for an unmetered network, count as unsent when you disconnect, and the warning says how to send them first.
- The sync page says when synced changes wait because a device's clock is off. Setting the time automatically on every device fixes it.
- The sync page lists covers and fonts another device added that never reached the server.

### 🐛 Fixed

- If Chromium doesn't start within 30 seconds, the page waiting for it closes instead of the app crashing.
- Reading on a device whose clock is behind no longer loses to an older position synced from another device. At the first sync, the position read last is kept.
- An entry you add back, or migrate back to, after migrating away from it stays in the library on your other devices too.
- When two devices answer the same migration question differently, the later answer decides on every device.
- Changed on other devices lists a setting for 14 days after it reaches this device, even when the change itself is older.
- Keep mine is no longer offered for a setting you changed here after another device's change arrived.
- A chapter or episode renamed by its source or on another device keeps its download.
- The library's download badge counts only downloads of chapters and episodes the entry still has.
- Badges that don't fit beside a cover's unread count move to a second line instead of covering it.

## [1.0.2] - 2026-11-15

### 🐛 Fixed

- After the computer wakes from sleep or changes networks, the first requests to a source no longer hang until they time out.
- Video no longer plays out of step with its audio track after a short network drop. The player asks again for what failed, and if it still can't get it in time, playback stops with an error and keeps your place.
- Scrolling the feed switcher with a wheel or touchpad switches to the feed it turns to.

## [1.0.1] - 2026-11-15

### 🧩 Improved

- Statistics is easier to read. Each section leads with one large figure, and the Overview groups its cards by what they cover: today, the chosen period, the last 12 months and the library.
- The period's total, its chart and its split by type share one card, which shows a bar's own figures when you select it.
- Activity lists show each title once a day, under a header with the day's total. Select a title's count for its episodes or chapters, or a day for its sessions. A title's own list shows each chapter or episode once a day and marks the ones finished that day.
- A title's Your activity sheet shows the time spent, your progress and the last 12 months, with See activity for each day.
- Recaps lists the years first, then each finished month with the time spent in it.

### 🔄 Changed

- Progress and By media are now one Library card, and Activity patterns is now When you read.
- With a daily goal set, today's time and the goal streak show at the top of the Overview instead of replacing the daily average.

### 🐛 Fixed

- Earlier, from history, adds up to the same total as its list of titles. A title with more recorded sessions than history no longer lowers the total or drops a type from it.
- Updating a few picked entries no longer changes when Updates says the library was last updated, and no longer hides a newer update of the whole library from another device.
- The player's skip button sits on the timeline instead of high above it, and steps aside while the timeline previews a frame.

## [1.0.0] - 2026-11-13

### ✨ Added

- Subtitle timing in the player's settings moves subtitles earlier or later, in 0.1 s steps.
- Ctrl+W closes the window, as its close button does.

### 🔄 Changed

- A title's own reader or player value syncs only while its setting syncs on this device.

### 🧩 Improved

- What syncs lists the settings you chose one by one.

### 🗑️ Removed

- Scrolling sideways over the player, with a tilting wheel or a touchpad, no longer seeks. Drag the timeline or use the arrow keys instead.

## [1.0.0-beta.13] - 2026-11-12

### 🐛 Fixed

- Various sync fixes

## [1.0.0-beta.12] - 2026-11-12

> Sync in this version needs sync server 1.1.0. Update the server first, or sync stops until you do.

### ✨ Added

- Closing the window keeps Katari running in the tray. `Keep running` in the tray in Settings > General turns this off.
- `Start at login` opens Katari hidden in the tray when you sign in.
- Download on another device asks another device on your sync account to download chapters. The other device downloads them once the entry is in its library and shows a notification for chapters it couldn't download. A device that is offline gets the request when it next syncs, within a week. Both devices need this version.
- Settings > Touchpad sets natural scrolling for the whole app: as the system sets it, on, or off.
- The top of Updates shows a running library update's progress and what it has found so far, with Cancel.

### 🔄 Changed

- A new General settings page holds the app language and the date and time formats, which were in Appearance, and the tray switches.

### 🧩 Improved

- A touchpad swipe over the player changes the volume or seeks as far as your fingers move, follows them when the system scrolls naturally, and stops when they lift.
- A touchpad swipe pans a zoomed image as far as your fingers move, and an up or down swipe over a sideways row scrolls the page.
- Right-clicking a chapter's download button opens its menu instead of the chapter's.
- The update report shows a running update's progress, the entries it is checking and Cancel. A finished report says how long the update took and how many entries it checked.
- When one error fails entries on several sources, the update report lists it once with one retry, and Failed offers Retry all.
- Update report rows show the entry's type and source, and new chapters are named and open as they do in Updates.
- "An update is already running" offers View, which opens the running update's report.
- The Sync page lists your devices as soon as it opens and marks the ones connected now.

### 🐛 Fixed

- A wheel or touchpad scroll no longer leaves a large title or a sheet half open, and scrolling up at the top of a list opens the large title.

## [1.0.0-beta.11] - 2026-11-11

### ✨ Added

- Pressing and holding the sync icon syncs at once.

### 🧩 Improved

- AniSkip and TheIntroDB find intro and credits times for later seasons, reading the season from the source's season groups or episode names.
- You change a service's intro times match on one page that picks the series, season and episode and shows its times before you use them.
- The player's episode list, the manga reader's chapter list and the book reader's table of contents open with the current item in the middle.

### 🐛 Fixed

- In the long strip, a page loading above the one you're reading no longer pushes it down, and a page you scroll back to keeps its height.

## [1.0.0-beta.10] - 2026-11-11

### 🔄 Changed

- Settings, hints and notifications say click, press and hold, and row buttons where they said tap, long press and swipe.
- Sync, download, reader and translation settings and statuses talk about metered and unmetered networks instead of Wi-Fi and mobile data.
- Sync shows this device as a computer, and icons that pictured a phone or a tapping hand show a computer or a mouse.
- Settings no longer mention a secure screen or recap sharing the desktop app doesn't have, and Share crash logs is now Save crash logs.

### 🗑️ Removed

- The manga reader's Show actions on long tap setting. Holding the mouse button drags the page, and a right click opens its actions.

## [1.0.0-beta.9] - 2026-11-10

### ✨ Added

- Settings has a Notifications page with a switch that turns every notification off, one for each kind of notification, and Hide notification content, which moved there from Security and privacy.
- Profile locks and protected settings also take a fingerprint on systems whose own sign-in doesn't read the fingerprint reader.
- A touchpad pinch zooms and moves the manga reader's page or strip.
- The Library, the Extensions tab and the extensions sheet offer to install or uninstall the extensions you installed or uninstalled on your other devices. Installed extensions in What syncs turns this off.
- Katari loads extensions built with SDK 4.1, whose sources can use sites that only work with their scripts running.

### 🧩 Improved

- Touchpad scrolling follows your fingers and glides on after a flick, instead of moving in mouse-wheel steps.
- Scrolling or clicking to turn pages in the readers keeps the pointer hidden, and nudging the mouse no longer brings it back in the readers, the player or the immersive feed.
- The picture-in-picture window is titled "Katari Picture-in-Picture" and the episode, so window rules can tell it from the main window.
- A chapter read or marked as read on another device has its download deleted by your after-reading settings, as one read on this device does.
- The automatic background reaches the long strip's sides, taking the colours of the gaps between panels down each page, and fills the space around a two-page spread.
- A wide side sheet's content fills the sheet instead of a narrow column in its middle.

### 🐛 Fixed

- Your desktop's own notification settings for Katari now apply to its notifications.
- A wheel or touchpad swipe on the feed switcher opens the feed it turns to, instead of moving only the switcher.
- The manga and book readers no longer count reading time while their window is out of focus.
- Long strip pages meet without a line between them at any zoom.
- With the page slider at the side, the reader's toolbar fits its buttons instead of stretching across the page with the buttons at one end.
- A source's immersive view hides the side dock, and switching tabs while titles are selected no longer leaves the navigation hidden.

## [1.0.0-beta.8] - 2026-11-10

### ✨ Added

- Settings › Advanced has a WebView engine page that shows, downloads and removes Chromium.

### 🔄 Changed

- The AppImage no longer carries Chromium. The first source that needs WebView asks to download Chromium once, and a source that needed it before then says so in the Library and in a notification.
- A double-click switches full screen without pausing the video, in the player and in feed clips.

### 🧩 Improved

- In the subtitle editor, you drag subtitles by their lines or move them with the arrow keys, they snap to guides, and a position grid has a Recenter button.
- Pressing E, ? or S again closes the episode list, the shortcut list or the manga reader's area selection.
- The app's icon shows from launch until the window opens.
- WebView pages send the platform and browser hints that match their user agent, so sites ask less often to prove you're human.

### 🐛 Fixed

- Previous and Next over a video now dim while another episode opens.
- A stream with separate audio shows loading until its audio is in, instead of a still picture, and its subtitles no longer delay the start.
- WebView starts again after Chromium fails to start or stops, instead of staying unavailable until the app restarts.

## [1.0.0-beta.7] - 2026-11-09

### ✨ Added

- The immersive feed goes full screen with F or a bar button.
- Clips in the immersive feed play at the player's volume, which Shift+↑/↓ and a slider on the sound button change.
- The desktop's media controls and keys play and pause the shown clip in the immersive feed.

### 🔄 Changed

- The immersive feed no longer saves progress or adds to History.
- Space and K play or pause in the player without bringing up hidden controls.

### 🧩 Improved

- The immersive feed fills the window, its controls show and hide with the mouse as the player's do, a click plays or pauses a clip, and buttons step to the previous or next title.
- Tall media in the immersive feed has the title and its actions in a panel beside it.
- Long-strip chapters in the immersive feed read down a column that the wheel scrolls.
- The immersive feed shows a loading title's cover and name, loads the next two titles ahead, and offers Next title when media fails to load.
- Enter, D and S work the shown title's actions in the immersive feed, and clip timelines always show the time played.
- Sheets open at the side of the window you pressed and each has a close button, and short choices such as the profile switcher open beside their button.
- In large windows, side sheets lay out their rows in two columns.
- Extension filter pills open the filter, and the filter can search languages.
- The player's skip button stays readable over dark credits.

### 🐛 Fixed

- Tab in an open sheet, dialog or reader panel now reaches its controls.
- A video paused for several minutes no longer drops frames shortly after it resumes.
- Settings pages opened from another page in two-pane Settings now have a back button.
- Statistics lists no longer run under the side dock.
- The last card on a Settings page no longer touches the bottom of the window.

## [1.0.0-beta.6] - 2026-11-09

### ✨ Added

- History names the other device a title was last read on.

### 🔄 Changed

- Background sync runs every 30 minutes unless you pick another interval.

### 🧩 Improved

- Changes reach your other devices closely to real-time instead of after a pause of several seconds.
- Changes from other devices arrive within seconds while the app is open, even when its window is minimized or another window has focus.
- The sync status icon also shows on Updates, History and Statistics, and at the foot of the side dock on wide windows.

### ⚡️ Performance

- Sync no longer checks for changes every few seconds while the app is open with nothing to send, and each run reads less of the database.

### 🐛 Fixed

- An entry's cover in the merge sheet looks the same on every visit.
- Grid scrollbars, such as the library's with a Pinned shelf, no longer run past the end of their track.

## [1.0.0-beta.5] - 2026-11-09

### ✨ Added

- The manga reader recognises text on pages to select, copy, translate and read aloud, with keyboard shortcuts.
- Downloaded manga chapters can be translated in the background.
- Each device chooses what it syncs: history, statistics, covers, fonts and other data, settings by area, and which profiles.
- Syncing can be paused, run as often as you choose, and keep changes off metered networks.
- Settings rows show whether each setting syncs, and each Settings screen opens its sync choices.

### 🧩 Improved

- The sync status warns when synced changes wait for a Katari update.

### ⚡️ Performance

- The app starts faster.

### 🐛 Fixed

- Windows open at their final size and layout instead of resizing after they appear.
- Chapters a library update finds on one device now reach your other devices.
- A device's first library update no longer fills Updates with a title's old chapters.
- Opening the Sync page from a notification while it is already open no longer crashes the app.

## [1.0.0-beta.4] - 2026-11-08

### 🧩 Improved

- The sync link and invite code fields take a code typed or pasted in any form and show it in dashed groups of four.

### 🐛 Fixed

- Syncing no longer hides statistics a device recorded before another device started counting, and statistics hidden this way show again.
- The offer to go where another device got further shows the place on its own line, so its name no longer breaks halfway.
- Episodes whose audio comes as a separate track no longer play without sound for their first moments.

## [1.0.0-beta.3] - 2026-11-08

### ✨ Added

- Sync keeps your library, progress, history and settings the same on every device, through a sync server you run.
- The readers and the player offer to go where another device got further.
- Profile locks and protected settings ask for your computer's login password.
- Books can be read aloud through Speech Dispatcher.
- A touchpad pinch zooms and moves the video picture, and Ctrl with the arrow keys pans it.
- Advanced settings offer progressive image loading and a custom display profile for manga pages.
- The setup guide asks how you start, restores a backup inside the guide, and can link the device to sync.
- The library, the Extensions tab and backup restore offer to install the extensions your titles need.
- Intro and credits skip times also come from TheIntroDB.

### 🔄 Changed

- Every migration starts with everything to carry over selected, and only Delete downloads is remembered.
- The player shows the time and chapter in its button row, the skip button above the timeline, and the timeline's preview over the picture.
- Subtitles stay in place when the player's controls show or hide.
- The player's controls hide after a while when paused and as soon as the pointer leaves the window, and stay up only while the pointer rests on one of them.
- Scrolling over the player changes the volume by 1 instead of 5.

### 🧩 Improved

- Migrating a title moves its reading time to the title that replaces it.
- While another episode opens, the player's loading pill can cancel it.
- Opening a book, chapter or episode shows which step it is on.
- When the speech engine can't speak, the readers and the speech preview say why.
- On wide windows, the Comfortable list display shows its rows in columns.

### 🗑️ Removed

- Tracker support, along with the tracking data it kept.
- The native Wayland option. The app always runs through X11, on Wayland through Xwayland.
- Extensions built with Entry SDK 3.x no longer load.

### 🐛 Fixed

- The library's play button and Updates open the player instead of crashing.
- Closing the book reader records its time read.
- Switching the player in and out of full screen leaves its controls shown or hidden as they were.
- The library and other screens keep updating after a database error instead of freezing until a restart.
- Migrating a merged title with seasons to a source that lists every episode together carries each season's progress to its own episodes.
- A dub or server the source doesn't offer for an episode says so instead of playing the previous one again.
- The subtitle editor's preview shows the subtitles where they will appear.
- Reopening a book in a scrolling mode returns to the line at the top of the screen, not half a screen further.
- Covers that fade in are no longer slightly blurry.
- Settings keep the open page and its dialogs when the window switches between one and two panes.

## [1.0.0-beta.2] - 2026-11-06

### 🧩 Improved

- On wide windows, entry covers in the library, browse, history and statistics grow, so the window shows bigger covers rather than more small ones.
- On wide windows, the statistics reading calendar's days grow to fill its card instead of leaving empty space on the right.

### 🔄 Changed

- On wide windows, the statistics dashboard stays at two columns of cards, which widen to fill the width, so a section with two or three cards no longer leaves an empty column.

## [1.0.0-beta.1] - 2026-11-06

### 🔄 Changed

- On wide windows, screens hold their content in a centred frame. The title, tabs, list and main button share one edge, and a wider window adds columns or panes rather than longer rows.

### 🧩 Improved

- On wide windows, the sources and extensions lists wrap their rows into columns.
- On wide windows, global search and the statistics dashboard show more cards in columns, and the dashboard's headline figures sit in one line when there is room.

## [0.1.0-alpha.4] - 2026-11-05

### ✨ Added

- Books open in the desktop app's reader.

### 🐛 Fixed

- On X11 and Xwayland, a touchpad swipe turns one page in the manga reader instead of several.
- On X11 and Xwayland, a touchpad swipe moves one tab in the library and other tabbed screens instead of several.
- Page numbers in two-page spreads no longer jump on wide windows.

## [0.1.0-alpha.3] - 2026-11-05

### ✨ Added

- Manga chapters open in the app's reader.
- Right-clicking a page offers copying it, saving it and setting it as the cover.
- Manga show in the immersive feed, and series screens show page previews.

### 🔄 Changed

- The library's refresh button sits in the app bar and updates the category shown, and Update entire library is in the menu.

### 🧩 Improved

- Screens you can pull to refresh also have a refresh button.

### 🐛 Fixed

- Scrolling past the top of a list with the wheel no longer leaves the refresh indicator stuck.
- The immersive view no longer crashes when a refresh returns fewer titles.

## [0.1.0-alpha.2] - 2026-11-05

### ✨ Added

- Anime episodes play in the app through mpv.
- Episodes can keep playing in a picture-in-picture window.
- The desktop's media controls show the playing episode and can pause it, change episodes and raise the window.
- Manga chapters, episodes and books can be downloaded.

### 🐛 Fixed

- The app no longer crashes after a library update or another task that waits for a connection.
- The window opens at its saved size under window managers that frame it differently.
- Moving to another screen no longer takes the window out of full screen.
- Leaving full screen from a maximized window works.
- Chapter and episode rows no longer grow taller under the pointer.
- Links with characters such as `|` in them open in the browser.
- About labels pre-release builds as pre-releases instead of stable.

## [0.1.0-alpha.1] - 2026-11-03

### ✨ Added

- Mihon and Entry SDK extensions, Aniyomi extensions and LNReader plugins install from the same stores as on Android.
- The library, updates, history, upcoming, statistics, migration, profiles and backups work as on Android.
- Cloudflare checks and extension logins open in a built-in web view.
- The AppImage checks for new desktop releases and updates itself.

[Unreleased]: https://github.com/pa2x2/katari/compare/desktop-v1.15.0...HEAD
[1.15.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.15.0
[1.14.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.14.0
[1.13.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.13.0
[1.12.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.12.2
[1.12.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.12.1
[1.12.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.12.0
[1.11.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.11.1
[1.11.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.11.0
[1.10.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.10.0
[1.9.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.9.2
[1.9.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.9.1
[1.9.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.9.0
[1.8.3]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.8.3
[1.8.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.8.2
[1.8.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.8.1
[1.8.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.8.0
[1.7.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.7.0
[1.6.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.6.1
[1.6.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.6.0
[1.5.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.5.0
[1.4.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.4.0
[1.3.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.3.0
[1.2.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.2.0
[1.1.5]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.1.5
[1.1.4]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.1.4
[1.1.3]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.1.3
[1.1.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.1.2
[1.1.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.1.1
[1.1.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.1.0
[1.0.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.2
[1.0.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.1
[1.0.0]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0
[1.0.0-beta.13]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.13
[1.0.0-beta.12]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.12
[1.0.0-beta.11]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.11
[1.0.0-beta.10]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.10
[1.0.0-beta.9]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.9
[1.0.0-beta.8]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.8
[1.0.0-beta.7]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.7
[1.0.0-beta.6]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.6
[1.0.0-beta.5]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.5
[1.0.0-beta.4]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.4
[1.0.0-beta.3]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.3
[1.0.0-beta.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.2
[1.0.0-beta.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v1.0.0-beta.1
[0.1.0-alpha.4]: https://github.com/pa2x2/katari/releases/tag/desktop-v0.1.0-alpha.4
[0.1.0-alpha.3]: https://github.com/pa2x2/katari/releases/tag/desktop-v0.1.0-alpha.3
[0.1.0-alpha.2]: https://github.com/pa2x2/katari/releases/tag/desktop-v0.1.0-alpha.2
[0.1.0-alpha.1]: https://github.com/pa2x2/katari/releases/tag/desktop-v0.1.0-alpha.1
