import { ask, askPartName, choose, confirmDeletion } from "../localsource/dialogs.js";
import { button, byId, element, icon, pickFiles } from "../localsource/dom.js";
import { dateText, plural, sizeText, trackTexts, wordsFor } from "../localsource/words.js";
import { nameOf } from "../title/file-names.js";
import { isWide } from "./picture-window.js";
import { Reordering } from "./reordering.js";

/** The title's chapters in reading order under the parts they are in, to be opened, moved, and changed together. */
export class ChapterList {
  constructor(title, panel, downloads, signal) {
    this.title = title;
    this.signal = signal;
    this.panel = panel;
    this.list = byId("chapter-list");
    this.selected = new Set();
    // The rows on the page by their chapter's file, each with what it was drawn from
    this.rows = new Map();
    // Whether the still at an address is a wide one, of those the browser has loaded
    this.wideStills = new Map();
    this.reordering = new Reordering(this.list, (paths, before, part) => this.move(paths, before, part), this.selected);

    byId("sort-by-name").addEventListener("click", () => {
      this.wasMoved = false;
      title.sortByName();
    });
    byId("number-in-order").addEventListener("click", () => this.numberInOrder());
    byId("select-chapters").addEventListener("click", () => {
      this.isSelecting = true;
      title.redraw();
      byId("chapters").scrollIntoView({ block: "nearest" });
    });
    byId("clear-selection").addEventListener("click", () => this.endSelection(this.chosen[0]?.file));
    byId("select-all").addEventListener("click", () => this.select(title.chapters.map(({ file }) => file)));
    byId("renumber").addEventListener("click", () => this.renumber());
    byId("move-to-part").addEventListener("click", () => this.moveToPart());
    byId("download-chapters").addEventListener("click", () => downloads.chapters(this.chosen));
    byId("delete-chapters").addEventListener("click", () => this.deleteSelected());
  }

  get chosen() {
    return this.title.chapters.filter(({ file }) => this.selected.has(file));
  }

  select(paths) {
    this.selected.clear();
    paths.forEach((path) => this.selected.add(path));
    this.title.redraw();
  }

  /** Selects nothing, and goes on at the row of the chapter at `path` instead of in the bar, which is gone then. */
  endSelection(path) {
    this.isSelecting = false;
    this.select([]);
    this.title.addEventListener("change", () => {
      const row = this.rows.get(path)?.element.querySelector(".chapter-body");
      (row ?? byId("chapters-heading")).focus({ preventScroll: Boolean(row) });
    }, { once: true, signal: this.signal });
  }

  toggle(path, isRange) {
    const paths = this.title.chapters.map(({ file }) => file);
    const [from, to] = [paths.indexOf(this.lastToggled), paths.indexOf(path)].sort((a, b) => a - b);
    const isSelected = !this.selected.has(path);
    const toggled = isRange && from >= 0 ? paths.slice(from, to + 1) : [path];
    toggled.forEach((each) => (isSelected ? this.selected.add(each) : this.selected.delete(each)));
    this.lastToggled = path;
    this.title.redraw();
  }

  move(paths, before, part) {
    this.wasMoved = true;
    this.title.moveChapters(paths, before, part);
    const chapter = this.title.chapter(paths[0]);
    const place = this.title.chapters.indexOf(chapter) + 1;
    byId("moved").textContent =
      [`${chapterName(this.title, chapter)} is ${place} of ${this.title.chapters.length}`, part].filter(Boolean).join(", in ");
  }

  async moveToPart() {
    const paths = this.chosen.map(({ file }) => file);
    const options = [...this.title.parts, ""].map((part) => ({ label: part || "No part", value: () => part }));
    const pick = await choose("Move to part", [...options, { label: "New part…", value: askPartName }]);
    const part = await pick?.();
    if (part === undefined) return;
    this.wasMoved = true;
    this.title.moveToPart(paths, part);
    this.endSelection(paths[0]);
  }

  async renumber() {
    const paths = this.chosen.map(({ file }) => file);
    const field = element("input", {
      type: "number",
      className: "in",
      id: "first-number",
      value: "1",
      step: "any",
      required: true,
    });
    const first = await ask({
      heading: `Renumber ${this.counted(paths.length)}`,
      text: "Each one after the first gets the next number.",
      content: [element("label", { className: "lbl", htmlFor: field.id }, "First number"), field],
      confirm: "Renumber",
      read: () => field.valueAsNumber,
    });
    if (first === undefined) return;
    this.title.changeChapters(paths, (_, index) => ({ number: String(first + index) }));
    this.endSelection(paths[0]);
  }

