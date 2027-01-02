---
name: translations
description: Write and check Katari's texts in the languages other than English, so they read as if a native speaker wrote them. Use when asked to translate anything in the app or on its website, to correct or review a translation, to add a language, or when a change adds or rewords a text of the app or of a translated website page.
---

# Translations

A translation is good when someone who reads only that language can't tell there was an English text. Being correct isn't
enough: texts translated one sentence after another come out correct and unpleasant to read, however good the rules the
translator was given. So the way of working below matters as much as the rules do.

- [writing.md](writing.md): how to write the texts. For whoever writes, you or a subagent.
- [reading.md](reading.md): how to read them a second time. For whoever reads.
- `languages/<folder>.md`: one language's style and its words. The words are binding.

## Where the texts are

- The app's texts are in `core/i18n/src/{commonMain,androidMain,desktopMain}/moko-resources/<folder>/{strings,plurals}.xml`. The
  English is in `base`, with comments on where a text stands and what is filled in. The other folders are the languages Katari
  has, and the app and the website read their lists of languages from there.
- A key ending in `_touch` and the same key ending in `_mouse` word one text for touch and for mouse and keyboard.
- A string marked `translatable="false"` stays out of the other languages.
- Texts go in the order of the English file, without its comments. `'` and `"` are escaped with a backslash.
- A new or changed English text gets its translations in the same commit, in every language. Where a translation still fits the
  changed English, only record that it does.

The website's home and download pages, Pon's page and Docs are in the same languages. Its pages are written once, in English.

- `website/src/translations/<tag>/` holds a page's texts under its address, such as `docs/downloads.json`, each English text with
  its translation. `shared.json` has those of several pages, and `offer.json` what someone is told whose browser prefers the
  language.
- Its new and changed texts are translated in the same commit too. After `npm run build` in `website/`, `npm run translations`
  adds the new ones, empty, and removes the ones that are gone.
- A changed English text is a new one. When its translation still fits, put it under the new text by hand, since the command drops
  it with the old one. Only changing links or styles inside a text keeps its translation.
- The names of the app's tabs, buttons and settings come from the app's texts. The build fails when one in bold or in a path is
  called something else, and when a translation has other tags than its English.

## How much of this a task needs

- **A few texts:** look at where each one stands, write it as [writing.md](writing.md) says, and read it again without the
  English, together with the texts around it on the screen.
- **A screen, a page, or more than about 50 texts:** all the steps below.
- **A new language:** all the steps, after [adding its file](#adding-a-language).

## Steps

1. **Put the English right first.** A stiff or unclear English text gives a stiff translation in every language. Correct what
   you wouldn't say to a friend who asked. Where one English text stands for two things that another language says
   differently, give each its own string.
2. **Settle the words.** Look for the words the texts need that the language's file lacks. Choose as the apps people already
   use in that language do, and add your choice to the file.
3. **Show a sample before the bulk.** For a new language or a new kind of text, write one screen or page and show it to the user
   as before and after, or beside the English. Say that it is about the wording, not the design. Write the rest once they agree.
4. **Write by screen or page**, not from a list of sentences. For subagents, one language and one area each, with
   [writing.md](writing.md), the language's file and the texts in the order they appear.
5. **Have it read twice, by someone who didn't write it**, as [reading.md](reading.md) describes: first the translation alone,
   then against the English. The first reading finds what sounds translated, the second what is wrong, and neither finds the
   other's mistakes.
6. **Run the checks** below.
7. **Look at it on the screen**, in a narrow window and a wide one: cut-off buttons and tabs, words that don't agree with what
   stands beside them, dates, and English left in the code.

A machine check says nothing about how a text reads. Report which of the readings were done, and don't call texts finished that
nobody has read without the English.

## What to bring to the user

Bring the words that shape a whole language, the sample, and later the few cases where two wordings are really different
choices. Show each in the sentence where it stands, with the one you recommend. Never ask them to go through all the texts, and
don't count on them to find mistakes in a language they may not read.

What the user says about a word is a rule from then on: write it into the language's file, marked as theirs, and use it
everywhere it applies.

## Checks

- `./gradlew checkTranslations`, part of `spotlessCheck`, fails on what is always wrong: a key English doesn't have, lost or
  added placeholders and line breaks, and missing plural forms.
- `./gradlew checkTranslationsComplete`, part of `spotlessCheck` too, fails on a text that isn't translated and on a translation
  written for an older English. It also lists quoted names that no text of the app has. Look at each: a name that belongs to Android or
  another app, or one that is declined, is fine.
- `npm run translations -- --check` in `website/`, after `npm run build`, does so for the website: it lists each
  page's texts without a translation and fails when there are any. *Checks* runs it on every push and pull request.
- `./gradlew checkWebsiteTranslations`, part of `spotlessCheck` as well, fails where the website's translations call a label of
  the app something else, so a reworded label is changed there too. It is skipped without Node.js. A changed English label isn't
  found: search `website/src` for the old one.
- `./gradlew recordTranslations --keys=<key>,<key>` notes that these translations fit the English as it is now, in every
  language. Run it only for texts you have written or compared with their English. `core/i18n/translated.txt` holds the record.

## Adding a language

1. The user decides on a language. One that isn't complete isn't added.
2. Copy the shape of an existing file in `languages/`: the form of address, how buttons, switches, progress, failures and
   questions are worded, quotation marks and capitals, plural forms, then the word table. Bring the words that shape
   the language to the user in real sentences of the app, unless they leave the choice to you.
3. Follow the steps above. The folder's name is the language tag as Android writes it, such as `pt-rBR`.
   The website's is the plain tag, `pt-BR`: make it with an `offer.json`, and
   `npm run translations -- index download/ pon/ 404/ docs/ docs/<page>/ …` starts the pages. The site shows the language once the
   folder is there.
4. Look at the dates, numbers and sorted lists on the screen as well. They come from the code, not from the texts.

Which languages the app has is information, not a feature. The settings, the download page and the README name them in one plain
line.
