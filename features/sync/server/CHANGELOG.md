# Sync Server Changelog

## [Unreleased]

### Added

- Files in *Local source* can be downloaded: one chapter, book or episode, the ones selected, or a whole title as a zip.
- The chapters, books or episodes of a title can be checked and changed before it is added to *Local source*.

### Changed

### Improved

- *Storage* on an account's page counts the titles in *Local source*, instead of every file that belongs to them.

### Removed

### Performance

### Fixed

- Covers and episode stills in *Local source* are shown whole and larger, instead of cut to a narrow strip.
- Opening your account from the Android app keeps you signed in on the web page, instead of asking for your password again.
- Signing in no longer ends in *Page expired* when the browser is already signed in.
- *Combine into one title* combines the titles found, instead of removing them all from the page.
- Names of chapters and books written in a `details.json` are kept when its title is added on the web page, instead of being replaced by their files' names.

## [1.7.0] - 2026-12-30

> Before updating: this version upgrades the database in /data so that 1.6.1 can no longer open it, and the copy it saves in /data/backups/ is the way back.

### Improved

- A new device gets all titles and their categories first, before chapters and history, with Android 3.18.0 and desktop 1.15.0 or later.

### Fixed

- Dialogs on the web page fit the screen of a phone, instead of running under the browser's bars with their buttons cut off.
- A file stays on the server for a day after nothing uses it, instead of up to an hour, so a restored title finds its cover again.
- Clean-up of backups kept on the server goes by when each arrived, so a device whose clock is wrong no longer loses its newest one.
- Changes made while a device's clock was ahead reach the other devices once it is right, with Android 3.18.0 and desktop 1.15.0 or later.

## [1.6.1] - 2026-12-29

### Added

- The details of a book on the *Local source* page have a reading mode, as a comic's do.
- The image tag `nightly` follows the newest version, including the nightlies that come out ahead of a release.

## [1.6.0] - 2026-12-27

### Added

- Files and folders dropped on the *Local source* page become several titles at once, after a list to check their names.
- *Look it up* fills in a title's details and pictures from Open Library for books, or from AniList for comics and anime.
- `KATARI_SYNC_LOOK_UP_TITLES` turns *Look it up* off when set to `false`, so the server asks neither site.
- A cover or background can be a picture people copy and paste, or a link to one, which the server downloads.
- People can select several titles to add them to a library, edit their details or delete them.
- The titles of *Local source* can be searched, filtered and sorted.

### Changed

- Changes to a title are kept as people make them, with *Undo*, instead of after *Save*.
- A new title made of one file opens straight away on devices, without a list of chapters.
- *Import from the server* is called *From the server's folder*.

### Improved

- Files keep going to the server while people move between the *Local source* pages, instead of stopping when they leave one.
- A book added as a single EPUB is named after the title written in it instead of its file.
- The *Activity* page names subtitle looks, video qualities and chapter filters instead of listing them under *other*.

### Fixed

- The setup code shows in the log on a machine without a network route.

## [1.5.0] - 2026-12-27

> Before updating: this version upgrades the database in /data so that 1.4.0 can no longer open it, and the copy it saves in /data/backups/ is the way back.

### Added

- Devices can keep the files of their *Local source* on the server.
- On the new *Local source* page, people add titles from a browser and edit their details, chapters and tracks.
- People choose on that page which devices have a title in their library, and can delete it from the server or from every device.
- Admins can import titles from a folder on the server's machine, mounted as `/import` or named by `KATARI_SYNC_IMPORT_DIR`.
- Admins can limit how much an account stores with *Limit storage*, and its progress keeps syncing once it is full.
- `KATARI_SYNC_MAX_FILE_BYTES` and `KATARI_SYNC_MAX_BACKUP_BYTES` accept `0` for no limit.

### Changed

- Android 3.16.0 and desktop 1.13.0 need this version, and older apps keep working with it.
- `KATARI_SYNC_MAX_FILE_BYTES` has no limit unless you set one, instead of 64 MiB.
- The server refuses files once its disk has less than 100 MB left, so that progress keeps syncing.

### Improved

- Files from Android 3.16.0 and desktop 1.13.0 arrive in parts of at most 8 MiB, so a proxy that accepts that much lets files of any size through.
- An upload cut off midway continues from where it stopped.
- The *Activity* page names local titles and chapter languages instead of listing them under *other*.

### Fixed

- A device's backup cut off midway no longer replaces its last whole one.

## [1.4.0] - 2026-12-16

### Added

- Devices can keep the upscaling models people add on the server.
- The account pages show how much storage upscaling models use, apart from covers, fonts and subtitles.

### Changed

- Android 3.13.0 and desktop 1.10.0 need this version, and older apps keep working with it.

### Improved

- The *Activity* page names upscaling models and each series' new chapter choices instead of listing them under *other*.

## [1.3.0] - 2026-12-11

### Added

- Devices can keep the subtitles they add to episodes on the server.
- The account pages show how much storage subtitles use, apart from covers and fonts.

### Changed

