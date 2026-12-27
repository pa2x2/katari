import { button, byId, element, icon } from "../localsource/dom.js";
import { capitalized, dateText, plural, trackTexts, wordsFor } from "../localsource/words.js";
import { ask, askPartName, choose, confirmDeletion } from "./dialogs.js";
import { nameOf } from "./file-names.js";
import { Reordering } from "./reordering.js";

/** The title's chapters in reading order under the parts they are in, to be opened, moved, and changed together. */
export class ChapterList {
  constructor(title, panel) {
    this.title = title;
    this.panel = panel;
    this.list = byId("chapter-list");
    this.selected = new Set();
    // The rows on the page by their chapter's file, each with what it was drawn from
    this.rows = new Map();
    this.reordering = new Reordering(this.list, (paths, before, part) => this.move(paths, before, part), this.selected);

    byId("sort-by-name").addEventListener("click", () => {
      this.wasMoved = false;
      title.sortByName();
    });
    byId("number-in-order").addEventListener("click", () => this.numberInOrder());
    byId("clear-selection").addEventListener("click", () => this.endSelection(this.chosen[0].file));
    byId("select-all").addEventListener("click", () => this.select(title.chapters.map(({ file }) => file)));
    byId("renumber").addEventListener("click", () => this.renumber());
    byId("move-to-part").addEventListener("click", () => this.moveToPart());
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
    this.select([]);
    this.title.addEventListener("change", () => {
      const row = this.rows.get(path)?.element.querySelector(".chapter-body");
      (row ?? byId("chapters-heading")).focus({ preventScroll: Boolean(row) });
    }, { once: true });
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
    this.title.list();
    this.title.removeFiles([...paths, ...files]);
  }

  counted(count) {
    return plural(count, wordsFor(this.title.type).chapter);
  }

  draw() {
    const { chapters, type, files } = this.title;
    const words = wordsFor(type);
    byId("chapters").hidden = files.size === 0;
    byId("chapters-heading").textContent = this.panel.isOpen ? this.counted(chapters.length) : capitalized(`${words.chapter}s`);
    byId("sort-by-name").hidden = !this.title.isListed || !this.title.arrangement;
    byId("no-chapters").hidden = chapters.length > 0;
    byId("no-chapters").textContent = this.title.arrangement ? words.none : "Sorting the files…";

    const paths = new Set(chapters.map(({ file }) => file));
    this.selected.forEach((path) => paths.has(path) || this.selected.delete(path));
    byId("selection").hidden = this.selected.size === 0;
    byId("selection-count").textContent = `${this.selected.size} chosen`;
    byId("out-of-order").hidden = !this.wasMoved || runsOf(chapters).every(isInOrder);
    this.drawRows();
  }

  drawRows() {
    const { chapters, parts } = this.title;
    const hasStills = chapters.some(({ preview }) => preview);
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
    const signature = JSON.stringify([
      chapter, isOpen, isSelected, hasStills, still, state, this.panel.isOpen, this.title.type, file?.modifiedAt,
    ]);
    const before = this.rows.get(chapter.file);
    if (before?.signature === signature) return before;

    const name = chapterName(this.title, chapter);
    const about = this.panel.isOpen
      ? trackTexts(chapter).join(" · ") || (this.title.type === "ANIME" ? "No subtitles" : nameOf(chapter.file))
      : [nameOf(chapter.file), dateText(chapter, file)].filter(Boolean).join(" · ");
    const checkbox = element("input", {
      type: "checkbox",
      checked: isSelected,
      attributes: { "aria-label": `Choose ${name}` },
      on: { click: (event) => this.toggle(chapter.file, event.shiftKey) },
    });
    const handle = button("", "handle", undefined, {
      "aria-label": `Move ${name}`,
      title: "Drag to move, or use the arrow keys",
    });
    handle.append(icon("handle"));
    const row = element(
      "li",
      {
        className: ["chapter", isOpen && "open", isSelected && "selected"].filter(Boolean).join(" "),
        attributes: { "data-file": chapter.file },
      },
      element("label", { className: "choose" }, checkbox),
      handle,
      element(
        "button",
        {
          type: "button",
          className: "chapter-body",
          attributes: { "aria-expanded": String(isOpen) },
          on: { click: () => this.panel.open(chapter.file) },
        },
        element("span", { className: "number" }, chapter.number === undefined ? "" : String(chapter.number)),
        hasStills && element("span", { className: "still-picture" }, still && element("img", {
          src: still,
          alt: "",
          loading: "lazy",
          on: { error: (event) => event.target.remove() },
        })),
        element(
          "span",
          { className: "chapter-text" },
          element("b", {}, name, chapter.filler && element("span", { className: "tag muted" }, "filler")),
          element("span", { className: "sub" }, about),
        ),
      ),
      !this.panel.isOpen && trackTexts(chapter).map((text) => element("span", { className: "tag muted tracks-tag" }, text)),
      state && element("span", { className: `state ${state.kind}`, title: state.about ?? "" }, stateContent(state)),
    );
    return { signature, element: row };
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
  if (file.sha256) return { kind: "sent", about: "Sent" };
  if (file.problem) return { kind: "bad", text: "Not sent", about: file.problem };
  return file.upload ? { kind: "sending", file } : { kind: "waiting", text: "Waiting" };
}

function stateContent({ kind, text, file }) {
  if (kind === "sent") return [icon("done"), element("span", { className: "hidden-label" }, "Sent")];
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

/** What a chapter's number counts as beside others: 12a lies between 12 and 13. */
function valueOf(number) {
  const [, digits, letter] = /^(-?[\d.]+)([a-z]?)$/i.exec(number) ?? [];
  return digits === undefined ? NaN : Number(digits) + (letter ? (letter.toLowerCase().charCodeAt(0) - 96) / 100 : 0);
}

function isInOrder(chapters) {
  const values = chapters.filter(({ number }) => number !== undefined).map(({ number }) => valueOf(String(number)));
  return values.every((value, index) => index === 0 || values[index - 1] <= value);
}
