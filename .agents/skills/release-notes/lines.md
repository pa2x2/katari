# Changelog lines

Most changes get no line. A changelog tells people what is worth knowing about a new version; the commits say everything that
changed in it. Every line that isn't worth knowing hides one that is.

A change that does get a line brings it on its own branch, as its last step. The lines wait under `## [Unreleased]` until a
release takes them, and a nightly shows each one the night after it is merged.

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

Start from no line. A change needs a reason to have one, and has it when an ordinary reader, not someone looking for the
change, would say one of these:

- "I can do that now?": they couldn't before, and would want to.
- "Why is this different?": something they use works differently, has moved or is gone.
- "Finally": a problem people run into in normal use is solved.
- "I'm glad I know": it could cost them something, such as progress, titles, files or a way into their account, or they have
  to do something about it. This one counts even when it is rare.

Performance has its own test, since people rarely complain about a wait they are used to and wouldn't hear of the gain
elsewhere. A gain gets a line when it was measured against the last release and shortens something people wait for, stops
stutter they can see, or clearly saves battery, data or memory. The line says what is faster, when, such as "long books",
and by how much, as a [percentage](#how-to-write-it). A few milliseconds nobody can feel get none.

These get no line, however real the change is and even when the last release had the problem:

- What shows for a moment or only to someone looking for it: a flicker, some spacing, a shade, how an animation moves, a text
  that is shorter or worded better.
- What goes wrong harmlessly and only with an unusual mix of steps, settings or content.
- What a test, a review or an audit found and people are unlikely to have run into, unless it could cost them something.

When you aren't sure, leave it out, except a measured gain that passes the test above. In your report, name what you left
out that someone could notice, one sentence each, so that the user can ask for a line.

Then keep the lines few:

- Changes of one kind in one area share a line. Look for a waiting line that can take the change in before adding another.
- What no release had needs no fix: a bug that came after the last release gets no line. When a change alters, replaces or
  takes back something that is still unreleased, change or remove that line instead of adding one.
- A nightly is not a release here, so a fix of what only nightlies had gets no line either. The lines become the notes of
  the next release, whose readers never had the bug.
- A new feature gets a line for what it does. Its options, settings and smaller screens get lines of their own only when
  someone would look for them without knowing the feature. Another way to get the feature, such as a server instead of the
  device, is such a line.
- Always leave out:
  - documentation, comments, translations, formatting, lint and typos;
  - tests and test infrastructure;
  - refactors, renames, dependency updates, build, CI, release and telemetry plumbing, and developer tooling;
  - internal APIs, database migrations and other implementation details.

| Change | Line |
|---|---|
| *About* shows its description a moment after it opens; now at once | None: it is over before anyone reads |
| The wave of a progress bar stands still while the bar fills | None: how an animation moves |
| Fourteen fixes of sizes, spacing, lists, tables and pictures in books | One: `- **Book reader:** Books and web novels keep their own text sizes, spacing, lists, tables and pictures.` |
| Long books open in half the time of the last release | One, though nobody asked for it: `- **Book reader:** Long books open ~50% sooner.` |
| A migration can be cancelled while it runs | One: people can do it now |
| A profile lost titles when its sync was turned off and on again | One, though it was rare: it cost people their titles |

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
- `Performance`: the same thing is faster or lighter, by a measured percentage.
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
- One sentence per line, about one change or several of one kind. Leave out what only completes the change. How to use a
  feature, where its controls are and how old settings carry over belong on the website.
- The verb comes early. Start with a short subject and its verb, and put who does it, when, and under what conditions
  after it. With the label, the subject is often the area itself and drops out:
  `**Comic reader:** Scrolling the long strip no longer stutters.`
- Say what the reader sees, can do, or no longer runs into, not how the app does it. Leave the cause out unless the
  reader needs it to recognise the case.
- Use words the app shows or that someone who never saw the code would use: not "tonal button", "content column",
  "segment", "native crash" or "decoded".
- Put the names the app shows for screens, settings and buttons in italics, exactly as the app writes them:
  `**Sync:** *Keep mine* is no longer offered for a setting you changed after another device's change arrived.`
- A line under `Performance` gives the gain as `~NN%`: the share of the wait, stutter, battery, data or memory that is gone
  since the last release. An opening that went from 6 to 1.8 seconds is ~70% sooner.
  - Measure it in the last release and now, on the same content and device, several times each, in the app the line is
    for. The two apps rarely gain the same, so each changelog has its own figure.
  - Round it to the nearest 5%, and name the case it was measured in. Cases that gain differently get a figure each:
    `Books with hundreds of chapters open ~70% sooner the first time, and long PDFs ~15%.`
  - Never estimate it, or add up the gains of several changes. Measure again when a later change touches the same thing. If
    it can't be measured, leave the line out and say so in your report.
- Every line is a full sentence, under `Added` and `Removed` too: `**Library:** Covers can be *Extra small*.`, not
  "Extra small cover size."
- No catch-all lines such as "Various sync fixes" or "Statistics is easier to read". A line for several changes says what
  works, as the one about books above does.
- No filler: no "now" (the heading already says it is new), and no "plainly", "much" or "also" unless the line says what
  they compare with.
- Keep the tone factual rather than promotional, and make each line understandable without the commit or the code.

Areas: Library, Updates, History, Browse, Feeds, Immersive view, Global search, Migration, Entry page, Merged entries,
Downloads, Comic reader, Book reader, Comic & Book readers (a change both have alike), Video player, Viewer settings,
Image enhancement, Video enhancement, Translation, Text-to-speech, Sync, Backups, Profiles, Statistics, More, Setup,
Settings, Appearance, Notifications, App.
