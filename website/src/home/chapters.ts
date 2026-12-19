/**
 * What the home page tells, in order: four chapters of features, each with its copy and its screenshots. The components
 * in this directory only lay it out.
 */
import type { ImageMetadata } from "astro";
import bookDusk from "../captures/book-dusk.png";
import bookPaper from "../captures/book-paper.png";
import entryActivity from "../captures/entry-activity.png";
import feed from "../captures/feed.png";
import globalSearch from "../captures/global-search.png";
import libraryFamily from "../captures/library-family.png";
import library from "../captures/library.png";
import mergedEntry from "../captures/merged-entry.png";
import player from "../captures/player.png";
import profiles from "../captures/profiles.png";
import recapClip from "../captures/recap.mp4?url";
import recapShare from "../captures/recap-share.png";
import recapTop from "../captures/recap-top.png";
import statisticsCustomize from "../captures/statistics-customize.png";
import statisticsYear from "../captures/statistics-year.png";
import statistics from "../captures/statistics.png";
import translationAfter from "../captures/translation-after.png";
import translationBefore from "../captures/translation-before.png";
import translationPopup from "../captures/translation-popup.png";
import translator from "../captures/translator.png";
import updates from "../captures/updates.png";
import type { Device } from "../media/devices.ts";
import { type CaptureImage, plannedCapture } from "../media/planned-captures.ts";

export type Shot = (
  | { kind: "still"; image: CaptureImage; alt: string; caption: string; /** A phone when unset. */ device?: Exclude<Device, "browser"> }
  | { kind: "compare"; before: ImageMetadata; after: ImageMetadata; beforeLabel: string; afterLabel: string; alt: string; caption: string }
  | { kind: "clip"; src: string; poster: ImageMetadata; label: string; caption: string }
) & {
  /** The index of the feature's highlight this shot shows, which lights up while it is on the stage. */
  highlight: number;
};

export interface Feature {
  id: string;
  title: string;
  text: string;
  highlights: string[];
  /** In the order the stage shows them, one scroll step each. */
  shots: Shot[];
  /** Paths of the docs pages that explain the feature. */
  docs: string[];
}

export interface Chapter {
  id: string;
  /** The chapter's name in Japanese, set small beside its title. */
  word: string;
  title: string;
  intro: string;
  features: Feature[];
}

