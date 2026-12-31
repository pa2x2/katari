# The extension SDK's notes

Its changelog is `sources/entry-source-api/CHANGELOG.md`, written for extension developers. The rules in
[lines.md](lines.md) hold, except that a line names the API that is new or changed, in code style, and says in one short
sentence what it is for. Its contract, its properties and how to use it belong in the developer docs.

Only a change to the published SDK itself gets a line: something an extension can call, implement or set, or what SDK
code does when it runs. Each such change gets one, however small, since extensions are built against it. When an app
does something new with an API that stays the same, that is the app's change and goes in the app's changelog, even when
the API's doc comment is updated to say so.

## Releasing one

1. Check the lines under `## [Unreleased]` against the SDK changes since the last SDK tag (`sdk-*`), only under the
   modules `publishEntrySdkToMavenLocal` publishes (the task `jitpack.yml` runs):
   - `sources/entry-source-api/`: extension source contracts, capabilities, filters, and media models.
   - `sources/book-api/`: shared BOOK content, publication, and document contracts.
   - `core/common/`: the published supporting library; consider only changes affecting extension consumers.
2. A new SDK must already be tagged and released. Its tag gives the version.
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
4. Give the section its version as [SKILL.md](SKILL.md) describes. SDK tags have no release page, so add the version's link to
   its tag at the end of the file: `https://github.com/pa2x2/katari/tree/sdk-<version>`.
5. When Katari stops loading extensions built with the previous SDK, or extensions built with this one can't load in
   the previous Katari, the release needs an upgrade guide on the website. Hand that to the `website-update` skill, and
   put one quoted line under the version's heading that links the guide by its full address on the site:

   > From SDK 2.x, [Upgrade to SDK 3.0](https://katari.kvit.cc/developers/upgrade/3.0/) walks through the changes.
