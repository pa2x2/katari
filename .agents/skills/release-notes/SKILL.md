---
name: release-notes
description: Generate Katari release notes for the Android app, the desktop app, the sync server and the extension SDK. Use when asked to run or prepare a Katari release changelog, for any of them.
---

The Android app, the desktop app and the sync server are versioned and released apart, from the same `main`:

| | Version | Changelog | Tag |
|---|---|---|---|
| Android app | `versionName` in `app/build.gradle.kts`, a stable `X.Y.Z` | `CHANGELOG.md` | `v<version>` |
| Desktop app | `version` in `desktop/build.gradle.kts` | `desktop/CHANGELOG.md` | `desktop-v<version>` |
| Sync server | `version` in `features/sync/server/build.gradle.kts` | `features/sync/server/CHANGELOG.md` | `sync-server-v<version>` |

The desktop app's and the server's version may carry a pre-release suffix such as `2.0.0-beta.1`. Stop when a configured
version is missing or has another form.

A push to `main` drafts a GitHub release of each one whose version has notes and no tag yet, with those notes as its
body. Publishing the server's draft builds its image, so when an app release needs that server, the server's draft is
published first and the app's once the image is up.

The extension SDK is tagged on its own (`sdk-<version>`) and has its own steps in [sdk.md](sdk.md).

## Steps

1. Decide what the release covers. Read the three configured versions and changelogs. Each is in the release when the
   user names it, or, when they name none, when its configured version has no section in its changelog yet and its last
   tag doesn't hold it. Ask when it stays unclear which the user means.
2. For each one covered, find its own range of changes, since another one's last release may have moved `main` without
   releasing this one. Its last release is its highest tag (`git tag --list '<prefix>*' --sort=-v:refname`, with the
   prefix `v`, `desktop-v` or `sync-server-v`). Inspect `git log <tag>..HEAD` and `git diff <tag>...HEAD`. The configured
   version's tag doesn't exist yet: it is for the changelog's links, not for comparing.
3. Trace the changes to outcomes its audience notices. Keep a temporary file that lists every commit of the ranges
   (`git log --no-merges`) once, each marked as an outcome, as part of another commit's outcome, or as left out with the
   reason. A commit title is a lead, not proof: a commit can hold more outcomes than its title names. What to read:
   - Android app: the `app` module, Android source sets, and shared code as the Android app runs it.
   - Desktop app: the `desktop` module, desktop source sets, and shared code as the desktop app runs it.
   - Sync server: read [sync-server.md](sync-server.md) first.

   When the diff is too large to read whole, split the commits by area, not by date, so that a feature and its follow-ups
   stay together, and trace one area at a time, with a subagent for each where they are available. Then go over all the
   outcomes together yourself: merge those that describe one change, and check at the last tag that what a fix or an
   improvement touches was already there.
4. Check that nothing is missing. Every commit has its mark, and every string added, changed or removed since the last
   tag (`git diff <tag>...HEAD -- 'core/i18n/src/*/moko-resources/base/*.xml'`) belongs to an outcome or to something
   left out for a reason.
5. Write each changelog by the rules below, then its highlights.
6. Review SDK changes as [sdk.md](sdk.md) describes, whatever the release covers.
7. Run the `website-update` skill with the outcomes added to every changelog, the server's and the SDK's included, as
   the list to check. Report its result together with the changelog changes, and name the outcomes people would notice
   that you left out, each with the reason.

## What goes in

- Verify final behaviour in the source and tests before claiming an outcome.
- List outcomes for the file's audience, not commits. Combine related commits into one outcome, and drop duplicate,
  superseded and reverted work. A large range may give only a few lines.
- Leave out follow-up fixes that complete or correct a feature introduced in the same range, and bugs both introduced
  and fixed within it.
- A feature new in the range gets a line for what it does. Its options, settings and smaller screens get lines of their
  own only when someone would look for them without knowing the feature. Another way to get the feature, such as a server
  instead of the device, is such a line.
- Leave out by default:
  - documentation, comments, translations, formatting, lint and typos;
  - tests and test infrastructure;
  - refactors, renames, dependency updates, build, CI, release and telemetry plumbing, and developer tooling;
  - internal APIs, database migrations and other implementation details the audience doesn't notice.
- Code both apps share reaches each app's changelog only where that app's users notice it, checked against that app's own
  code path. A change to one app's own code never appears in the other's.
- The server's changelog takes only what the people running it notice; an app's sync screens and behaviour stay in that
  app's changelog. A protocol change reaches each changelog whose audience notices it.
