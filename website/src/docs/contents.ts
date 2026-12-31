import accountCircle from "../guide/icons/account_circle.svg";
import autoAwesome from "../guide/icons/auto_awesome.svg";
import callMerge from "../guide/icons/call_merge.svg";
import chromeReaderMode from "../guide/icons/chrome_reader_mode.svg";
import cloudSync from "../guide/icons/cloud_sync.svg";
import compareArrows from "../guide/icons/compare_arrows.svg";
import description from "../guide/icons/description.svg";
import dns from "../guide/icons/dns.svg";
import download from "../guide/icons/download.svg";
import explore from "../guide/icons/explore.svg";
import extension from "../guide/icons/extension.svg";
import folder from "../guide/icons/folder.svg";
import hd from "../guide/icons/hd.svg";
import help from "../guide/icons/help.svg";
import menuBook from "../guide/icons/menu_book.svg";
import playCircle from "../guide/icons/play_circle.svg";
import queryStats from "../guide/icons/query_stats.svg";
import settingsBackupRestore from "../guide/icons/settings_backup_restore.svg";
import storage from "../guide/icons/storage.svg";
import settings from "../guide/icons/settings.svg";
import store from "../guide/icons/store.svg";
import syncProblem from "../guide/icons/sync_problem.svg";
import translate from "../guide/icons/translate.svg";
import tune from "../guide/icons/tune.svg";
import update from "../guide/icons/update.svg";
import wifi from "../guide/icons/wifi.svg";
import type { Manual } from "../guide/contents.ts";