export const chapters: Chapter[] = [
  {
    id: "collect",
    word: "集める",
    title: "Collect",
    intro: "Everything you read and watch, in one place.",
    features: [
      {
        id: "library",
        docs: ["docs/merged-entries/"],
        title: "Comics, books, and films on one shelf",
        text: "Everything you follow shares one library, one updates feed, and one history.",
        highlights: [
          "Merge a title published in several places or languages into one entry with every version inside",
          "New chapters, episodes, and books arrive in one feed",
        ],
        shots: [
          {
            kind: "still",
            image: mergedEntry,
            alt: "Pepper&Carrot as one entry holding its English and Japanese editions",
            caption: "Two editions, one entry",
            highlight: 0,
          },
          { kind: "still", image: updates, alt: "New episodes listed in the updates feed", caption: "The updates feed", highlight: 1 },
        ],
      },
      {
        id: "discover",
        docs: ["docs/first-steps/"],
        title: "Find the next story",
        text: "Search every source at once, or follow a source's popular and latest titles as a feed.",
        highlights: [
          "A feed follows a source's Popular or Latest list, a saved search, or a feed the source offers, and remembers where you stopped",
          "Has results hides the sources that found nothing",
        ],
        shots: [
          { kind: "still", image: feed, alt: "A feed of popular books", caption: "Popular books as a feed", highlight: 0 },
          {
            kind: "still",
            image: globalSearch,
            alt: "One search finding comics in two languages, books, and a film",
            caption: "Search every source",
            highlight: 1,
          },
        ],
      },
      {
        id: "profiles",
        docs: ["docs/profiles/"],
        title: "Everyone gets their own library",
        text: "Profiles keep separate libraries, history, statistics, and reader and library settings.",
        highlights: [
          "Katari can ask which profile to open every time it starts",
          "Each profile's library holds only its own titles",
        ],
        shots: [
          { kind: "still", image: profiles, alt: "Choosing between two profiles", caption: "Pick a profile", highlight: 0 },
          { kind: "still", image: library, alt: "The Personal profile's library", caption: "Personal", highlight: 1 },
          { kind: "still", image: libraryFamily, alt: "The Family profile's library of children's classics", caption: "Family", highlight: 1 },
        ],
      },
    ],
  },
  {
    id: "read-and-watch",
    word: "読む・観る",
    title: "Read & watch",
    intro: "A reader made for each format, in any language.",
    features: [
      {
        id: "readers",
        docs: ["docs/comic-reader/", "docs/book-reader/", "docs/video/"],
        title: "A reader made for each format",
        text: "Books get a reader with themes and read-aloud, comics turn page by page, and films play in a full video player.",
        highlights: [
          "Comic pages slide, scroll, or turn like the leaf of a printed book",
          "Set a book's font, size and theme, and search its text",
          "Films play in a full player, with speed, episodes and a small window",
        ],
        shots: [
          { kind: "still", image: plannedCapture("comic-reader.png"), alt: "A comic page in the reader", caption: "A comic in the reader", highlight: 0 },
          { kind: "still", image: bookPaper, alt: "A book in the paper theme", caption: "The paper theme", highlight: 1 },
          { kind: "still", image: bookDusk, alt: "The same page in the dusk theme", caption: "The dusk theme", highlight: 1 },
          {
            kind: "still",
            image: player,
            alt: "Sintel playing in the video player, with its speed, episodes and small-window buttons",
            caption: "A film in the player",
            device: "phone-landscape",
            highlight: 2,
          },
        ],
      },
      {
        id: "translation",
        docs: ["docs/translation/"],
        title: "Read the original, understand every line",
        text: "Katari finds the text on a comic page and translates it in place. With an on-device engine, nothing leaves your phone.",
        highlights: [
          "Every speech bubble is translated in place on the page",
          "Tap a speech bubble to see it beside the original and hear either read aloud",
          "Translate anything you type in the Translator",
        ],
        shots: [
          {
            kind: "compare",
            before: translationBefore,
            after: translationAfter,
            beforeLabel: "Japanese",
            afterLabel: "English",
            alt: "A Japanese comic page with its speech bubbles translated into English",
            caption: "The same page in Japanese and in English",
            highlight: 0,
          },
          {
            kind: "still",
            image: translationPopup,
            alt: "One speech bubble's translation, with buttons to hear it read aloud",
            caption: "One bubble, read aloud",
            highlight: 1,
          },
          { kind: "still", image: translator, alt: "The Translator turning a line of Japanese into English", caption: "The Translator", highlight: 2 },
        ],
      },
    ],
  },
  {
    id: "look-back",
    word: "振り返る",
    title: "Look back",
    intro: "Where your time went, and what it added up to.",
    features: [
      {
        id: "statistics",
        docs: ["docs/statistics/"],
        title: "See where your time goes",
        text: "Katari keeps track of how long you read and watch.",
        highlights: [
          "Set a daily goal and keep a streak",
          "Look back over a week, a month, a year or all your time",
          "See how long a title took you, and how long its unread rest will take",
          "Choose which cards show, and in what order",
        ],
        shots: [
          { kind: "still", image: statistics, alt: "Reading statistics for the last 30 days, with the daily goal", caption: "The last 30 days", highlight: 0 },
          { kind: "still", image: statisticsYear, alt: "A year of reading, month by month", caption: "A year, month by month", highlight: 1 },
          { kind: "still", image: entryActivity, alt: "Time spent on one book", caption: "Time spent on one book", highlight: 2 },
          {
            kind: "still",
            image: statisticsCustomize,
            alt: "Customize, choosing the statistics cards, the daily goal and the recaps",
            caption: "Choose the cards",
            highlight: 3,
          },
        ],
      },
      {
        id: "recap",
        docs: ["docs/statistics/"],
        title: "Your year, as a story",
        text: "Every month and every year gets a recap that plays like a story.",
        highlights: ["The titles you spent the most time with, your longest streak, and the hour you read most", "Share it as a picture"],
        shots: [
          { kind: "clip", src: recapClip, poster: recapTop, label: "The year's recap playing as a story, page by page", caption: "The recap plays as a story", highlight: 0 },
          { kind: "still", image: recapShare, alt: "The year's recap as a picture to share", caption: "Shared as a picture", highlight: 1 },
        ],
      },
    ],
  },
  {
    id: "everywhere",
    word: "どこでも",
    title: "Everywhere",
    intro: "One library on all your devices.",
    features: [
      {
        id: "desktop",
        docs: ["docs/install/", "docs/comic-reader/", "docs/book-reader/", "docs/video/"],
        title: "Katari on your computer",
        text: "The Linux app has the same library, readers and player, laid out for a wide window and at home with a mouse and keys.",
        highlights: [
          "Books show two pages side by side on a wide window",
          "Keep an episode playing in a small window while you work",
          "Every reader and the player list their keys with ?",
        ],
        shots: [
          {
            kind: "still",
            image: plannedCapture("desktop-book.png"),
            alt: "A book in Katari for Linux, two pages side by side on a wide window",
            caption: "A book two pages at a time",
            highlight: 0,
            device: "window",
          },
          {
            kind: "still",
            image: plannedCapture("desktop-pip.png"),
            alt: "An episode playing in the small picture-in-picture window",
            caption: "An episode in a small window",
            highlight: 1,
            device: "picture-in-picture",
          },
          {
            kind: "still",
            image: plannedCapture("desktop-keys.png"),
            alt: "The player listing every key it knows",
            caption: "Every key, one ? away",
            highlight: 2,
            device: "window",
          },
        ],
      },
      {
        id: "sync",
        docs: ["docs/sync/", "docs/sync-server/"],
        title: "Your library on every device",
        text: "Your library, progress and history stay the same across your devices, through a server you run yourself.",
        highlights: [
          "Every device keeps its whole library and works offline",
          "The Sync page lists every device on your account",
          "Link a new device by scanning a code",
          "Pick up on one device where you stopped on another",
        ],
        shots: [
          {
            kind: "still",
            image: plannedCapture("sync-desktop.png"),
            alt: "The same library in Katari for Linux",
            caption: "The same library on Linux",
            highlight: 0,
            device: "window",
          },
          {
            kind: "still",
            image: plannedCapture("sync-page.png"),
            alt: "The Sync page listing the account's devices",
            caption: "The Sync page",
            highlight: 1,
          },
          {
            kind: "still",
            image: plannedCapture("sync-link-code.png"),
            alt: "Link a device showing a code to scan",
            caption: "Link a device",
            highlight: 2,
          },
          {
            kind: "still",
            image: plannedCapture("sync-handoff.png"),
            alt: "The reader offering to go where another device got to",
            caption: "Pick up where you stopped",
            highlight: 3,
          },
        ],
      },
    ],
  },
];

// The stage lights each step's highlight, so a highlight no shot shows would never light up.
for (const feature of chapters.flatMap((chapter) => chapter.features)) {
  feature.highlights.forEach((highlight, index) => {
    if (!feature.shots.some((shot) => shot.highlight === index)) throw new Error(`No screenshot of ${feature.id} shows "${highlight}"`);
  });
  for (const shot of feature.shots) {
    if (!(shot.highlight in feature.highlights)) throw new Error(`${feature.id}'s "${shot.caption}" names highlight ${shot.highlight}, which it doesn't have`);
  }
}
