import { showCover } from "../editor/hero.js";
import { byId, element } from "../localsource/dom.js";
import { plural, wordsFor } from "../localsource/words.js";

/** The titles that are being added, before those the account has, each with how far it is on its cover. */
export class PendingTitles {
  constructor(works, signal) {
    this.works = works;
    this.cells = new Map();
    for (const event of ["change", "progress"]) works.addEventListener(event, () => this.drawSoon(), { signal });
    signal.addEventListener("abort", () => cancelAnimationFrame(this.frame));
  }

  drawSoon() {
    cancelAnimationFrame(this.frame);
    this.frame = requestAnimationFrame(() => this.draw());
  }

  draw() {
    const cells = [...this.works.all]
      .filter((work) => work.isAdding && !work.isHeld && work.isUnfinished)
      .map((work) => this.cell(work));
    const grid = byId("titles");
    const shown = [...grid.querySelectorAll(":scope > .pending")];
    if (cells.length !== shown.length || cells.some((cell, index) => cell !== grid.children[index])) {
      shown.forEach((cell) => cells.includes(cell) || cell.remove());
      grid.prepend(...cells);
    }
    byId("drop-place")?.toggleAttribute("hidden", cells.length > 0);
  }

  cell(work) {
    const { title } = work;
    if (!this.cells.has(work)) {
      const cover = element("span", { className: "cover", attributes: { "aria-hidden": "true" } });
      const name = element("b", { className: "title-name" });
      const about = element("p", { className: "sub" });
      const bar = element("progress", { max: 1, attributes: { "aria-label": "Sending" } });
      const state = element("span");
      const busy = element("span", { className: "busy" }, state, bar);
      const cell = element("li", { className: "pending" }, element("div", { className: "cover-box" }, cover, busy), name, about);
      this.cells.set(work, { cell, cover, name, about, bar, state });
    }
    const { cell, cover, name, about, bar, state } = this.cells.get(work);
    showCover(cover, title);
    name.textContent = title.name;
    about.textContent = plural(title.chapters.length, wordsFor(title.type).counted);
    const files = title.newFiles;
    const bytes = files.reduce((sum, { size }) => sum + size, 0);
    const sent = files.reduce((sum, file) => sum + (file.sha256 ? 1 : file.sent) * file.size, 0);
    bar.hidden = Boolean(work.failure) || sent === 0;
    bar.value = sent / Math.max(bytes, 1);
    state.textContent = work.failure ? "Not added" : sent === 0 ? "Waiting" : `${Math.floor((sent / Math.max(bytes, 1)) * 100)}%`;
    state.classList.toggle("bad", Boolean(work.failure));
    return cell;
  }
}
