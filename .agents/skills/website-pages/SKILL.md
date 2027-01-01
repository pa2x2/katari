---
name: website-pages
description: How Katari's website is written, structured and styled — deciding whether and where something belongs, the shape of each kind of page, the component for each kind of content, plain wording, colour and type by role, and addresses that never break. Use whenever work changes anything under `website/` (text, a page or section, a component, styles, navigation, an address), including a one-sentence fix, or when the website build fails on a page rule.
---

# Website pages

People reach a page with a question, from a search, a link in the app or the contents list. They read the headings, jump to one, and leave once they have the answer. Write each part for the person who lands on it.

The site has three audiences, and a page serves one of them:

- **The home and download pages** are for someone deciding whether to install Katari.
- **Docs** (`docs/`) are for someone using it, or running a sync server.
- **Developers** (`developers/`) are for someone writing an extension.

A wording fix needs sections 1 and 4, the build, and one look at the page. A new or reshaped page, component or style needs all of this. Text that is rendered from a file elsewhere, such as a changelog, follows that file's rules.

## 1. Decide what the change is for

1. **Name the reader and what they will do differently.** If nobody would act differently for knowing it, don't write it. The site doesn't list everything the app can do, and it doesn't repeat what the screen already says.
2. **Find its one home.** Search the site for the feature, by the words a reader would use as well as the app's. If the fact is there already, correct it there and link to it, since two copies drift apart. The home and download pages may repeat, in one line, a fact that decides whether to install.
3. **Write every other sentence to outlast the next change.** Ask of each one: if the app gains one more of these, does it become wrong or incomplete? Only the fact's home may fail that test, one place in Docs and one in Developers. Anywhere else, name the group ("a book's file", not "an EPUB or PDF"), give one example ("such as Mihon"), or link to the home. Don't count things either ("both readers", "the three engines"). When a change seems to need the same edit on a second page, reword that page so that it doesn't need the edit, now or next time.
4. **Check it in the source**, including defaults, conditions and what happens on the other platform. An existing page is not evidence. App labels are written exactly as in the base `strings.xml` files, or as in the code for the few that aren't there. For a fact about someone else's product, such as a price or a limit, link to its own page.
5. **Give it a place of its own**: a row, a step, a topic, a section or a page. Don't add it to the end of a paragraph. When it makes its surroundings too long, reorganise or split them in the same change.
6. **When something leaves the app, everything about it leaves the site**: its text, its mentions on the home page and in other pages, and any component only it used. Section 6 says what happens to its address. Name the pictures that still show it, so that they are taken again.

These homes gather what would otherwise be told on many pages:

| Fact | Home in Docs | Home in Developers |
|---|---|---|
| Settings, turning pages, buttons and keys that the readers and the player share | `controls/` | |
| What waits for Wi-Fi | `mobile-data/` | |
| What syncs, and what stays on a device | `sync/#what-syncs` | |
| The files Katari opens | `local-source/#formats` | `books/#formats` |
| The kinds of title | | `media/#kinds` |
| Other apps whose backups, and whose extensions, work | `coming-from-another-app/`, `extension-compatibility/` | |
| What an extension may add to a source | | `capabilities/#list` |
| What must not change after publishing | | `changes/#never-change` |

The privacy policy is the exception: it lists everything Katari sends, whatever other pages say.

## 2. Shape the page

Each page, and each section in it, does one job. Mixing them is the usual reason a page is hard to use.

| Job | The reader wants to | Shape |
|---|---|---|
| Task | Get something done | Steps for the common case, then its exceptions |
| Look-up | Find one item | The same few facts about every item, in an order they can predict |
| Problem | Get unstuck | The symptom or exact message as the heading, then the fix, then the cause if it helps |
| Tutorial | Learn by doing it once | One path that works, everything complete, a visible result early |
| Upgrade guide | Move to a new version | One heading per change: what it was, what it is, what to do |
| Presentation | See if they want it | What they get, in few words, shown where it can be shown |

