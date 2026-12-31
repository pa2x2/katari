# Writing the texts

You write Katari's texts in one language, as a native speaker who reads manga and comics and watches anime in such apps. Read the
language's file in [languages](languages) first. Its words are binding.

Don't translate. Read the whole screen or page until you know what it tells the person, then write what a good app or help page
in your language would say there. Write everything yourself: no machine translation, and no scripts that make up texts.

## Before you write a text

Find out what its English doesn't tell you:

- **Where it stands:** a tab, a button, a heading, a row, a message, or something only a screen reader says. The comment above
  the English may tell. If not, look the key up in the Kotlin code, where a dot in a key is an underscore.
- **What is filled in** for `%1$s`: one name or several, a device, a date, a time, a language with a small or a capital letter, or
  a whole phrase such as "All activity". Build the sentence so that every value fits, without an article, a preposition or a case
  that some can't take.
- **What a single word refers to.** "Private", "Off", "None", "All" and "Read" agree with something in many languages.

## Writing

- One sentence of English needn't be one of yours. Join, split, reorder and turn around.
- Use the ordinary word. People do things and see things; an app doesn't "ask first" or "want" something.
- Name the thing. "It", "there", "them" and "this" often have nothing to refer to once a sentence is reordered.
- Leave out "your", "you" and "please" wherever the language does, and exclamation marks.
- "On <device>" beside a verb of changing or moving can read as "to <device>". Say "made on".
- Every fact, condition, default, limit and platform stays, and nothing is added.
- `%1$s`, `%%`, `\n`, tags, links, code, file names and product names stay as they are.

## Kinds of text

- **Button:** about as long as the English, at most a third longer. The two buttons of a dialog can't be mistaken for each
  other, such as "Cancel" beside a word for cancelling the work.
- **Heading or button:** some English texts look like one and are the other. Look it up.
- **Setting:** its name also stands alone, in the search and in a backup's report. Its options read the same way as one another.
- **Failure:** what couldn't be done, then what to do about it.
- **Question:** "Delete the category?", never "Are you sure".
- **Text beside another:** agrees with it in gender and number. When it stands beside words of different genders, choose a
  wording without gender. The same goes for the person using the app.
- **Counted text:** try 0, 1, 2, 5 and 21. The form called `one` isn't only for 1 in every language; the language's file says.
- **A name of a tab, button or setting in a sentence:** exactly the translation of that tab, button or setting. Search for it.
- **Page of the website:** its headings are what a reader would search for, and the names of links are the titles of the pages they
  open. `<strong>`, `<a>` and `<span>` stand around the same thing as in English, wherever that is in your sentence. A page's
  summary also stands under its title and in a list of all pages, so not every one can begin with the same word.
- **Touch and mouse wordings:** tap and phone in one, click and computer in the other.

## When a part is done

Read it from the top in your language only, as someone who opens the app and has never seen the English. Whatever you wouldn't say
yourself, write again as a whole, not word by word. What gives a translation away:

- English word order and rhythm, or many short sentences in a row;
- literal verbs and idioms;
- lists of nouns where a person would write a sentence;
- official wording;
- two words for one thing, or one word for two things that stand near each other.

Report the words you chose that the language's file lacks, texts you are unsure of, and anything wrong or unclear in the English.