  /** Gives each part's chapters the numbers they have between them, in the order they are in now. */
  numberInOrder() {
    for (const part of runsOf(this.title.chapters)) {
      const numbered = part.filter(({ number }) => number !== undefined);
      const numbers = numbered.map(({ number }) => String(number)).sort((a, b) => valueOf(a) - valueOf(b));
      this.title.changeChapters(numbered.map(({ file }) => file), (_, index) => ({ number: numbers[index] }));
    }
    this.wasMoved = false;
  }

  async deleteSelected() {
    const paths = this.chosen.map(({ file }) => file);
    const files = this.title.filesOfChapters(paths);
    if (!(await confirmDeletion(this.title, files, this.counted(paths.length)))) return;
    if (paths.includes(this.panel.file)) this.panel.close();
    const last = this.title.chapters.findLastIndex(({ file }) => paths.includes(file));
    this.endSelection(this.title.chapters[last + 1]?.file);
    this.title.removeChapters(paths);
  }

  counted(count) {
    return plural(count, wordsFor(this.title.type).counted);
  }

  draw() {
    const { chapters, type, arrangement, isListed } = this.title;
    byId("chapters-heading").textContent = this.isOneFile ? "File" : this.counted(chapters.length);
    byId("select-chapters").hidden = chapters.length < 2;
    byId("sort-by-name").hidden = !isListed || !arrangement || chapters.length < 2;
    byId("no-chapters").hidden = chapters.length > 0;
    byId("no-chapters").textContent = arrangement ? wordsFor(type).none : "Sorting the files…";

    const paths = new Set(chapters.map(({ file }) => file));
    this.selected.forEach((path) => paths.has(path) || this.selected.delete(path));
    const isSelecting = this.isSelecting || this.selected.size > 0;
    this.list.classList.toggle("selecting", isSelecting);
    byId("selection").hidden = !isSelecting;
    byId("selection-count").textContent = `${this.selected.size} selected`;
    ["renumber", "move-to-part", "download-chapters", "delete-chapters"].forEach((id) => (byId(id).disabled = this.selected.size === 0));
    byId("out-of-order").hidden = !this.wasMoved || runsOf(chapters).every(isInOrder);
    this.drawRows();
  }

  /** Whether the title is one file, which then stands for itself. */
  get isOneFile() {
    const { chapters, parts } = this.title;
    return chapters.length === 1 && parts.length === 0;
  }

  drawRows() {
    const { chapters, parts } = this.title;
    const hasStills = chapters.some(({ preview }) => preview);
    this.shapeStills();
    this.list.classList.toggle("unnumbered", chapters.every(({ number }) => number === undefined));
    const rows = new Map();
    const shown = [];
    for (const run of runsOf(chapters)) {
      if (parts.length > 0) shown.push(this.partHeading(run));
      for (const chapter of run) {
        const row = this.rowOf(chapter, hasStills);
        rows.set(chapter.file, row);
        shown.push(row.element);
      }
    }
    this.rows = rows;
    const now = [...this.list.children];
    if (now.length === shown.length && now.every((child, index) => child === shown[index])) return;
    // Drawing a row again, or in another place, loses the focus of what is in it
    const focused = this.list.contains(document.activeElement) && document.activeElement;
    this.list.replaceChildren(...shown);
    if (!focused) return;
    const row = rows.get(focused.closest("li").dataset.file)?.element;
    (focused.type === "checkbox" ? row?.querySelector("input") : row?.querySelector(`.${focused.className}`))?.focus();
  }

  /** Gives every row the shape most stills have, for the names to line up. An episode's is a frame, others are covers. */
  shapeStills() {
    const known = this.title.chapters
      .map(({ preview }) => preview && this.wideStills.get(this.title.pictureAddress(preview)))
      .filter((wide) => wide !== undefined);
    const isMostlyWide = known.length > 0 ? known.filter(Boolean).length * 2 > known.length : this.title.type === "ANIME";
    this.list.classList.toggle("wide-stills", isMostlyWide);
  }

  partHeading(run) {
    const [{ group }] = run;
    return element(
      "li",
      { className: "part", attributes: { "data-part": group ?? "" } },
      element("b", {}, group ?? "No part"),
      element("span", { className: "sub" }, this.counted(run.length)),
    );
  }

