import arrowUpward from "../guide/icons/arrow_upward.svg";
import autoStories from "../guide/icons/auto_stories.svg";
import code from "../guide/icons/code.svg";
import description from "../guide/icons/description.svg";
import editNote from "../guide/icons/edit_note.svg";
import error from "../guide/icons/error.svg";
import extension from "../guide/icons/extension.svg";
import filterList from "../guide/icons/filter_list.svg";
import formatListNumbered from "../guide/icons/format_list_numbered.svg";
import language from "../guide/icons/language.svg";
import link from "../guide/icons/link.svg";
import menuBook from "../guide/icons/menu_book.svg";
import newsmode from "../guide/icons/newsmode.svg";
import publicIcon from "../guide/icons/public.svg";
import rocketLaunch from "../guide/icons/rocket_launch.svg";
import subtitles from "../guide/icons/subtitles.svg";
import swapHoriz from "../guide/icons/swap_horiz.svg";
import textFields from "../guide/icons/text_fields.svg";
import tune from "../guide/icons/tune.svg";
import type { Manual } from "../guide/contents.ts";
import { sdk } from "./sdk.ts";

/** Writing extensions with the Katari SDK, in the order a first extension is built. */
export const developers: Manual = {
  id: "developers",
  name: "Developers",
  titleSuffix: "Katari developer docs",
  base: "developers/",
  badge: `SDK ${sdk.version}`,
  links: [
    { label: "Using Katari", path: "docs/" },
    { label: "Extension compatibility", path: "docs/extension-compatibility/" },
  ],
  groups: [
    {
      title: "Start",
      pages: [
        {
          slug: "",
          title: "How extensions work",
          summary: "What an extension is, what Katari checks before loading one, and SDK versions.",
          icon: extension,
          related: ["developers/first-extension/", "developers/project/", "docs/extension-compatibility/"],
        },
        {
          slug: "first-extension",
          title: "Your first extension",
          summary: "From an empty folder to a source that opens a chapter in Katari.",
          icon: rocketLaunch,
          related: ["developers/project/", "developers/source/", "developers/not-loaded/"],
        },
        {
          slug: "project",
          title: "Set up a project",
          summary: "Gradle files, the manifest, and version numbers.",
          icon: code,
          related: ["developers/source/", "developers/store/", "developers/sdk-changelog/"],
        },
      ],
    },
    {
      title: "Write a source",
      pages: [
        {
          slug: "source",
          title: "Lists, details and chapters",
          summary: "What every source answers: which titles there are, what one is about, and its chapters.",
          icon: editNote,
          related: ["developers/filters/", "developers/media/", "developers/video/"],
        },
        {
          slug: "chapter-lists",
          title: "Volumes, locks, seasons and films",
          summary: "For titles whose chapters aren't one plain list.",
          icon: formatListNumbered,
          related: ["developers/source/", "developers/fields/"],
        },
        {
          slug: "requests",
          title: "Requests and sign-in",
          summary: "Headers, limits, errors, JSON, and pages that need an account.",
          icon: link,
          related: ["developers/web-pages/", "developers/source/"],
        },
        {
          slug: "filters",
          title: "Filters",
          summary: "Search controls, saved presets, dates and options from the site.",
          icon: filterList,
          related: ["developers/source/", "developers/capabilities/"],
        },
        {
          slug: "feeds",
          title: "Feeds",
          summary: "Feeds a source pages itself: new releases, follows and feeds with filters.",
          icon: newsmode,
          related: ["developers/filters/", "developers/source/", "developers/capabilities/"],
        },
        {
          slug: "media",
          title: "Comics",
          summary: "A chapter's pages, scrambled images and music.",
          icon: autoStories,
          related: ["developers/books/", "developers/video/", "developers/source/"],
        },
        {
          slug: "books",
          title: "Novels and books",
          summary: "A novel's chapter, its pictures and styles, or a whole EPUB or PDF.",
          icon: textFields,
          related: ["developers/book-reference/", "developers/chapter-lists/", "developers/media/"],
        },
        {
          slug: "video",
          title: "Video",
          summary: "Streams, servers, subtitles, audio tracks and skip markers for the player.",
          icon: subtitles,
          related: ["developers/media/", "developers/capabilities/"],
        },
        {
          slug: "capabilities",
          title: "Settings and extra features",
          summary: "Settings, related titles, opening the site's links and more.",
          icon: tune,
          related: ["developers/store/", "developers/source/"],
        },
        {
          slug: "web-pages",
          title: "Sites that need scripts",
          summary: "Load a page in a web view when a plain request isn't enough.",
          icon: language,
          related: ["developers/requests/", "developers/video/"],
        },
      ],
    },
    {
      title: "Publish",
      pages: [
        {
          slug: "store",
          title: "Publish an extension store",
          summary: "Sign your extensions and list them where Katari can find them.",
          icon: publicIcon,
          related: ["developers/project/", "docs/extension-stores/"],
        },
        {
          slug: "changes",
          title: "When the site or your source changes",
          summary: "Keep people's libraries when addresses, names or sources change.",
          icon: swapHoriz,
          related: ["developers/source/", "developers/fields/", "developers/chapter-lists/"],
        },
      ],
    },
    {
      title: "Look up",
      pages: [
        {
          slug: "fields",
          title: "Title and chapter fields",
          summary: "Everything a title and a chapter can say, and what happens when it is left out.",
          icon: description,
          related: ["developers/source/", "developers/chapter-lists/"],
        },
        {
          slug: "book-reference",
          title: "Book reference",
          summary: "The HTML, styles and limits of a novel, and the classes of a book.",
          icon: menuBook,
          related: ["developers/books/"],
        },
        {
          slug: "not-loaded",
          title: "When an extension doesn't load",
          summary: "What each message in Katari means and how to fix it.",
          icon: error,
          related: ["developers/project/", "docs/extension-compatibility/"],
        },
      ],
    },
    {
      title: "SDK releases",
      // The changelog, then one guide for each SDK release that older extensions or older Katari can't load, newest first.
      pages: [
        {
          slug: "sdk-changelog",
          title: "SDK changelog",
          summary: "What each SDK release added, changed and removed.",
          icon: description,
          related: ["developers/upgrade/5.3/", "developers/project/"],
        },
        {
          slug: "upgrade/5.3",
          title: "Upgrade to SDK 5.3",
          summary: "Move a 5.2 extension to 5.3 to ask the user for a setting the source needs.",
          icon: arrowUpward,
          related: ["developers/sdk-changelog/", "developers/capabilities/", "developers/requests/"],
        },
        {
          slug: "upgrade/5.2",
          title: "Upgrade to SDK 5.2",
          summary: "Move a 5.1 extension to 5.2 to say more about titles and chapters.",
          icon: arrowUpward,
          related: ["developers/sdk-changelog/", "developers/source/", "developers/capabilities/"],
        },
        {
          slug: "upgrade/5.1",
          title: "Upgrade to SDK 5.1",
          summary: "Move a 5.0 extension to 5.1 for feeds and sign-in.",
          icon: arrowUpward,
          related: ["developers/sdk-changelog/", "developers/feeds/", "developers/source/"],
        },
        {
          slug: "upgrade/5.0",
          title: "Upgrade to SDK 5.0",
          summary: "Rebuild an SDK 4.x extension: building values without copy, and the book classes that left the SDK.",
          icon: arrowUpward,
          related: ["developers/sdk-changelog/", "developers/video/", "developers/books/"],
        },
        {
          slug: "upgrade/4.0",
          title: "Upgrade to SDK 4.0",
          summary: "Rebuild an SDK 3.x extension: the new version and the book classes' new package.",
          icon: arrowUpward,
          related: ["developers/sdk-changelog/", "developers/books/"],
        },
        {
          slug: "upgrade/3.0",
          title: "Upgrade to SDK 3.0",
          summary: "Rebuild an SDK 2.x extension: what to change and what to check.",
          icon: arrowUpward,
          related: ["developers/sdk-changelog/", "developers/source/", "developers/books/"],
        },
      ],
    },
  ],
};
