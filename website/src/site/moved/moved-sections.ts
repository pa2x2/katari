/**
 * Sections that moved to another page, by their old page and id. A server never sees the part after #, so the old page
 * sends such a link on itself. The list only ever grows: the apps, the sync server and other sites link to sections, and
 * a released app keeps its links. A section that moved twice is written with its last address.
 */
export const movedSections: Record<string, Record<string, string>> = {
  "docs/sync/": {
    questions: "docs/sync-problems/#questions",
    status: "docs/sync-problems/#status",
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