  /** The row of `chapter`: the one there is where it still says the same. */
  rowOf(chapter, hasStills) {
    const file = this.title.files.get(chapter.file);
    const isOpen = this.panel.file === chapter.file;
    const isSelected = this.selected.has(chapter.file);
    const still = chapter.preview && this.title.pictureAddress(chapter.preview);
    const state = stateOf(file);
    const { isOneFile } = this;
    const signature = JSON.stringify([chapter, isOpen, isSelected, hasStills, still, state, isOneFile, this.title.type, file?.modifiedAt, file?.size]);
    const before = this.rows.get(chapter.file);
    if (before?.signature === signature) return before;

    const name = isOneFile ? nameOf(chapter.file) : chapterName(this.title, chapter);
    const size = file ? sizeText(file.size) : "";
    const row = element(
      "li",
      {
        className: ["chapter", isOpen && "open", isSelected && "selected"].filter(Boolean).join(" "),
        attributes: { "data-file": chapter.file },
      },
      !isOneFile && this.controls(chapter.file, name, isSelected),
      element(
        "button",
        {
          type: "button",
          className: "chapter-body",
          attributes: { "aria-expanded": String(isOpen) },
          on: { click: () => this.panel.open(chapter.file) },
        },
        isOneFile
          ? icon(wordsFor(this.title.type).icon)
          : element("span", { className: "number" }, chapter.number === undefined ? "" : String(chapter.number)),
        hasStills && element("span", { className: "still-picture" }, still && element("img", {
          src: still,
          alt: "",
          loading: "lazy",
          on: {
            load: ({ target }) => {
              this.wideStills.set(still, isWide(target));
              this.shapeStills();
            },
            error: (event) => event.target.remove(),
          },
        })),
        element(
          "span",
          { className: "chapter-text" },
          element("b", {}, name, chapter.filler && element("span", { className: "tag muted" }, "filler")),
          isOneFile && element("span", { className: "sub" }, [size, dateText(chapter, file)].filter(Boolean).join(" · ")),
        ),
        trackTexts(chapter).map((text) => element("span", { className: "tag muted tracks-tag" }, text)),
        state && element("span", { className: `state ${state.kind}`, title: state.about ?? "" }, stateContent(state)),
        !isOneFile && element("span", { className: "sub size" }, size),
      ),
      isOneFile && button("Replace…", "bt t", () => pickFiles("pick-files", ([picked]) => this.title.replaceChapter(chapter.file, picked))),
    );
    return { signature, element: row };
  }

  /** What a row shows under the pointer, and while chapters are selected: its checkbox and its handle. */
  controls(path, name, isSelected) {
    const checkbox = element("input", {
      type: "checkbox",
      checked: isSelected,
      attributes: { "aria-label": `Select ${name}` },
      on: { click: (event) => this.toggle(path, event.shiftKey) },
    });
    const handle = button("", "handle", undefined, {
      "aria-label": `Move ${name}`,
      title: "Drag to move, or use the arrow keys",
    });
    handle.append(icon("handle"));
    return element("span", { className: "row-controls" }, element("label", { className: "choose" }, checkbox), handle);
  }

  /** Follows how far a chapter's file has been sent, without drawing its row again. */
  progressed() {
    for (const [path, row] of this.rows) {
      const state = stateOf(this.title.files.get(path));
      const shown = state?.kind === "sending" && row.element.querySelector(".state.sending");
      if (shown) shown.textContent = percent(this.title.files.get(path));
    }
  }
}

/** What is shown of a chapter as its name, also while the person has cleared the field for it. */
export const chapterName = (title, chapter) =>
  chapter.name || title.arrangement?.named.find(({ file }) => file === chapter.file)?.name || nameOf(chapter.file);

const percent = (file) => `${Math.floor(file.sent * 100)}%`;

/** Where the chapter's file is, unless it is where it belongs and has been: on the server. */
function stateOf(file) {
  if (!file) return { kind: "bad", text: "Not on the server", about: "The title lists this file, but it isn't there" };
  if (file.sender) return { kind: "waiting", text: "On the way", about: `${file.sender} hasn't sent it yet` };
  if (!file.isNew) return undefined;
  if (file.sha256) return undefined;
  if (file.problem) return { kind: "bad", text: "Not sent", about: file.problem };
  return file.upload ? { kind: "sending", file } : { kind: "waiting", text: "Waiting" };
}

function stateContent({ kind, text, file }) {
  return kind === "sending" ? percent(file) : text;
}

/** The chapters in runs of those in the same part, as they are read. */
function runsOf(chapters) {
  const runs = [];
  for (const chapter of chapters) {
    const last = runs.at(-1);
    if (last && (last[0].group ?? "") === (chapter.group ?? "")) last.push(chapter);
    else runs.push([chapter]);
  }
  return runs;
}

/** What a chapter's number counts as beside others: 12a lies between 12 and 13. NaN for what the server takes for none. */
export function valueOf(number) {
  const [, digits, letter] = /^(-?\d+(?:\.\d+)?)([a-z]?)$/i.exec(number.trim()) ?? [];
  return digits === undefined ? NaN : Number(digits) + (letter ? (letter.toLowerCase().charCodeAt(0) - 96) / 100 : 0);
}

function isInOrder(chapters) {
  const values = chapters.filter(({ number }) => number !== undefined).map(({ number }) => valueOf(String(number)));
  return values.every((value, index) => index === 0 || values[index - 1] <= value);
}
