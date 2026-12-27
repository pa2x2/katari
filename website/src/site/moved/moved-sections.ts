/**
 * Sections that moved to another page, by their old page and id. A server never sees the part after #, so the old page
 * sends such a link on itself. The list only ever grows: the apps, the sync server and other sites link to sections, and
 * a released app keeps its links. A section that moved twice is written with its last address.
 */
export const movedSections: Record<string, Record<string, string>> = {
  "docs/sync/": {
    keyring: "docs/troubleshooting/#keyring",
    questions: "docs/sync-problems/#questions",
    status: "docs/sync-problems/#status",
  },
  "docs/comic-reader/": {
    "one-title": "docs/controls/#one-title",
    "turning-pages": "docs/controls/#turning-pages",
    "e-ink": "docs/controls/#e-ink",
    tools: "docs/controls/#tools",
  },
  "docs/book-reader/": {
    spacing: "docs/book-reader/#text",
    "one-book": "docs/controls/#one-title",
    "e-ink": "docs/controls/#e-ink",
    tools: "docs/controls/#tools",
    "mouse-and-keys": "docs/controls/#keys",
  },
  "docs/video/": {
    tools: "docs/controls/#tools",
  },
  "docs/image-enhancement/": {
    "auto-enhance": "docs/downloads/#work-on-new",
    "one-series": "docs/downloads/#work-one-series",
    "delete-models": "docs/backups-and-storage/#space",
  },
  "docs/translation/": {
    "auto-translate": "docs/downloads/#work-on-new",
    "one-series": "docs/downloads/#work-one-series",
    metered: "docs/mobile-data/#once",
    "delete-models": "docs/backups-and-storage/#space",
    backups: "docs/backups-and-storage/#left-out",
  },
  "docs/downloads/": {
    network: "docs/mobile-data/",
  },
  "docs/library-updates/": {
    "mobile-data": "docs/mobile-data/",
  },
  "docs/choosing-what-syncs/": {
    networks: "docs/mobile-data/",
  },
  "docs/backups-and-storage/": {
    "automatic-closed": "docs/troubleshooting/#background",
    "drive-keyring": "docs/troubleshooting/#keyring",
  },
  "docs/statistics/": {
    tab: "docs/first-steps/#tabs",
  },
  "developers/": {
    trust: "developers/not-loaded/",
  },
  "developers/source/": {
    "single-titles": "developers/chapter-lists/#single-titles",
    locked: "developers/chapter-lists/#locked",
    groups: "developers/chapter-lists/#groups",
    "chapter-parts": "developers/chapter-lists/#chapter-parts",
    merged: "developers/chapter-lists/#merged",
    moving: "developers/changes/#moving",
    filters: "developers/filters/",
    network: "developers/requests/#network",
    "sign-in": "developers/requests/#sign-in",
    services: "developers/requests/#services",
  },
  "developers/media/": {
    books: "developers/books/",
    html: "developers/book-reference/#html",
    "book-catalog": "developers/book-reference/#book-catalog",
  },
  "developers/capabilities/": {
    "web-pages": "developers/web-pages/",
  },
};
