# Releasing Katari

Work is merged into `upcoming`. Merging `upcoming` into `main` releases what is ready: the *Release* workflow builds each app
whose version is new and has notes, and drafts a GitHub release for it. Nobody is offered a draft until you publish it.

The Android app, the desktop app and the sync server have versions of their own, and one merge can release any of them:

| | Version | Changelog | Tag |
|---|---|---|---|
| Android app | `versionName` in `app/build.gradle.kts`, a stable `X.Y.Z` | `CHANGELOG.md` | `v<version>` |
| Desktop app | `version` in `desktop/build.gradle.kts` | `desktop/CHANGELOG.md` | `desktop-v<version>` |
| Sync server | `version` in `features/sync/server/build.gradle.kts` | `features/sync/server/CHANGELOG.md` | `sync-server-v<version>` |

## A stable release

1. **Raise the versions** on `upcoming`, for each of the three that has changes: the last number when it only fixes things, the
   middle one otherwise. For Android, raise `versionCode` by one too, or the app refuses the update.
2. **Prepare the notes.** Most lines are already under `## [Unreleased]`, since each change brings its own.
   - With an agent: ask it to prepare the release. It checks the lines against every commit, writes the highlights and updates
     the website.
   - By hand: compare the lines with `git log --no-merges v<last version>..HEAD`, then turn `## [Unreleased]` into the version's
     section as [the release-notes skill](.agents/skills/release-notes/SKILL.md#the-versions-section) shows. A version without a
     section in its changelog isn't released.
3. **Push, and wait for the checks** of the newest commit on `upcoming`: *Actions › Checks* on GitHub. `main` has none of its
   own.
4. **Merge into `main`:**

   ```shell
   git switch main
   git pull
   git merge --no-ff upcoming
   git push
   ```

   *Actions › Release* shows the run. Both apps take about half an hour. Another push to `main` meanwhile cancels the run and
   starts over.
5. **Try the drafts** on the [Releases](https://github.com/pa2x2/katari/releases) page, installed over the version you use.
6. **Publish** each draft: *Edit*, then *Publish release*. For the desktop app and the sync server, untick *Set as the latest
   release* first, so GitHub keeps showing the Android app there. When an app needs the new sync server, publish the server first
   and wait until *Actions › Sync server image* is done. From a terminal:

   ```shell
   gh release edit v<version> --tag v<version> --draft=false
   gh release edit desktop-v<version> --tag desktop-v<version> --draft=false --latest=false
   gh release edit sync-server-v<version> --tag sync-server-v<version> --draft=false --latest=false
   ```

Publishing starts the rest by itself:

| Published | What follows |
|---|---|
| Android app | Installed apps offer the update and phones are notified, the website is deployed, screenshots are taken again |
| Desktop app | Installed apps offer the update, the website is deployed, screenshots are taken again |
| Sync server | The image is built and pushed, then the website is deployed |

Screenshots that changed arrive as a pull request against `assets`; merging it deploys the website once more.

## When something goes wrong

- **The run failed.** Start it again with *Re-run failed jobs*. If the code is at fault, fix it on `upcoming` and merge again. A
  draft called "(incomplete)" is filled by the next run.
- **A draft has a bug.** Delete the draft first, with the bin on the Releases page or `gh release delete <tag>`: a finished draft
  counts as released, so the next run would skip that version. Then fix the bug on `upcoming` and merge again.
- **A published release has a bug.** Its files can't be replaced, and its tag can't be used again even after deleting it. Release
  the next patch version.
- **Published notes are wrong.** Edit them on the Releases page, and the same words in the changelog.

## The extension SDK

The SDK isn't part of the above. Pushing a tag `sdk-<version>` releases it: JitPack builds the tag, and *Actions › Warm SDK
Release* waits until its files can be downloaded.

1. For a new minor or major version, add it to the Katari extensions in `app/extension-compatibility.json`, or the app won't
   load what is built with it. `./gradlew spotlessApply` copies it into the README.
2. Commit the release's ABI baselines, as [their README](sources/entry-source-api/abi/README.md#for-a-new-release) describes. They
   show later whether Katari still runs what was built with it.
3. Push the tag.
4. Give the lines under `## [Unreleased]` in `sources/entry-source-api/CHANGELOG.md` the version, as
   [sdk.md](.agents/skills/release-notes/sdk.md) describes. This comes after the tag, because an extension is built against the
   published SDK first.