- **On the home and download pages**, a heading says what the reader gets, and whatever would stop someone, such as a system it needs or something it doesn't do, stands beside the button it concerns. How to do things is a link to Docs.
- **Order by how many need it.** The commonest task comes first. Setup that few do, special cases and reference go last.
- **Headings are what the reader would type**: a task ("Move your library to a new phone") or a symptom ("Downloads stay queued"), not the name of a screen or class. Look-up pages may use the item's own name. Read the headings alone: they should say what the page answers.
- **Introduce the page once, by what it is for.** The line under its title is its summary in `contents.ts`: "Give the book reader a novel's chapter or a whole book", not the features the page goes through. A summary that lists them has to change along with the page.
- **Start with the answer.** The first sentence under a heading makes sense alone and says what to do or what is true. No "This page explains", no background first.
- **Split a page when its readers part ways**, such as those who set something up and those who use it daily, not merely because it is long.

## 3. Pick the form

Before writing markup, look for a component in the folder that owns the page: `guide` for Docs and Developers, `developers/reference` for the SDK, `home`, `download`, and `media` for pictures, all in `website/src`. Its comments say when and how to use it.

| Content | Form |
|---|---|
| A job on the page | `Task` |
| One question or exception inside it | `Topic`, which also lists it under "On this page" and in search |
| Actions in order | A numbered list, one action per step, with what the reader sees as a result in the same step |
| Settings or choices, each with what it does | `Options`; one or two alone fit in a sentence |
| Facts to compare across the same columns | A table |
| "To do this, press that", "if you see this, do that" | A table with the class `terms`, whose rows each read as one sentence, since a phone shows it without its header |
| Something that deletes, can't be undone, or fails without saying so | `Callout` with the warning tone, right before the step or choice it concerns |
| Steps that differ between the apps | `PlatformAnswers`, each side complete without the other |
| A detail only one app has | `PlatformLabel`, or the platform named in the sentence |
| Fields and methods of the SDK | `Members`, what is required first |
| Code | `Snippet`, after a sentence that says what it does, and with the file it belongs in if it has one |
| Where something is in the app | `Path` |
| A button, setting or message, as the app shows it | `<strong>` |
| A key to press | `<kbd>` |

- A paragraph has one point. If you can give its halves different headings, it is two.
- An exception never interrupts the common case. It comes after it and opens with its condition: "If the service needs an account, …".
- Callouts are rare. A useful fact that isn't a danger is nearly always a sentence.
- When no component fits, extend one, or add one named after its content with a comment saying when to use it. Don't style markup inside a page to imitate one.
- Pictures of the app come from the showcase captures, never made by hand; `plannedCapture` holds the place of one that doesn't exist yet. Use one where words would describe a place on the screen, and check that it shows what the text and its caption say.

## 4. Write it

- Speak to the reader, in the present: "Select **Restore**", not "The user can select" or "will be restored".
- Condition, place, action: "To read offline, open the title and select **Download**."
- Lead with the wish, not the setting's name: "To save battery, turn on X", not "X is a setting that…".
- One idea to a sentence. When a sentence needs a second comma or an "unless", try two.
- Write it as you would say it to a friend who asked. A sentence names what it is about ("The bar has room for five tabs", not "Five tabs fit") and uses the ordinary word. People do things and see things; Katari doesn't "ask first" or "come empty".
- Then read the page without its source beside you. Whatever you stop at, rewrite as a passage, not word by word.
- Use one name for a thing everywhere, and the app's own when it has one. Explain a term where it first appears, or don't use it.
- Say what a setting is by default only where it affects what the reader does, and call it "by default".
- Name what to press or look for, and no more. Text where every sentence carries bold names is a sign it should be steps or options.
- An icon without a label is named by what it is for or looks like: "the download button", "**⋮**".
- Link text says where the link goes. A section never depends on "above", "below" or an earlier page.
- State facts, not qualities. Leave out "simply", "easily", "please note" and anything that praises Katari, and don't build sentences for effect: no "not just X but Y", no dashes for drama.
- Describe Katari as it is. "New", "now" and "no longer" belong in a changelog or an upgrade guide. Name a version only when a reader may have an older one and it wouldn't work there.

For extension developers also:

