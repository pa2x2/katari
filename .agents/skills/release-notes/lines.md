# Changelog lines

A change that the people using Katari notice says so in the changelogs, on the branch that makes the change, as its last
step. The lines wait under `## [Unreleased]` until a release takes them, and a nightly shows each one the night after it is
merged.

## Which changelog

| Changelog | Its readers |
|---|---|
| `CHANGELOG.md` | People using the Android app |
| `desktop/CHANGELOG.md` | People using the desktop app |
| `features/sync/server/CHANGELOG.md` | People running a sync server; [sync-server.md](sync-server.md) says what must reach it |
| `sources/entry-source-api/CHANGELOG.md` | Extension developers; [sdk.md](sdk.md) says what its lines name |

- Code both apps share reaches each app's changelog only where that app's users notice it, checked against that app's own
  code path. A change to one app's own code never appears in the other's.
- The server's changelog takes only what the people running it notice; an app's sync screens and behaviour stay in that
  app's changelog. A protocol change reaches each changelog whose audience notices it.
- The desktop notes never name an Android version, a tap or Wi-Fi, and the Android notes never name a click or a Linux
  desktop, unless the feature itself is about that.

## What gets a line

- One line per outcome its readers notice, however many commits it took.
- What no release had needs no fix: a bug that came after the last release gets no line. When a change alters, replaces or
  takes back something that is still unreleased, change or remove that line instead of adding one.
- A nightly is not a release here, so a fix of what only nightlies had gets no line either. The lines become the notes of
  the next release, whose readers never had the bug.
- A new feature gets a line for what it does. Its options, settings and smaller screens get lines of their own only when
  someone would look for them without knowing the feature. Another way to get the feature, such as a server instead of the
  device, is such a line.
- Leave out by default:
  - documentation, comments, translations, formatting, lint and typos;
  - tests and test infrastructure;
  - refactors, renames, dependency updates, build, CI, release and telemetry plumbing, and developer tooling;
  - internal APIs, database migrations and other implementation details the audience doesn't notice.

## Check it first

A commit title or a plan is a lead, not proof. Read the code as it runs, at the app's last release tag, not a nightly's, and
now, and check that:

- the last release really behaved differently;
- every word holds now: each number, default, place and name;
- it holds for everyone the line speaks to. When it needs a setting that is off by default, a source that offers it or a
  certain window, the line says so.

## Where it goes

Under one of the headings that always stand under `## [Unreleased]`, empty or not, in this order and without emoji:

- `Added`: something people couldn't do before.
- `Changed`: something works differently from what people are used to.
- `Improved`: the same thing works better, with nothing to relearn.
- `Removed`: something is gone.
- `Performance`: the same thing is faster or lighter.
- `Fixed`: something that was broken works.

Never add a line to a version that is released. The *Checks* workflow refuses it, which also catches a branch cut before a
release and merged after it, whose lines Git puts under that release.

A warning stands between `## [Unreleased]` and the first heading, as a quoted line: `> Before updating: …`. It is plain
text, without links or formatting, and only for something that would hurt someone who updates without reading it, such as data
the update deletes or a server version it needs.

## How to write it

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
