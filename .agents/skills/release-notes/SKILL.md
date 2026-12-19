---
name: release-notes
description: Generate Katari release notes for the Android app, the desktop app, the sync server and the extension SDK. Use when asked to run or prepare a Katari release changelog, for any of them.
---

The Android app, the desktop app and the sync server are versioned and released apart, from the same `main`: the Android
app from `versionName` in `app/build.gradle.kts` and `CHANGELOG.md`, tagged `v<version>`, the desktop app from `version`
in `desktop/build.gradle.kts` and `desktop/CHANGELOG.md`, tagged `desktop-v<version>`, and the sync server from
`version` in `features/sync/server/build.gradle.kts` and `features/sync/server/CHANGELOG.md`, tagged
`sync-server-v<version>`. A push to `main` drafts a release of each of them whose version has notes and no tag yet,
so one release can carry any of them. Publishing the server's draft builds its image, so when an app release needs that
server, the server's draft is published first and the app's once the image is up. This skill decides what the release covers, holds the rules every changelog follows and the SDK's
changelog, and hands each app's and the server's changelog to its own skill.

## Decide what the release covers

1. Read the configured versions and changelogs of both apps and the server. Each is in the release when the user names
   it, or, when they name none, when its configured version has no section in its changelog yet and its last tag
   doesn't hold it. Ask when it stays unclear which the user means.
2. For each one in the release, follow its skill: `.agents/skills/android-release-notes/SKILL.md`,
   `.agents/skills/desktop-release-notes/SKILL.md` and `.agents/skills/sync-server-release-notes/SKILL.md`. Each finds
   its own range of changes, since another one's last release may have moved `main` without releasing this one.
3. Review SDK changes as described below, whichever apps the release covers.

## Changelog writing rules

1. Verify final behavior in the relevant source and tests before claiming an outcome.
2. Build a shortlist of release-note candidates by outcome for the file's audience, not by commit.
   Combine related commits into one outcome and discard duplicate, superseded, reverted,
   or implementation-only work. A large commit range may legitimately produce only a few
   bullets.
   Pick each outcome's category heading from its final behavior. Omit follow-up fixes that
   merely complete, correct, or safeguard the expected behavior of a feature introduced in
   the same release range; they are not separate release-note outcomes.
3. SDK changelog must be more detailed in technical changes as it is aimed for developers.
4. Omit by default:
   - documentation, comments, translations, formatting, lint, and typo-only changes;
   - test additions, test fixes, fixtures, snapshots, and test infrastructure;
   - refactors, renames, code cleanup, dependency updates, build/CI/release plumbing,
     telemetry plumbing, and developer tooling;
   - internal APIs, database migrations, and implementation details with no verified effect on the audience;
   - intermediate fixes whose final released behavior is unchanged, and fixes for bugs
     introduced and corrected entirely within the same release range;
   - inherited Mihon changes, unless Katari adapts them in a way the audience needs to know.

5. Use a Keep a Changelog-compatible section named `[X.Y.Z]` with the current date for a
   numbered release, or an undated `[Unreleased]` section for pending changes. Use only the
   applicable category headings from this mapping:

   - `Added` - for new features.
   - `Changed` - for changes in existing functionality.
   - `Improved` - for enhancement in existing functionality.
   - `Removed` - for now removed features.
   - `Fixed` - for any bug fixes.
   - `Other` - for technical stuff.
   - `Performance` - for optimizations in existing functionality.

   Use this shape:

   ```markdown
   ## [X.Y.Z] - YYYY-MM-DD

   > Before updating: what someone must know or do first, as one line.

   ### Added

   - **Video player:** Plays at any speed from 0.25x to 4x.
   ```

   The apps' update sheet reads their release bodies from GitHub and relies on this shape: it merges the notes of every
   release since the installed one into one list per heading, groups lines by their area label, folds the `Fixed`
   list, and shows the quoted lines above the first heading as warnings. In the apps' changelogs a warning is plain
   text, without links or formatting, starting with "Before updating:", and only for something that would hurt someone
   who updates without reading it, such as data the update deletes or a server version it needs.

