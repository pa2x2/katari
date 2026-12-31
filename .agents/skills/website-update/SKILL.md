---
name: website-update
description: Bring the Katari website's pages up to date with app and extension SDK changes. Use when asked to update or review the website after a release or a merged change, or when the release-notes skill hands off to it.
---

This skill finds what a release or change made wrong or missing. How to write, shape and place it is in the
`website-pages` skill: load it before editing a page.

## What already updates itself

Leave these alone; they follow the release without edits here:

- The Download page links each app's and the server's newest GitHub release, and the SDK changelog page renders
  `sources/entry-source-api/CHANGELOG.md`, when the site builds.
- `showcase.yml` recaptures every still and clip from a published release and proposes the changed ones against the
  `assets` branch. Never edit `website/src/captures` by hand.
- `website-release.yml` redeploys the site when an app release is published, and `sync-server-image.yml` does once a
  published server release's image is pushed.

What drifts is the prose: the home page and the pages under `website/src/pages`, which name the app's labels and
describe what it does.

## Collect the changes

1. When the release-notes skill hands off, take every line of the sections it gave a version, in the apps', the sync
   server's and the SDK's changelogs, and the outcomes it left out of them, as the list to check. Otherwise take the
   lines under `## [Unreleased]` in the four changelogs, and go through `git log main..HEAD` for outcomes a user,
   someone running the sync server or an extension developer would notice that have none.
2. Inspect `git diff main...HEAD -- core/i18n/src/commonMain/moko-resources/base/strings.xml`. Every changed or removed
   string is a label the site may still quote.
3. Create a temporary file to track each outcome and its verdict.

## Find stale pages

1. Search `website/src` for every changed or removed label's old text, and for the screens, settings and behaviour each
   changed or removed outcome touches. App outcomes map to the home page and `docs/`; changes to the modules
   published by `jitpack.yml` map to `developers/`.
2. Check each match against the current source: labels inside `<Path>` and `<strong>` must match the base
   `strings.xml` exactly, including the order of screens in a path, and every claim about behaviour must hold in the
   code that implements it.
3. When one change makes more than its home stale, the other pages say too much. Don't bring them up to date: reword
   them, as section 1 of `website-pages` describes, so that the next change of its kind takes one edit for users and one
   for developers.
4. Also correct anything wrong you come across on a page you are already checking, even when no change in the range
   caused it.

## Cover new outcomes

1. For each added outcome, decide with `website-pages` whether it needs anything, and where it belongs. Most fixes and
   small improvements need nothing; the site explains features, it does not repeat the changelog.
2. A new page's icon in its manual's contents is copied from the symbol the app shows for the feature.
3. An SDK release adds each new field to the page that lists that type's fields, and each new thing a source can do as a
   section or topic of its own. One that older extensions or older Katari can't load also gets a guide at
   `website/src/pages/developers/upgrade/<major.minor>.astro`, listed first after the SDK changelog in the developer
   contents' "SDK releases" group. Follow the newest existing guide: build changes, then what no longer compiles, then
   what still compiles but behaves differently, each change as a diff `Snippet` with a link to the section that explains
   it. Write its versions out instead of reading `sdk.ts`. The SDK changelog page renders
   `sources/entry-source-api/CHANGELOG.md` itself, and the build fails when the file links a guide page that doesn't
   exist.
4. When a page needs a still or clip that does not exist, do not make one by hand. Report the scene it needs so it can
   be added to `tools/showcase/capture` and `tools/showcase/pipeline/scenes.ts`.

## Finish

1. Check the changed pages as `website-pages` describes.
2. Write only the English. The `translations` skill brings the other languages up to date at the end of a release's preparation.
3. Do not commit. Report the pages changed, the outcomes reviewed that needed no change, and any captures the
   showcase still needs.
