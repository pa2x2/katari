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

/**
 * How a feature's screenshots share a wide window: in one strip beside the text, as a page the first one leads with the
 * others under it, or in one strip under the text, for more screenshots than fit beside it at a readable size.
 */
export type PanelLayout = "strip" | "under-lead" | "under-text";

interface Cropped {
  /**
   * The part of the capture a wide window shows, from and to in percent of its height; the whole capture when unset.
   * The panel takes its shape from this part, so nothing in it is ever cut: it holds everything the caption is about.
   */
  keep?: [from: number, to: number];
}

export type Shot = Cropped &
  (
    | { kind: "still"; image: CaptureImage; alt: string; caption: string; /** A phone when unset. */ device?: Exclude<Device, "browser"> }
    | { kind: "compare"; before: ImageMetadata; after: ImageMetadata; beforeLabel: string; afterLabel: string; alt: string; caption: string }
    | { kind: "clip"; src: string; poster: ImageMetadata; label: string; caption: string }
  );

export interface Feature {
  id: string;
  title: string;
  text: string;
  highlights: string[];
  /** In the order the feature's row shows them, the first one the largest panel on a wide window. */
  shots: Shot[];
  layout: PanelLayout;
  /** Paths of the docs pages that explain the feature. */
  docs: string[];
}

