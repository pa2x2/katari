import { ChapterList } from "../editor/chapter-list.js";
import { ChapterPanel } from "../editor/chapter-panel.js";
import { Downloads } from "../editor/downloads.js";
import { byId } from "../localsource/dom.js";

/**
 * What the server wrote for the chapters of the title that is open. It is taken out of the page, and each title that is
 * opened gets a copy of its own, so that nothing of the one before is left in it.
 */
export function takeChapterParts() {
  const [chapters, panel] = ["chapters", "panel"].map(byId);
  chapters.remove();
  panel.remove();
  chapters.hidden = false;
  return { chapters, panel };
}

/** The title whose chapters are shown under its `row`, where they are changed as on its own page once it is added. */
export class OpenDraft {
  constructor(work, row, { parts, api, signal }) {
    this.work = work;
    this.closing = new AbortController();
    this.chapters = parts.chapters.cloneNode(true);
    this.side = parts.panel.cloneNode(true);
    row.element.append(this.chapters);
    document.querySelector("main").append(this.side);
    const { title } = work;
    const until = AbortSignal.any([signal, this.closing.signal]);
    const downloads = new Downloads(title, api, until);
    this.panel = new ChapterPanel(title, downloads, until);
    this.list = new ChapterList(title, this.panel, downloads, until);
  }

  draw() {
    this.list.draw();
    this.panel.draw();
  }

  /** Resolves once the browser's history is back at the page itself, for another to take its place. */
  async closeChapter() {
    if (!this.panel.isOpen) return;
    const isBack = new Promise((then) => window.addEventListener("popstate", then, { once: true }));
    this.panel.close();
    await isBack;
  }

  close() {
    this.panel.close();
    this.closing.abort();
    this.chapters.remove();
    this.side.remove();
  }
}
