---
name: release-notes
description: Write Katari's changelogs for the Android app, the desktop app, the sync server and the extension SDK, and set the versions of a release. Use when a finished change may deserve a changelog line, and when asked to run or prepare a Katari release or its notes, for any of them.
---

**Adding the lines of a change:** read [lines.md](lines.md) and nothing else here.

**Preparing a release:** the rest of this file. [RELEASING.md](../../../RELEASING.md) says where each version, changelog and
tag is and what happens after the notes; [lines.md](lines.md) says what gets a line and how it is written. The extension SDK is
tagged on its own and has its own steps in [sdk.md](sdk.md).

The lines are mostly there, written with each change under `## [Unreleased]`. A release asks which versions to
make of them, checks them against what changed, tidies them and gives them their version.

## Steps

1. Ask which versions to release, before checking anything else:
   - Run `git fetch --tags origin`, since publishing a release makes its tag on GitHub. Then read the four changelogs'
     `## [Unreleased]` and the Android app's, the desktop app's and the server's last release, as step 2 finds it.
   - Ask one question for each of these three with lines under `## [Unreleased]`, all in one dialog where a question tool is
     available. The choices are the next version its lines call for, first and marked as recommended, the other of the next
     patch and minor version, and not releasing it. RELEASING.md says which number goes up. After a pre-release such as
     `2.0.0-beta.1`, the choices are the next pre-release and the version without its suffix. A new major version is the
     user's own idea, never a recommendation.
   - Someone who sees only the question has to be able to answer it: give the last release, how many lines wait under each
     heading, and the lines that decide the number. When one product's line needs what another has not released yet, such as
     an app's line that needs a newer server, say so in both questions.
   - Leave out what the user has already said. A product or a version they named is chosen, whatever its lines call for.
   - Say which of the three have no lines. When the SDK has some, say that too: its tag is its version and comes first, as
     [sdk.md](sdk.md) describes, so it isn't one of the questions.
   - A version in a build file that has no tag yet was raised for this release: recommend it. When its changelog has a section
     for it as well, that release is prepared but not published: ask whether the waiting lines join that section or wait for
     the next version.

   Wait for the answers. What isn't released keeps its version and its `## [Unreleased]` as they are.
2. For each one chosen, find its own range of changes, since another one's last release may have moved `main` without
   releasing this one. Its last release is its highest tag that isn't a nightly's
   (`git tag --list '<prefix>*' --sort=-v:refname | grep -v -- -nightly. | head -n 1`, with the prefix `v`, `desktop-v` or
   `sync-server-v`). Compared with a nightly, which Git sorts above it, a fix of what only nightlies had would look like a
   fix people need to hear of, and everything before that nightly would be missed. Inspect `git log <tag>..HEAD`
   and `git diff <tag>...HEAD`. The chosen version's tag doesn't exist yet: it is for the changelog's links, not for
   comparing.
3. Check the lines against the changes. Keep a temporary file that lists every commit of the ranges
   (`git log --no-merges`) once, each marked with the line it belongs to, or as left out with the reason. A commit title is a
   lead, not proof: a commit can hold more outcomes than its title names. What to read:
   - Android app: the `app` module, Android source sets, and shared code as the Android app runs it.
   - Desktop app: the `desktop` module, desktop source sets, and shared code as the desktop app runs it.
   - Sync server: read [sync-server.md](sync-server.md) first.

   When the diff is too large to read whole, split the commits by area, not by date, so that a feature and its follow-ups
   stay together, and check one area at a time, with a subagent for each where they are available. Then go over all the
   lines together yourself.
4. Correct what the check finds:
   - Drop the lines that don't pass [What gets a line](lines.md#what-gets-a-line), whoever wrote them, and join those of one
     kind. Read each section whole, as someone deciding whether to update does: each branch saw only its own line, and only
     here do they show as too many.
   - Add a line for an outcome that has none only when it passes the same test. Most of what was left out stays out.
   - Verify final behaviour in the source and tests before keeping a claim. Changes made after a line was written may have
     altered it, or taken it back.
   - Look for the same change told twice. Two branches that changed the same line leave both versions, since Git keeps the
     lines of both.
   - Check at the last release's tag that what a fix or an improvement touches was already there, and drop it when it
     wasn't, even when a nightly had it.
   - Read the strings added, changed or removed since that tag
     (`git diff <tag>...HEAD -- 'core/i18n/src/*/moko-resources/base/*.xml'`) for a feature the commit titles hid. A string
     is no reason for a line by itself.

   When the corrected lines call for another number than the chosen version has, such as a new feature in a patch version, ask
   again before going on, unless the user chose that number against the recommendation.
5. Set each chosen version: write it into the build file RELEASING.md names, leaving `versionCode` alone, and give the
   changelog's section the same version, as below. Then write the highlights.
6. Review SDK changes as [sdk.md](sdk.md) describes, whatever the release covers.
7. Run the `website-update` skill with every line of the new sections, the server's and the SDK's included, and the
   outcomes left out that someone could notice, as the list to check: a page can be wrong about something too small for
   a line. Report its result together with the versions set and the changelog changes: the lines added, changed and
   dropped, and the outcomes people would notice that you left out, each with the reason.
8. Complete the website's translations as the `translations` skill describes under *Before a release*, last, since the steps before can
   still change texts. *Checks* fails on `upcoming` until they are complete.

When a changelog has nothing under `## [Unreleased]` after step 4, leave it and its version unchanged and report that it was
reviewed.

## The version's section

```markdown
## [Unreleased]

### Added

### Changed

### Improved

### Removed

### Performance

### Fixed

## [X.Y.Z] - YYYY-MM-DD

> Before updating: what someone must know or do first, as one line.

### Highlights

- **Video player:** What people gain in this area, in one sentence.

### Added

- **Video player:** Plays at any speed from 0.25x to 4x.
```

Rename `## [Unreleased]` to the version with the current date, drop the headings without lines, and put an empty
`## [Unreleased]` with all its headings above it. Within a heading, lines with the same label sit together. Keep released
sections as they are, and numbered releases in descending order. In the links at the end of the file, point `[Unreleased]` at
the comparison of the new tag with `HEAD`, and add the version's link to its release,
`https://github.com/pa2x2/katari/releases/tag/<tag>`.

The apps' update sheet reads the release bodies from GitHub and relies on this shape: it merges the notes of every
release since the installed one into one list per heading, with `Highlights` first, names each area once above its lines,
and shows the quoted lines above the first heading as warnings. The website reads only headings, quoted lines above the first
one, and `- ` lines, and skips `## [Unreleased]`.

## Highlights

Only the two apps' changelogs have highlights, and only in a major or minor version, whose patch number is 0. A patch
version, the server and the SDK never do.

- Write them last, from the finished notes, as the first heading of the section, below any warning.
- One to three lines, the most important first, one per area. Pick what someone would update for, not the longest list.
- Each sums up what a person gains in that area. The lines it draws on stay under their own headings, and a highlight
  never copies one of them.
- They follow the rules for lines, except that one highlight may take in several changes.

For example, 3.13.0's six lines on enhancement come down to two:

```markdown
### Highlights

- **Image enhancement:** Comic pages can be upscaled on your device, as you read or in the background.
- **Video enhancement:** *Anime4K* upscales anime as it plays in mpv.
```

Before finishing, run the `unslop` skill on the lines of the new section, keeping the area labels: they are the format, not
decoration. Then read each app's lines for the other platform's words.