export interface Chapter {
  id: string;
  /** The chapter's name in Japanese, lettered large like a manga's sound effect. */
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
        layout: "strip",
        docs: ["docs/merged-entries/"],
        title: "Comics, books, and films in one library",
        text: "They also share one history.",
        highlights: [
          "If a title is available from several sources or in several languages, you can merge the versions into one entry",
          "New chapters and episodes all appear in one list of updates",
        ],
        shots: [
          {
            kind: "still",
            image: mergedEntry,
            alt: "The English and Japanese editions of Pepper&Carrot merged into one entry",
            caption: "Two editions in one entry",
            keep: [6, 96],
          },
          { kind: "still", image: updates, alt: "New episodes in the list of updates", caption: "The list of updates", keep: [6, 97.8] },
        ],
      },
      {
        id: "discover",
        layout: "strip",
        docs: ["docs/first-steps/"],
        title: "Find something new to read",
        text: "Search all your sources at once, or add a feed so you don't miss anything new.",
        highlights: [
          "A feed remembers where you stopped and shows how many new titles have appeared since",
          "The Has results filter hides sources where nothing was found",
        ],
        shots: [
          { kind: "still", image: feed, alt: "A feed of popular books", caption: "Popular books in a feed", keep: [6, 97.8] },
          {
            kind: "still",
            image: globalSearch,
            alt: "Search results with comics in two languages, books, and a film",
            caption: "Searching all sources",
            keep: [6, 100],
          },
        ],
      },
      {
        id: "profiles",
        layout: "strip",
        docs: ["docs/profiles/"],
        title: "Everyone gets their own library",
        text: "Each profile has its own library, history and statistics, as well as its own reader and library settings.",
        highlights: [
          "Katari can ask which profile to open each time it starts",
          "Titles from other profiles don't appear in your library",
        ],
        shots: [
          { kind: "still", image: profiles, alt: "Choosing a profile", caption: "Choose a profile", keep: [8, 62] },
          { kind: "still", image: library, alt: "The Personal profile's library", caption: "Personal", keep: [6, 77.5] },
          { kind: "still", image: libraryFamily, alt: "The Family profile's library of children's classics", caption: "Family", keep: [6, 77.5] },
        ],
      },
    ],
  },
  {
    id: "read-and-watch",
    word: "読む・観る",
    title: "Read & watch",
    intro: "Readers for comics and books, a video player, and translation.",
    features: [
      {
        id: "readers",
        layout: "under-lead",
        docs: ["docs/comic-reader/", "docs/book-reader/", "docs/video/"],
        title: "A reader made for each format",
        text: "The book reader has themes and can read aloud, comics open in a reader of their own, and films play in a full video player.",
        highlights: [
          "Comic pages can slide, scroll, or turn like the pages of a printed book",
          "Change a book's font, text size and theme, or search its text",
          "In the video player, you can change the speed, choose an episode, or watch in a small window",
        ],
        shots: [
          {
            kind: "still",
            image: player,
            alt: "Sintel in the video player, with buttons for the speed, the episodes and the small window",
            caption: "A film in the player",
            device: "phone-landscape",
          },
          { kind: "still", image: plannedCapture("comic-reader.png"), alt: "A comic page in the reader", caption: "A comic in the reader", keep: [19.5, 80.5] },
          { kind: "still", image: bookPaper, alt: "A book in the paper theme", caption: "The paper theme", keep: [20.5, 73.2] },
          { kind: "still", image: bookDusk, alt: "The same page in the dusk theme", caption: "The dusk theme", keep: [20.5, 73.2] },
        ],
      },
      {
        id: "translation",
        layout: "strip",
        docs: ["docs/translation/"],
        title: "Translation right on the page",
        text: "Katari recognizes the text on a comic page and replaces it with a translation. If you choose an engine that runs on your device, the pages aren't sent anywhere.",
        highlights: [
          "Every speech bubble on the page is translated",
          "Select a speech bubble to compare the translation with the original, or to hear either one read aloud",
          "Type or paste any text into the Translator to translate it",
        ],
        shots: [
          {
            kind: "compare",
            before: translationBefore,
            after: translationAfter,
            beforeLabel: "Japanese",
            afterLabel: "English",
            alt: "A Japanese comic page translated into English",
            caption: "The same page in Japanese and English",
            keep: [19.5, 80.5],
          },
          {
            kind: "still",
            image: translationPopup,
            alt: "The translation of one speech bubble, with buttons to hear it read aloud",
            caption: "Listen to a speech bubble",
            keep: [19.5, 80.5],
          },
          { kind: "still", image: translator, alt: "A line of Japanese translated into English in the Translator", caption: "The Translator", keep: [6.5, 68.5] },
        ],
      },
    ],
  },
  {
    id: "look-back",
    word: "振り返る",
    title: "Look back",
    intro: "How much you read and watch, and what you spend the most time on.",
    features: [
      {
        id: "statistics",
        layout: "under-text",
        docs: ["docs/statistics/"],
        title: "See where your time goes",
        text: "Katari keeps track of the time you spend reading and watching.",
        highlights: [
          "Set a daily goal and see how many days in a row you reach it",
          "Look back at a week, a month, a year or all time",
          "See how long you've spent on a title and how long it will take to finish",
          "Choose which statistics to show and in what order",
        ],
        shots: [
          { kind: "still", image: statistics, alt: "Reading statistics for the last 30 days, with a daily goal", caption: "The last 30 days", keep: [6, 93.3] },
          { kind: "still", image: statisticsYear, alt: "Reading statistics for a year, month by month", caption: "A year, month by month", keep: [21.5, 78] },
          { kind: "still", image: entryActivity, alt: "Time spent on one book", caption: "Time spent on one book", keep: [13, 97] },
          {
            kind: "still",
            image: statisticsCustomize,
            alt: "Settings for the statistics cards, the daily goal and the recaps",
            caption: "Choosing what to show",
            keep: [15.5, 97],
          },
        ],
      },
      {
        id: "recap",
        layout: "strip",
        docs: ["docs/statistics/"],
        title: "Your year in review",
        text: "Each month and each year has a recap that plays like a story.",
        highlights: ["It shows the titles you spent the most time on, your longest streak, and the time of day when you read the most", "On Android, you can share a recap as a picture"],
        shots: [
          { kind: "clip", src: recapClip, poster: recapTop, label: "The recap of a year, page by page", caption: "The recap plays by itself", keep: [6, 96] },
          { kind: "still", image: recapShare, alt: "The recap of a year as a picture to share", caption: "A recap as a picture" },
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
        layout: "under-lead",
        docs: ["docs/install/", "docs/controls/"],
        title: "Katari on your computer",
        text: "The Linux app has the same library, readers and player, designed for a wide window, a mouse and a keyboard.",
        highlights: [
          "In a wide window, books show two pages side by side",
          "You can keep an episode playing in a small window while you do something else",
          "Press ? in a reader or the player to see its keyboard shortcuts",
        ],
        shots: [
          {
            kind: "still",
            image: plannedCapture("desktop-book.png"),
            alt: "A book in Katari for Linux, with two pages side by side",
            caption: "Two pages at a time",
            device: "window",
          },
          {
            kind: "still",
            image: plannedCapture("desktop-pip.png"),
            alt: "An episode playing in the small picture-in-picture window",
            caption: "An episode in a small window",
            device: "picture-in-picture",
          },
          {
            kind: "still",
            image: plannedCapture("desktop-keys.png"),
            alt: "The player's list of keyboard shortcuts",
            caption: "Keyboard shortcuts",
            device: "window",
          },
        ],
      },
      {
        id: "sync",
        layout: "under-lead",
        docs: ["docs/sync/", "docs/sync-server/"],
        title: "Your library on every device",
        text: "Your library, progress and history sync between your devices through a server you run yourself.",
        highlights: [
          "Each device keeps your whole library, so it works offline",
          "The Sync page shows all the devices on your account",
          "Scan a code to link a new device",
          "You can start reading on one device and continue on another",
        ],
        shots: [
          {
            kind: "still",
            image: plannedCapture("sync-desktop.png"),
            alt: "The same library in Katari for Linux",
            caption: "The same library on Linux",
            device: "window",
          },
          {
            kind: "still",
            image: plannedCapture("sync-page.png"),
            alt: "The devices of an account on the Sync page",
            caption: "The Sync page",
            keep: [6, 54],
          },
          {
            kind: "still",
            image: plannedCapture("sync-link-code.png"),
            alt: "A code for linking a new device",
            caption: "Link a device",
            keep: [20.5, 82.5],
          },
          {
            kind: "still",
            image: plannedCapture("sync-handoff.png"),
            alt: "The reader offering to go to the page you reached on another device",
            caption: "Continue where you left off",
            keep: [55.5, 98.4],
          },
        ],
      },
    ],
  },
];