- Code comes in the smallest version that works, then each addition as only the lines that change. A tutorial shows whole files with imports. A snippet that calls a function you made up says what it returns.
- Code that is shown has been compiled, and a tutorial has been followed from an empty folder to its result.
- What must never change after publishing is said where they choose it.
- What a source connects to is "the service": it may be a media server, a library's catalogue or a website. Samples read an API. What
  only concerns web pages stays in `requests/#web-page` and `web-pages/`.

An example of the form, for a made-up feature:

> **Before.** Sleep timer, in the Playback tab, stops playback after the time you set, which is 30 minutes unless you change it, and can also wait for the end of the chapter with Finish chapter, though not while casting. On Linux it is in the player's menu instead.
>
> **After.** *Heading:* Stop playing when you fall asleep
>
> 1. In the player, open **Playback** and select **Sleep timer**. On Linux it is in the player's menu.
> 2. Pick a time. Playback stops when it runs out.
>
> To hear the chapter to its end first, turn on **Finish chapter**.
>
> *Topic:* The timer is missing while casting. Casting plays on the other device, so stop it there.

The reader's words are in the heading, the steps hold only the common case, the exception has a heading someone would search for, and the default is gone because the step makes the reader pick.

**The other languages.** The home and download pages, Pon's page and Docs are also in the app's languages. Translate what
you add or change in the same commit, as the `translations` skill describes; *Checks* fails until it is. So change an English sentence only when that makes it better, and:

- Write every sentence out in the page, with its links and bold names inside. One put together from pieces can't be translated.
- Mark what stays English on every page, such as a message only the server has, with `lang="en"`, and what is no language at all,
  such as a version, with `translate="no"`.
- Leave room: labels and headings are up to half longer in other languages.

## 5. Keep the look

`website/src/site/global.css` defines the colours, fonts and frames by their role, with the reason beside each, and `guide.css` sets the text of Docs and Developers. Use the roles, and take a size from an element that does the same job. A page of Docs or Developers has no styles of its own.

- A mark means one thing across the site. Before giving something a colour, frame or shadow, find what that already stands for.
- Emphasis comes from space and size first, then weight, then colour. One thing on a screen stands out most.
- Changing a role changes the whole site: check that text keeps a contrast of at least 4.5:1 in both themes wherever the role is used.
- Running text keeps its column width at any window size. Only tables, code and pictures use the full column.
- Change a shared component or style for everyone rather than overriding it in one place, then look at the other kinds of page that use it.
- Pages in Arabic run from right to left. Styles place by start and end (`margin-inline-start`, `inset-inline-end`, `text-align: start`), which the
  build checks. What a shape, a turn, an arrow or a script does with left and right is for you to mirror, under `:dir(rtl)`, and to look at in Arabic.
- Everything works by keyboard, in both themes, with reduced motion, and from phones to wide windows.

## 6. Keep addresses alive

The apps, the sync server, the SDK's changelog and other sites link to pages and sections, and a released app keeps its links for good.

- Reword a heading freely, but keep its id: readers don't see it.
- A page that moves gets an entry in `website/src/site/moved`. So does a section of Docs or Developers that moves to another page. On other pages, sections keep their ids.
- Before removing an address, search the whole repository for the last part of its path and for its id, since the apps put addresses together from parts. If anything released links to it, send it to the page that now helps best.
- A page of Docs or Developers is listed in its manual's `contents.ts`. Its summary is also what search engines and "Related" show. The site's own search reads the title, the headings and the text, so those need the reader's words too.

## 7. Before you finish

1. Run `npm ci` once in a fresh checkout, then `npm run check` and `npm run build` in `website/`. The build fails on links and ids that lead nowhere, on text past the limits in `website/page-rules/limits.ts`, and on a passage two pages of Docs or Developers share. A limit you hit means the content has the wrong shape, so reshape it by sections 2 and 3. A shared passage means that one of the pages isn't its home: link from there, or say only what is different. Don't raise a limit, and don't swap words to get past one.
2. Serve the build with `npm run preview` and look at what you changed. For anything more than wording, that is at 1440, 1100, 820 and 390 px wide, in both themes. The page itself never scrolls sideways.
3. For a new or reshaped page, read only its headings and first sentences: they should be enough to choose a section. Then take three questions a reader might bring, one of them in words the app doesn't use, and find each answer from the headings and with the site's search.