- When a file has no new outcomes, leave it unchanged and report that it was reviewed.

## Format

```markdown
## [X.Y.Z] - YYYY-MM-DD

> Before updating: what someone must know or do first, as one line.

### Highlights

- **Video player:** What people gain in this area, in one sentence.

### Added

- **Video player:** Plays at any speed from 0.25x to 4x.
```

The section carries the current date. Use only the headings that apply, in this order, without emoji:

- `Highlights`: see below.
- `Added`: something people couldn't do before.
- `Changed`: something works differently from what people are used to.
- `Improved`: the same thing works better, with nothing to relearn.
- `Removed`: something is gone.
- `Performance`: the same thing is faster or lighter.
- `Fixed`: something that was broken works.

Keep released sections as they are, and numbered releases in descending order. In the links at the end of the file, point
`[Unreleased]` at the comparison of the new tag with `HEAD`, and add the version's link to its release,
`https://github.com/pa2x2/katari/releases/tag/<tag>`.

The apps' update sheet reads the release bodies from GitHub and relies on this shape: it merges the notes of every
release since the installed one into one list per heading, with `Highlights` first, names each area once above its lines,
and shows the quoted lines above the first heading as warnings. The website reads only headings, quoted lines above the first
one, and `- ` lines.

A warning in an app's changelog is plain text, without links or formatting, starting with "Before updating:", and only for
something that would hurt someone who updates without reading it, such as data the update deletes or a server version
it needs.

## Highlights

Only the two apps' changelogs have highlights, and only in a major or minor version, whose patch number is 0. A patch
version, the server and the SDK never do.

- Write them last, from the finished notes, as the first heading of the section, below any warning.
- One to three lines, the most important first, one per area. Pick what someone would update for, not the longest list.
- Each sums up what a person gains in that area. The lines it draws on stay under their own headings, and a highlight
  never copies one of them.
- They follow the rules for lines below, except that one highlight may take in several changes.

For example, 3.13.0's six lines on enhancement come down to two:

```markdown
### Highlights

- **Image enhancement:** Comic pages can be upscaled on your device, as you read or in the background.
- **Video enhancement:** *Anime4K* upscales anime as it plays in mpv.
```

## Lines

- In the apps' changelogs, a line starts with a bold area label: `- **Sync:** Disconnecting takes effect at once, even
  offline.` The label is one of the areas below, and lines with the same label sit together within a heading. When a
  change belongs to none of them, add a name the app shows for it (a tab, a screen, a settings page) to the list in this
  file, in the same change as the notes. The server's and the SDK's changelogs have no labels.
- One change per line, and one sentence per line. Give a second change its own line if people notice it on its own, and
  leave it out if it only completes the first. How to use a feature, where its controls are and how old settings carry
  over belong on the website.
- The verb comes early. Start with a short subject and its verb, and put who does it, when, and under what conditions
  after it. With the label, the subject is often the area itself and drops out:
  `**Comic reader:** Scrolling the long strip no longer stutters.`
- Say what the reader sees, can do, or no longer runs into, not how the app does it. Leave the cause out unless the
  reader needs it to recognise the case.
- Use words the app shows or that someone who never saw the code would use: not "tonal button", "content column",
  "segment", "native crash" or "decoded".
- Put the names the app shows for screens, settings and buttons in italics, exactly as the app writes them:
  `**Sync:** *Keep mine* is no longer offered for a setting you changed after another device's change arrived.`
- Every line is a full sentence, under `Added` and `Removed` too: `**Library:** Covers can be *Extra small*.`, not
  "Extra small cover size."
- No catch-all lines such as "Various sync fixes" or "Statistics is easier to read": name each change, or leave it out
  when no one would notice it.
- No filler: no "now" (the heading already says it is new), and no "plainly", "much" or "also" unless the line says what
  they compare with.
- Keep the tone factual rather than promotional, and make each line understandable without the commit or the code.

Areas: Library, Updates, History, Browse, Feeds, Immersive view, Global search, Migration, Entry page, Merged entries,
Downloads, Comic reader, Book reader, Comic & Book readers (a change both have alike), Video player, Viewer settings,
Image enhancement, Video enhancement, Translation, Text-to-speech, Sync, Backups, Profiles, Statistics, More, Setup,
Settings, Appearance, Notifications, App.

Before finishing, run the `unslop` skill on the new lines, keeping the area labels: they are the format, not decoration.
Then read each app's new lines for the other platform's words. The desktop notes never name an Android version, a tap or
Wi-Fi, and the Android notes never name a click or a Linux desktop, unless the feature itself is about that.