6. Write each line by these rules. Use the `unslop` skill on the result, except that the area label is the format, not
   decoration.
   - In the Android and desktop changelogs, a line starts with a bold area label: `- **Sync:** Disconnecting takes effect
     at once, even offline.` The label is one of the areas listed below, and lines with the same label sit together
     within a heading. When a change belongs to none of them, add a name the app shows for it (a tab, a screen, a
     settings page) to the list in this file, in the same change as the notes. The sync server's changelog has no
     labels.
   - One change per line. When a line holds two changes, give the second its own line if people notice it on its own,
     and leave it out if it only completes the first. A line is one sentence: how to use a feature, where its controls
     are and how old settings carry over belong on the website.
   - The verb comes early. Start with a short subject and its verb, and put who does it, when, and under what conditions
     after it. With the label, the subject is often the area itself and drops out:
     `**Comic reader:** Scrolling the long strip no longer stutters.`
   - Say what the reader sees, can do, or no longer runs into, not how the app does it. Leave the cause out unless the
     reader needs it to recognise the case.
   - Use words the app shows or that someone who never saw the code would use: not "tonal button", "content column",
     "segment", "native crash" or "decoded".
   - Put the names the app shows for screens, settings and buttons in italics, exactly as the app writes them:
     `**Sync:** *Keep mine* is no longer offered for a setting you changed after another device's change arrived.`
   - Every line is a full sentence, under Added and Removed too: `**Library:** Covers can be *Extra small*.`, not
     "Extra small cover size."
   - No catch-all lines such as "Various sync fixes" or "Statistics is easier to read": name each change, or leave it
     out when no one would notice it.
   - No filler: no "now" (the heading already says it is new), and no "plainly", "much" or "also" unless the line says
     what they compare with.
   - Keep the tone factual rather than promotional, and make each line understandable without commit or implementation
     context.

   Areas: Library, Updates, History, Browse, Feeds, Immersive view, Global search, Migration, Entry page,
   Merged entries, Downloads, Comic reader, Book reader, Video player, Viewer settings, Image enhancement,
   Video enhancement, Translation, Text-to-speech, Sync, Backups, Profiles, Statistics, Setup, Settings, Appearance,
   Notifications, App.

7. Preserve released entries and avoid repeating documented outcomes. Keep `[Unreleased]`
   first and numbered releases in descending version order. When preparing a release,
   move its applicable unreleased notes into the release section. If there are no new
   outcomes for a file, leave it unchanged and report that it was reviewed; do not create
   empty sections.
8. An app's changelog takes only what users of that app notice. Code both apps share reaches each changelog its users
   notice it in, checked against that app's own code path; a change to one app's own code never appears in the other's.
   The server's changelog takes only what the people running it notice; an app's sync screens and behaviour stay in
   that app's changelog, and a protocol change reaches each changelog whose audience notices it.

## Update sources/entry-source-api/CHANGELOG.md

1. Inspect SDK changes only under the modules `publishEntrySdkToMavenLocal` publishes (the task `jitpack.yml` runs),
   since the last SDK tag (`sdk-*`).
   - `sources/entry-source-api/`: extension source contracts, capabilities, filters, and media models.
   - `sources/book-api/`: shared BOOK content, publication, and document contracts.
   - `core/common/`: the published supporting library; consider only changes affecting
     extension consumers.
2. New SDK must already be tagged and released. Use its tag to determine a version.
3. Build an extension against the released tag the way a developer would, before writing its notes. In a throwaway
   project under `~/.cache`, never in the repository, copy the Gradle files and manifest from the Project setup page,
   `website/src/pages/developers/project.astro`, filling in the plugin versions it reads from `gradle/libs.versions.toml`
   and the new tag as the SDK. Use the Gradle wrapper and JDK the page names, add one `EntrySourceFactory` returning no
   sources, and run `./gradlew assembleRelease --console=plain --warning-mode=all`. Release, not debug: the release
   build's lint resolves every runtime dependency the SDK's published metadata names, which a debug build never does.
   - The build must pass without warnings. `Could not resolve` means the SDK names a dependency only Katari's own build
     can download, such as one from the GitHub-release repositories in `settings.gradle.kts`. `incompatible version of
     Kotlin` means the SDK is built with a newer Kotlin than the page's build uses. Either one is fixed in Katari, by a
     patch release of the SDK or a corrected page, before the notes are written.
   - When this release changes the build an extension needs (the Android Gradle Plugin, Kotlin, Gradle or JDK version
     the page names), also build the newest tag of every older SDK release Katari still loads with the same files, since
     their developers move to that build too. One that fails needs a patch release as well. Say the new requirement
     under the version's `Changed` heading, with the versions.
4. Update `sources/entry-source-api/CHANGELOG.md` for that SDK version.
5. When Katari stops loading extensions built with the previous SDK, or extensions built with this one can't load in
   the previous Katari, the release needs an upgrade guide on the website. Hand that to the `website-update` skill, and
   put one quoted line under the version's heading that links the guide by its full address on the site:

   > From SDK 2.x, [Upgrade to SDK 3.0](https://katari.kvit.cc/developers/upgrade/3.0/) walks through the changes.

## Update the website

After the changelogs are written, run the `website-update` skill and give it the outcomes added to each app's changelog
and the SDK's as the list to check; the server's notes are not part of the website yet. Report its result together with the changelog changes.

## Guidance

- Derive release-note content exclusively from the checked-out branch's changes since each changelog's last release
  tag. The configured versions' tags are future release identifiers for changelog links, not comparison endpoints.
- Create a temporary file to track your findings and take notes during exploration.
