---
name: translations
description: Write and check Katari's texts in the languages other than English, so they read as if a native speaker wrote them. Use when asked to translate anything in the app or on its website, to correct or review a translation, to add a language, or to bring the translations up to date before a release.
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
- A key in both `androidMain` and `desktopMain` has one wording for touch and one for mouse and keyboard.
- A string marked `translatable="false"` stays out of the other languages.
- Texts go in the order of the English file, without its comments. `'` and `"` are escaped with a backslash.
- New English texts don't wait for their translations: until a release, a missing one shows in English. A release waits for all
  of them, in every language.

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
- `./gradlew checkTranslationsComplete` is for a release. It fails on a text that isn't translated and on a translation written
  for an older English. It also lists quoted names that no text of the app has. Look at each: a name that belongs to Android or
  another app, or one that is declined, is fine.
- `./gradlew recordTranslations --keys=<key>,<key>` notes that these translations fit the English as it is now, in every
  language. Run it only for texts you have written or compared with their English. `core/i18n/translated.txt` holds the record.

## Before a release

1. Run `checkTranslationsComplete`.
2. Write what is missing, with the steps the amount calls for.
3. Compare each translation of a changed English text with it, in every language. Often it still fits.
4. Record both with `recordTranslations`, and run the check again.

## Adding a language

1. The user decides on a language. One that isn't complete isn't added.
2. Copy the shape of an existing file in `languages/`: the form of address, how buttons, switches, progress, failures and
   questions are worded, quotation marks and capitals, plural forms, then the word table. Bring the words that shape
   the language to the user in real sentences of the app, unless they leave the choice to you.
3. Follow the steps above. The folder's name is the language tag as Android writes it, such as `pt-rBR`.
4. Look at the dates, numbers and sorted lists on the screen as well. They come from the code, not from the texts.

Which languages the app has is information, not a feature. The settings, the download page and the README name them in one plain
line.
