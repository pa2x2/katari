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
          summary: "Connect Katari to a service, and its titles show like those of any other source.",
          icon: extension,
          related: ["developers/first-extension/", "developers/project/", "docs/extension-compatibility/"],
        },
        {
          slug: "first-extension",
          title: "Your first extension",
          summary: "Go from an empty folder to a source that opens a chapter in Katari.",
          icon: rocketLaunch,
          related: ["developers/project/", "developers/source/", "developers/not-loaded/"],
        },
        {
          slug: "project",
          title: "Set up a project",
          summary: "Copy the files of a working project, change the names, and write your source.",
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
          summary: "Write what every source needs: its titles and their chapters.",
          icon: editNote,
          related: ["developers/filters/", "developers/media/", "developers/video/"],
        },
        {
          slug: "chapter-lists",
          title: "When chapters aren't one plain list",
          summary: "Say how a title's chapters are arranged, and Katari shows them the same way.",
          icon: formatListNumbered,
          related: ["developers/source/", "developers/fields/"],
        },
        {
          slug: "requests",
          title: "Requests and sign-in",
          summary: "Load what a service sends with Katari's own client.",
          icon: link,
          related: ["developers/web-pages/", "developers/source/"],
        },
        {
          slug: "filters",
          title: "Filters",
          summary: "Let people narrow a search by whatever the service's own search takes.",
          icon: filterList,
          related: ["developers/source/", "developers/capabilities/"],
        },
        {
          slug: "feeds",
          title: "Feeds",
          summary: "Offer the feeds a service has of its own, such as what someone follows there.",
          icon: newsmode,
          related: ["developers/filters/", "developers/source/", "developers/capabilities/"],
        },
        {
          slug: "media",
          title: "Comics",
          summary: "Give the comic reader a chapter's pages.",
          icon: autoStories,
          related: ["developers/books/", "developers/video/", "developers/source/"],
        },
        {
          slug: "books",
          title: "Novels and books",
          summary: "Give the book reader a novel's chapter or a whole book.",
          icon: textFields,
          related: ["developers/book-reference/", "developers/chapter-lists/", "developers/media/"],
        },
        {
          slug: "video",
          title: "Video",
          summary: "Give the player an episode or a film, with the choices there are.",
          icon: subtitles,
          related: ["developers/media/", "developers/capabilities/"],
        },
        {
          slug: "capabilities",
          title: "Settings and extra features",
          summary: "Let a source do more than list titles and open them.",
          icon: tune,
          related: ["developers/store/", "developers/source/"],
        },
        {
          slug: "web-pages",
          title: "Services that need a browser",
          summary: "Load a service's pages in a hidden web view when they only work with their scripts running.",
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
          summary: "Put your extensions where people add them once and get every update.",
          icon: publicIcon,
          related: ["developers/project/", "docs/extension-stores/"],
        },
        {
          slug: "changes",
          title: "When the service or your source changes",
          summary: "Keep people's libraries working when something has to change.",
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
          summary: "Look up everything a source can say about a title and a chapter.",
          icon: description,
          related: ["developers/source/", "developers/chapter-lists/"],
        },
        {
          slug: "book-reference",
          title: "Book reference",
          summary: "Look up what a novel's HTML may contain, and every field of a book.",
          icon: menuBook,
          related: ["developers/books/"],
        },
        {
          slug: "not-loaded",
          title: "When an extension doesn't load",
          summary: "Find the label or message Katari shows, and what to change so that it loads.",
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
          summary: "See what each release of the SDK changed, newest first.",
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