/** Help with setting up and using Katari, in reading order. The app links into these pages, so their slugs stay. */
export const docs: Manual = {
  id: "docs",
  name: "Docs",
  titleSuffix: "Katari docs",
  base: "docs/",
  links: [{ label: "Writing an extension? Developers", path: "developers/" }],
  groups: [
    {
      title: "Get started",
      pages: [
        {
          slug: "install",
          title: "Install and updates",
          summary: "Install Katari on your phone or computer, and keep it up to date.",
          icon: download,
          related: ["docs/first-steps/", "docs/coming-from-another-app/", "docs/video/"],
        },
        {
          slug: "first-steps",
          title: "First steps",
          summary: "Find something to read or watch, and add it to your library.",
          icon: explore,
          related: ["docs/extension-stores/", "docs/library-updates/", "docs/comic-reader/", "docs/book-reader/"],
        },
        {
          slug: "coming-from-another-app",
          title: "Coming from another app",
          summary: "Move to Katari from Mihon or another app without losing your library or what you've read.",
          icon: settingsBackupRestore,
          related: ["docs/backups-and-storage/", "docs/extension-stores/", "docs/extension-compatibility/"],
        },
      ],
    },
    {
      title: "Library",
      pages: [
        {
          slug: "library-updates",
          title: "Library updates",
          summary: "Check your library for new chapters, and find out why a title was skipped.",
          icon: update,
          related: ["docs/downloads/", "docs/merged-entries/", "docs/troubleshooting/"],
        },
        {
          slug: "downloads",
          title: "Downloads",
          summary: "Read and watch without an internet connection.",
          icon: download,
          related: ["docs/library-updates/", "docs/mobile-data/", "docs/troubleshooting/"],
        },
        {
          slug: "merged-entries",
          title: "Merged entries",
          summary: "Combine versions of a title from several sources or languages into one entry.",
          icon: callMerge,
          related: ["docs/source-migration/", "docs/library-updates/"],
        },
      ],
    },
    {
      title: "Reading and watching",
      pages: [
        {
          slug: "comic-reader",
          title: "Comic reader",
          summary: "Choose how comics open, how pages fit the screen and what they look like.",
          icon: chromeReaderMode,
          related: ["docs/controls/", "docs/translation/", "docs/image-enhancement/"],
        },
        {
          slug: "book-reader",
          title: "Book reader",
          summary: "Make books comfortable to read, search their text or listen to them.",
          icon: menuBook,
          related: ["docs/controls/", "docs/translation/", "docs/statistics/"],
        },
        {
          slug: "video",
          title: "Watching video",
          summary: "Choose the quality, language and subtitles you want.",
          icon: playCircle,
          related: ["docs/controls/", "docs/video-enhancement/", "docs/troubleshooting/"],
        },
        {
          slug: "controls",
          title: "Reader and player controls",
          summary: "Change settings, turn pages and rearrange buttons while you read or watch.",
          icon: tune,
          related: ["docs/comic-reader/", "docs/book-reader/", "docs/video/"],
        },
        {
          slug: "translation",
          title: "Translation",
          summary: "Read in languages you don't know.",
          icon: translate,
          related: ["docs/comic-reader/", "docs/book-reader/", "docs/backups-and-storage/"],
        },
        {
          slug: "image-enhancement",
          title: "Image enhancement",
          summary: "Make blurry or small comic pages sharper.",
          icon: autoAwesome,
          related: ["docs/comic-reader/", "docs/video-enhancement/", "docs/sync/"],
        },
        {
          slug: "video-enhancement",
          title: "Video enhancement",
          summary: "Make anime look sharper while you watch.",
          icon: hd,
          related: ["docs/video/", "docs/image-enhancement/"],
        },
      ],
    },
    {
      title: "Extensions and sources",
      pages: [
        {
          slug: "extension-stores",
          title: "Extension stores",
          summary: "Install the extensions that your titles come from, and keep them updated.",
          icon: store,
          related: ["docs/extension-compatibility/", "docs/troubleshooting/", "developers/store/"],
        },
        {
          slug: "extension-compatibility",
          title: "Extension compatibility",
          summary: "Find out which extensions work, and what to do if Katari doesn't load one.",
          icon: extension,
          related: ["docs/extension-stores/", "docs/troubleshooting/", "developers/"],
        },
        {
          slug: "source-migration",
          title: "Moving to another source",
          summary: "Move titles to another source without losing what you've read.",
          icon: compareArrows,
          related: ["docs/merged-entries/", "docs/extension-stores/"],
        },
        {
          slug: "local-source",
          title: "Local source",
          summary: "Open your own files in Katari.",
          icon: folder,
          related: ["docs/syncing-your-files/", "docs/backups-and-storage/"],
        },
      ],
    },
    {
      title: "Profiles and your data",
      pages: [
        {
          slug: "profiles",
          title: "Profiles",
          summary: "Keep separate libraries in one app, for example one for each person.",
          icon: accountCircle,
          related: ["docs/sync/", "docs/backups-and-storage/", "docs/statistics/"],
        },
        {
          slug: "statistics",
          title: "Statistics and recaps",
          summary: "See how much you read and watch, and set a daily goal.",
          icon: queryStats,
          related: ["docs/profiles/", "docs/backups-and-storage/"],
        },
        {
          slug: "backups-and-storage",
          title: "Backups and storage",
          summary: "Back up your library, and choose where Katari stores its files.",
          icon: storage,
          related: ["docs/coming-from-another-app/", "docs/profiles/", "docs/local-source/"],
        },
        {
          slug: "mobile-data",
          title: "Wi-Fi and mobile data",
          summary: "Choose what waits for Wi-Fi and what can use mobile data.",
          icon: wifi,
          related: ["docs/downloads/", "docs/library-updates/", "docs/choosing-what-syncs/"],
        },
      ],
    },
    {
      title: "Sync",
      pages: [
        {
          slug: "sync",
          title: "Sync",
          summary: "Have the same library and progress on all your devices.",
          icon: cloudSync,
          related: ["docs/choosing-what-syncs/", "docs/sync-problems/", "docs/sync-server/"],
        },
        {
          slug: "choosing-what-syncs",
          title: "Choosing what syncs",
          summary: "Keep something on one device only, or change when it syncs.",
          icon: settings,
          related: ["docs/sync/", "docs/sync-problems/", "docs/profiles/"],
        },
        {
          slug: "syncing-your-files",
          title: "Syncing your own files",
          summary: "Add a file on one device, then read or watch it on all of them.",
          icon: description,
          related: ["docs/local-source/", "docs/sync/", "docs/downloads/"],
        },
        {
          slug: "sync-problems",
          title: "Sync problems",
          summary: "Find out why a device is empty or out of date, and fix it.",
          icon: syncProblem,
          related: ["docs/sync/", "docs/sync-server/", "docs/troubleshooting/"],
        },
        {
          slug: "sync-server",
          title: "Running a sync server",
          summary: "Set up and maintain the server that your devices sync through.",
          icon: dns,
          related: ["docs/sync/"],
        },
      ],
    },
    {
      title: "Help",
      boxed: true,
      pages: [
        {
          slug: "troubleshooting",
          title: "Troubleshooting",
          summary: "Find the message or problem you're seeing, and how to fix it.",
          icon: help,
          related: ["docs/extension-compatibility/", "docs/library-updates/", "docs/video/", "docs/backups-and-storage/"],
        },
      ],
    },
  ],
};
