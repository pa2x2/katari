# Releasing Katari

Work is merged into `upcoming`. Merging `upcoming` into `main` releases what is ready: the *Release* workflow builds each app
whose version is new and has notes, and drafts a GitHub release for it. Nobody is offered a draft until you publish it.

A bug that can't wait for the next such merge gets [a hotfix](#a-hotfix), built from the last release instead of `upcoming`.

Every night, [a nightly](#nightlies) gives what is on `upcoming` to those who picked the *Nightly* update channel.

The Android app, the desktop app and the sync server have versions of their own, and one merge can release any of them:

| | Version | Changelog | Tag |
|---|---|---|---|
| Android app | `versionName` in `app/build.gradle.kts`, a stable `X.Y.Z` | `CHANGELOG.md` | `v<version>` |
| Desktop app | `version` in `desktop/build.gradle.kts` | `desktop/CHANGELOG.md` | `desktop-v<version>` |
| Sync server | `version` in `features/sync/server/build.gradle.kts` | `features/sync/server/CHANGELOG.md` | `sync-server-v<version>` |

## A stable release

1. **Merge the baseline profiles**, if the pull request *baseline profiles: regenerate from upcoming* is open. They tell Android
   which code to compile ahead, and a release built with old ones starts slower. Then `git pull` on `upcoming`.
2. **Raise the versions and prepare the notes** on `upcoming`, for each of the three you want to release. A version's last number
   goes up when the release only fixes things, the middle one otherwise. Leave `versionCode` as it is: the workflow counts the
   commits and builds the apps with that number. Most lines are already under `## [Unreleased]`, since each change brings its own.
   - With an agent: ask it to prepare the release. It asks which of the three to release and as which version, going by the
     lines that wait, and raises those versions. Then it checks the lines against every commit, writes the highlights,
     updates the website and completes the translations.
   - By hand: raise the versions, compare the lines with `git log --no-merges v<last stable version>..HEAD`, drop fixes of
     what only nightlies had, then turn `## [Unreleased]` into the version's section as
     [the release-notes skill](.agents/skills/release-notes/SKILL.md#the-versions-section) shows. A version without a section
     in its changelog isn't released. Last, `./gradlew checkTranslationsComplete` lists the texts to translate or to compare with
     their changed English, and `npm run build && npm run translations -- --check` in `website/` does so for the site.
     [The translations skill](.agents/skills/translations/SKILL.md#before-a-release) says how.
3. **Push, and wait for the checks** of the newest commit on `upcoming`: *Actions › Checks* on GitHub. `main` has none of its
   own. Once a changelog has the new version, they fail until every text is translated.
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

## A hotfix

A hotfix is the next patch version of the newest stable release, without anything else `upcoming` has gained since. It can't
change a database migration, a synced record or the sync protocol, because `upcoming` may already use the next number of these
for something else. A fix that needs to is a stable release.

With an agent: ask it for a hotfix of the bug. It prepares the branch and starts the release, and you try the draft and publish.

1. **Create the branch** from the newest release, named `hotfix/` and the tag it will get:

   ```shell
   git switch -c hotfix/v3.17.1 v3.17.0
   ```

   Commit the fix, or take it over with `git cherry-pick <commit>` when `upcoming` has it already. Raise the version's last number,
   and add the version's section to the changelog, between `## [Unreleased]` and the release before.

   One branch can release both apps when the bug is in both: raise both versions, and name the branch after either tag. It must
   contain the newest release of each.
2. **Push it, and wait for the checks**, which all run for a hotfix: *Actions › Checks*.

   ```shell
   git push -u origin hotfix/v3.17.1
   ```

3. **Start the release:** *Actions › Release › Run workflow*, with `main` picked as the branch and the tag `v3.17.1` as the
   hotfix. GitHub suggests `upcoming`, where the run is skipped. Or from a terminal:

   ```shell
   gh workflow run release.yml --ref main -f hotfix=v3.17.1
   ```

   The run stops with the reason when something above is missing.
4. **Try the draft.** If it still has a bug, commit to the branch and repeat steps 2 and 3. The new build replaces the draft.
5. **Merge into `main`**, once the draft is no longer called "(incomplete)":

   ```shell
   git switch main
   git pull
   git merge --no-ff hotfix/v3.17.1
   git push
   ```

   This starts *Release* again, which finds nothing left to release. The sync server's image is only built from a commit on `main`.
6. **Publish the draft** as for [a stable release](#a-stable-release). Check first that it is still the build you tried, since
   anyone with write access can change a draft. Both commands show the same commit:

   ```shell
   gh release view v3.17.1 --json targetCommitish --jq .targetCommitish
   git rev-parse hotfix/v3.17.1
   ```

7. **Bring it to `upcoming`, and delete the branch**, the last also with the bin on GitHub's *Branches* page:

   ```shell
   git switch upcoming
   git pull
   git merge main
   git push
   git branch -d hotfix/v3.17.1
   git push origin --delete hotfix/v3.17.1
   ```

   If `upcoming` already has a higher version, the merge stops at that line. Keep the higher one.

## Nightlies

Every night after 01:37 UTC, the *Nightly* workflow takes the newest commit of `upcoming` that passed its *Checks* and
publishes it as a GitHub pre-release of the Android app, the desktop app and the sync server. It builds and signs them as a
stable release is, runs the apps' checks on that commit, and publishes nothing unless all of it worked.

- **Version:** the minor version after the one on `main`, then the version code: `v3.17.0-nightly.20100`. Leave the versions
  in the build files alone.
- **Notes:** the lines under `## [Unreleased]` that the nightly before didn't have. A fix of what only nightlies had gets no
  line, since the next stable release takes these lines too. The notes link the commits, which show it.
- **No nightly** comes out of a product without anything new. For the apps, the website, documentation, tests, tools and
  workflows don't count. For the server, only its own code does.
- **Who gets it:** apps on the *Nightly* channel offer it, phones are notified, and the server's image is also tagged
  `nightly`.
- **Screenshots:** once an Android nightly is out, the *Showcase* workflow checks that every scene on it can still be captured.
  It proposes no screenshots. When it fails, the issue *The showcase fails on nightlies* says where, and it closes itself once a
  night passes. After a fix that only changes the scenes, check them yourself, since that makes no nightly:
  `gh workflow run showcase.yml --ref upcoming -f propose=false`.
- **Cleaning up:** the newest five of each product stay. Older ones are deleted with their tags.

| To | On GitHub | From a terminal |
|---|---|---|
| Make one now | *Actions › Nightly › Run workflow*, on `upcoming` | `gh workflow run nightly.yml` |
| Pause them | *Actions › Nightly › ⋯ › Disable workflow* | `gh workflow disable nightly.yml` |
| Go on | *Enable workflow* in the same place | `gh workflow enable nightly.yml` |

- **A night failed.** Nobody was offered anything, unless it had begun to publish. If the code is at fault, fix it on
  `upcoming`, and the next night takes it. Otherwise use *Re-run failed jobs*, which leaves out what is already published.
- **A nightly has a bad bug.** Push the fix to `upcoming`, wait for its checks, and make a nightly. To keep others from
  getting the bad one meanwhile, delete it with its tag. Whoever has it keeps it until the next one:

  ```shell
  gh release delete v3.17.0-nightly.20100 --cleanup-tag
  ```

  The next nightly needs a new commit on `upcoming`, since GitHub never takes the same version twice.
- **A migration came out in a nightly.** From then on it can't change, as if it were in a stable release. *Checks* refuses it.

## When something goes wrong

- **The run failed.** Start it again with *Re-run failed jobs*. If the code is at fault, fix it on `upcoming` and merge again. A
  draft called "(incomplete)" is filled by the next run.
- **The run stops because a commit "doesn't contain" the newest release.** A hotfix was published and never merged into `main`.
  Merge its tag into `main` and push.
- **The run stops because the commit "doesn't contain" the newest nightly.** People on *Nightly* would lose what only the
  nightly has. Merge `upcoming` into `main`, all of it.
- **A draft has a bug.** Delete the draft first, with the bin on the Releases page or `gh release delete <tag>`: a finished draft
  counts as released, so the next run would skip that version. Then fix the bug on `upcoming` and merge again.
- **A published release has a bug.** Its files can't be replaced, and its tag can't be used again even after deleting it. Release
  the next patch version, as [a hotfix](#a-hotfix) when `upcoming` isn't ready.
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