- Android 3.12.0 and desktop 1.9.0 need this version, and older apps keep working with it.

### Improved

- The *Activity* page names places in feeds, year recaps opened and added subtitles instead of listing them under *other*.

## [1.2.0] - 2026-12-01

> Before updating: this version upgrades the database in /data so that 1.1.2 can no longer open it, and the copy it saves in /data/backups/ is the way back.

### Added

- Devices can keep their backups on the server.
- *My account* lists the device backups to download, delete or upload.
- An *Activity* page for each account shows what its devices sent and received, hour by hour, for the last 30 days.
- The account pages show how much storage the account uses, split into library, covers and fonts.
- *My account* shows a code, also as a QR code, that connects a device to the account without a password.
- Adding an account ends on a page with what to hand over: the address, the username and a code for the first device.
- People can delete their own account on *My account*.
- Admins can remove a device from an account they manage.
- A password reset gives the person a code, and they choose their own password with it.
- Invites that are still waiting are listed with who they are for.
- An invite can be sent as a link.
- The web page tells admins when a newer server version is out, and the log says it once per version.
- The web page and the log name devices that were refused because their app version doesn't match the server.
- The log says what happened to accounts and devices, such as sign-ups, removals and refusals.

### Changed

- Android 3.9.0 and desktop 1.6.0 need this version, and older apps keep working with it.
- Disabling or removing an account, and removing a device, ask for confirmation in a dialog first.
- A removed device's last sync time stays on the account.
- Before each database upgrade the server saves a copy of the old database in `/data/backups/` and keeps the latest three.
- The image's health check fails when the server can't read its database.
- `reset-password` names the admin accounts when the username doesn't match one.

### Improved

- When the server can't start, for example because it can't write its data directory, the log says how to fix it.
- Forms show their rules up front and mark the field that is wrong.
- Sync times older than a week read as dates.
- Devices silent for a month are marked inactive.
- A wrong address or a failing page shows a page with a way back instead of a blank one.

### Performance

- Many uploads at once no longer stop the server answering other requests.
- Reading records no longer waits for other devices' writes.
- A push writes about half as much to disk.
- The hourly clean-up no longer reads every record of a large library.
- Space freed by deleting an account goes back to the disk.

## [1.1.2] - 2026-11-25

### 🔄 Changed

- `KATARI_SYNC_PULL_PAGE_SIZE` defaults to 2000 instead of 500, so a device downloading a library writes about half as much.

## [1.1.1] - 2026-11-12

> This version upgrades the database in `/data`, and 1.1.0 can't open it afterwards, so copy the volume before upgrading if you might go back.

### 🐛 Fixed

- A device downloading the account also gets what other devices delete while the download runs, so a deleted item no longer stays on the new device. A device in the middle of its download when you upgrade starts that download over.
- When the server refuses a device's edit because another device changed or deleted the item first, it sends back its own copy. An edit to something deleted elsewhere is then no longer refused on every sync.

## [1.1.0] - 2026-11-12

> This version upgrades the database in `/data`, and 1.0.x can't open it afterwards, so copy the volume before upgrading if you might go back.

### ✨ Added

- Devices on an account can send each other messages. The server keeps a message until its device fetches it or for up to 7 days, and at most 1,000 waiting per device, dropping the oldest.

## [1.0.1] - 2026-11-11

### 🔄 Changed

- The image runs on Java 25 instead of Java 21.

## [1.0.0] - 2026-11-08

### ✨ Added

- The first visit to the server's web page creates the admin account.
- Admins add accounts, invite people with one-time codes, reset passwords, and disable or delete accounts on the web page.
- All data lives in one volume at `/data`, and deleted records and unused files are cleaned up on their own.
- `reset-password` gives a locked-out admin a new password from inside the container.

[Unreleased]: https://github.com/pa2x2/katari/compare/sync-server-v1.7.0...HEAD
[1.7.0]: https://github.com/pa2x2/katari/releases/tag/sync-server-v1.7.0
[1.6.1]: https://github.com/pa2x2/katari/releases/tag/sync-server-v1.6.1
[1.6.0]: https://github.com/pa2x2/katari/releases/tag/sync-server-v1.6.0
[1.5.0]: https://github.com/pa2x2/katari/tree/sync-server-v1.5.0
[1.4.0]: https://github.com/pa2x2/katari/tree/sync-server-v1.4.0
[1.3.0]: https://github.com/pa2x2/katari/tree/sync-server-v1.3.0
[1.2.0]: https://github.com/pa2x2/katari/tree/sync-server-v1.2.0
[1.1.2]: https://github.com/pa2x2/katari/tree/sync-server-v1.1.2
[1.1.1]: https://github.com/pa2x2/katari/tree/sync-server-v1.1.1
[1.1.0]: https://github.com/pa2x2/katari/tree/sync-server-v1.1.0
[1.0.1]: https://github.com/pa2x2/katari/tree/sync-server-v1.0.1
[1.0.0]: https://github.com/pa2x2/katari/tree/sync-server-v1.0.0
