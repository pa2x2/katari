## Source organization
- A source directory must represent one cohesive responsibility. Group files by the feature, bounded context, or runtime layer that owns them; do not accumulate unrelated feature contracts, implementations, providers, and helpers in a module-root directory.
- Keep activities and top-level UI surfaces focused on lifecycle and composition. Move independently testable navigation, session coordination, rendering modes, settings panels, parsing, and platform adaptation into ownership-named files.
- File splits must be semantic. Do not create numbered `Part1`/`Part2` files, distribute private helpers arbitrarily, or use vague containers such as `common`, `misc`, or `utils` to make a file appear smaller.
- Keep only genuine module-wide entry points and composition roots at the source root. When a module contains multiple responsibilities, create clearly named subdirectories for them as part of the same change that introduces or exposes the split.

## Strings
- Before adding a string, look in the base `strings.xml` files (`core/i18n/src/*/moko-resources/base`) for one that already says the same thing in the same role, and use it. Same English is not enough: an adjective that agrees with a different noun, or a word used once as a noun and once as a verb, gets its own string, because other languages say them differently. When one key serves several places, give it a name that fits all of them, not the screen it came from.
- A string holds wording, not layout. Join parts with a separator (` · `, ` — `, ` › `, `/`, `×`) and show counts in code, as the screens around it do. The patterns a language writes its own way already exist, so reuse them rather than copying one: `name_value` ("%1$s: %2$s"), `list_pair` ("%1$s, %2$s"), `from_to` ("%1$s → %2$s"), `name_with_note` ("%1$s (%2$s)") and `percent` ("%1$d%%").
- Removing a string from `base` removes it from every locale's file in the same commit.
- Changing what an English string means removes its translations from every locale in the same commit.
- A string that explains says what happens and what the person can do in at most 25 words and two sentences. Background goes in the website's docs, reached through `action_learn_more`.
- Whatever the apps show, or say through a screen reader, is a string. A new one goes in `base` only; its translations are written before a release. Only names, such as those of products, formats and models, stay in code.
- A sentence is one string with placeholders, never put together from several: other languages order and inflect its words differently.
- A comment above a string says what fills its placeholders, with an example, and where it stands when its English doesn't tell. Whoever translates it sees little else.
- Format dates and times with `bestDateTimePattern`, never a fixed pattern. A date that starts a heading gets its first letter capitalized in code, since many languages write months and weekdays in lowercase.
- Before writing or changing a translation, or preparing the languages for a release, load the `translations` skill.

## UI
- Before writing or changing UI (any composable, including a fix inside one) or adding to `presentation-core`, load the `ui-kit` skill, and the `adaptive-layout` skill for screens, lists, grids, panes and window sizes.

## Website
- Before changing anything under `website/`, including one sentence, load the `website-pages` skill.

## Validation
- Run `./gradlew spotlessApply` from the repo root.
- `./gradlew verifyTests --console=plain --warning-mode=all` runs every module's host tests and build-logic tests and compiles every device test.
- After touching `core/data/src/commonMain/sqldelight`, run `./gradlew verifySqlDelightMigration`.

## Stored data
- Once a release has it, a database migration (`.sqm`) is never changed or deleted, not even when its feature is reverted: a further change is a new migration. Only one that fails for some people may be repaired; it gives everyone else the same result and starts with the line `-- Repaired: <why>`.
- The same goes for sync record formats and protocol numbers: a released one keeps its meaning, and a change gets a new one.
- A settings migration (`app.katari.upgrade.migrations`) has a `name` that never changes and goes at the end of the list.

## Changelogs
- Most changes get no changelog line. One gets it only when it passes "What gets a line" in `.agents/skills/release-notes/lines.md`, under `## [Unreleased]`, as the last step on the same branch. When unsure, leave it out and say so.

## Guidance
- When asked to fix the issue - never simply apply the easiest fix without finding the reason of the issue. Band-aid solutions are not welcomed. The goal is to fix the reason issue arised in the first place, not to merely fix the symptom
- Introduced warnings must not be left un-addressed. Not just suppressed so that they no longer show up, but cause of their appearance should be fixed instead
- Kotlin compilation treats warnings as errors (`allWarningsAsErrors` in build-logic). Do not disable it or suppress a warning to get past it; fix what causes the warning.
