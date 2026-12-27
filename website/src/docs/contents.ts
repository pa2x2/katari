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
import update from "../guide/icons/update.svg";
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
          summary: "Which file to download, how Katari updates itself, and what it sends.",
          icon: download,
          related: ["docs/first-steps/", "docs/coming-from-another-app/", "docs/video/"],
        },
        {
          slug: "first-steps",
          title: "First steps",
          summary: "Add extensions, find a title, and add it to your library.",
          icon: explore,
          related: ["docs/extension-stores/", "docs/library-updates/", "docs/comic-reader/", "docs/book-reader/"],
        },
        {
          slug: "coming-from-another-app",
          title: "Coming from another app",
          summary: "Bring your library, reading progress and settings over from Mihon, Aniyomi or LNReader.",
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
          summary: "Check for new chapters, set a schedule, and see why a title was skipped.",
          icon: update,
          related: ["docs/downloads/", "docs/merged-entries/", "docs/troubleshooting/"],
        },
        {
          slug: "downloads",
          title: "Downloads",
          summary: "Keep chapters and episodes on the device, by hand or as they come out.",
          icon: download,
          related: ["docs/library-updates/", "docs/backups-and-storage/", "docs/troubleshooting/"],
        },
        {
          slug: "merged-entries",
          title: "Merged entries",
          summary: "Join the same title from several sources or languages into one.",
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
          summary: "Reading modes, turning pages, and fitting pages to the screen.",
          icon: chromeReaderMode,
          related: ["docs/translation/", "docs/image-enhancement/", "docs/book-reader/"],
        },
        {
          slug: "book-reader",
          title: "Book reader",
          summary: "Text size, fonts and dark mode, search, listening, and hiding repeated text.",
          icon: menuBook,
          related: ["docs/comic-reader/", "docs/translation/", "docs/statistics/"],
        },
        {
          slug: "video",
          title: "Watching video",
          summary: "Change quality or server, get subtitles in your language, skip intros, and watch offline.",
          icon: playCircle,
          related: ["docs/video-enhancement/", "docs/troubleshooting/", "docs/extension-compatibility/"],
        },
        {
          slug: "translation",
          title: "Translation",
          summary: "Translate comic pages as you read or whole chapters ahead, and what each engine costs.",
          icon: translate,
          related: ["docs/comic-reader/", "docs/book-reader/", "docs/backups-and-storage/"],
        },
        {
          slug: "image-enhancement",
          title: "Image enhancement",
          summary: "Make blurry comic pages sharper, on your device or a computer of your own.",
          icon: autoAwesome,
          related: ["docs/comic-reader/", "docs/video-enhancement/", "docs/sync/"],
        },
        {
          slug: "video-enhancement",
          title: "Video enhancement",
          summary: "Make anime sharper as it plays, with Anime4K or your own shaders.",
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
          summary: "Add a store, then install, update and trust extensions.",
          icon: store,
          related: ["docs/extension-compatibility/", "docs/troubleshooting/", "developers/store/"],
        },
        {
          slug: "extension-compatibility",
          title: "Extension compatibility",
          summary: "Which extensions Katari loads, and what to do about one that isn't loaded.",
          icon: extension,
          related: ["docs/extension-stores/", "docs/troubleshooting/", "developers/"],
        },
        {
          slug: "source-migration",
          title: "Moving to another source",
          summary: "Move titles to a new source and keep what you've read.",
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
          summary: "Separate libraries, history and settings in one app.",
          icon: accountCircle,
          related: ["docs/sync/", "docs/backups-and-storage/", "docs/statistics/"],
        },
        {
          slug: "statistics",
          title: "Statistics and recaps",
          summary: "Daily goal, streaks, and your month and year as a story.",
          icon: queryStats,
          related: ["docs/profiles/", "docs/backups-and-storage/"],
        },
        {
          slug: "backups-and-storage",
          title: "Backups and storage",
          summary: "What a backup keeps, where files go, and restoring one.",
          icon: storage,
          related: ["docs/coming-from-another-app/", "docs/profiles/", "docs/local-source/"],
        },
      ],
    },
    {
      title: "Sync",
      pages: [
        {
          slug: "sync",
          title: "Sync",
          summary: "Your library, progress and settings on every device.",
          icon: cloudSync,
          related: ["docs/choosing-what-syncs/", "docs/sync-problems/", "docs/sync-server/"],
        },
        {
          slug: "choosing-what-syncs",
          title: "Choosing what syncs",
          summary: "Keep a setting, a profile or a kind of data on one device.",
          icon: settings,
          related: ["docs/sync/", "docs/sync-problems/", "docs/profiles/"],
        },
        {
          slug: "syncing-your-files",
          title: "Syncing your own files",
          summary: "Read or watch what is in one device's Local source on all your devices.",
          icon: description,
          related: ["docs/local-source/", "docs/sync/", "docs/downloads/"],
        },
        {
          slug: "sync-problems",
          title: "Sync problems",
          summary: "An empty device, devices that disagree, and what each message asks for.",
          icon: syncProblem,
          related: ["docs/sync/", "docs/sync-server/", "docs/troubleshooting/"],
        },
        {
          slug: "sync-server",
          title: "Running a sync server",
          summary: "Set it up with Docker, add people, and keep it updated.",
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
          summary: "Cloudflare checks, missing extensions, video that won't play, stuck downloads, stopped updates, failed installs.",
          icon: help,
          related: ["docs/extension-compatibility/", "docs/library-updates/", "docs/video/", "docs/backups-and-storage/"],
        },
      ],
    },
  ],
};
