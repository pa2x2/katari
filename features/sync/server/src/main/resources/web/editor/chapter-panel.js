import { askPartName, confirmDeletion } from "../localsource/dialogs.js";
import { byId, element, pickFiles, show } from "../localsource/dom.js";
import { wordsFor } from "../localsource/words.js";
import { chapterName } from "./chapter-list.js";
import { showPicture } from "./picture-window.js";
import { Tracks } from "./tracks.js";

const NEW_PART = "\n";

/** The fields of one chapter, over the side of the page, or over all of it on a phone. Back closes it. */
export class ChapterPanel {
  constructor(title, downloads, signal) {
    this.title = title;
    this.signal = signal;
    this.tracks = new Tracks(title);
    byId("close-panel").addEventListener("click", () => this.close());
    byId("panel").addEventListener("keydown", (event) => event.key === "Escape" && this.close());
    byId("download-chapter").addEventListener("click", () => downloads.file(this.file));
    byId("delete-chapter").addEventListener("click", () => this.delete());
    window.addEventListener("popstate", () => this.closed(), { signal });

    this.follow("chapter-name", "input", (value) => ({ name: value || undefined }));
    this.follow("chapter-number", "input", (value) => {
      this.showProblem(undefined);
      return { number: value.trim() || undefined };
    });
    this.follow("chapter-date", "change", (value) => ({ date: value || undefined }));
    this.follow("chapter-summary", "input", (value) => ({ summary: value || undefined }));
    byId("chapter-filler").addEventListener("change", (event) => {
      title.changeChapters([this.file], () => ({ filler: event.target.checked || undefined }));
    });
    byId("chapter-part").addEventListener("change", (event) => this.moveToPart(event.target.value));
    byId("choose-still").addEventListener("click", () => {
      pickFiles("pick-picture", ([picture]) => title.setStill(this.file, picture));
    });
    byId("remove-still").addEventListener("click", () => title.removeStill(this.file));
  }

  get isOpen() {
    return this.file !== undefined;
  }

  /** Changes the chapter as its field `id` is written in; leaving it shows what the chapter is called then. */
  follow(id, event, change) {
    byId(id).addEventListener(event, ({ target }) => this.title.changeChapters([this.file], () => change(target.value)));
    byId(id).addEventListener("blur", () => this.title.redraw());
  }

  open(file) {
    if (this.file === file) return;
    if (!this.isOpen) history.pushState({ isChapterOpen: true }, "");
    this.file = file;
    this.showProblem(undefined);
    // The fields come next for the keyboard, not the rest of the list
    this.whenDrawn(() => {
      byId("panel").scrollTo(0, 0);
      byId("panel-heading").focus({ preventScroll: true });
    });
  }

  whenDrawn(then) {
    this.title.addEventListener("change", then, { once: true, signal: this.signal });
    this.title.redraw();
  }

  close() {
    if (!this.isOpen || this.isClosing) return;
    this.isClosing = true;
    history.back();
  }

  closed() {
    if (!this.isOpen) return;
    this.isClosing = false;
    const { file } = this;
    this.file = undefined;
    this.whenDrawn(() => {
      const row = [...byId("chapter-list").children].find((child) => child.dataset.file === file);
      row?.querySelector(".chapter-body").focus({ preventScroll: true });
    });
  }

  async delete() {
    const { title, file } = this;
    if (await confirmDeletion(title, title.filesOfChapters([file]), title.called([file]).toLowerCase())) title.removeChapters([file]);
  }

  async moveToPart(chosen) {
    const { file } = this;
    const part = chosen === NEW_PART ? await askPartName() : chosen;
    if (part === undefined) this.title.redraw();
    else this.title.moveToPart([file], part);
  }

  /** Opens the chapter in `file` and says under its number what is wrong with it. */
  showNumberProblem(file, message) {
    this.open(file);
    this.showProblem(message);
    this.whenDrawn(() => byId("chapter-number").focus());
  }

  showProblem(message) {
    byId("number-problem").textContent = message ?? "";
    byId("number-problem").hidden = !message;
    byId("chapter-number").setAttribute("aria-invalid", String(Boolean(message)));
  }

  draw() {
    const chapter = this.isOpen && this.title.chapter(this.file);
    // It went with its file
    if (this.isOpen && !chapter) this.close();
    byId("panel").hidden = !chapter;
    if (chapter) this.drawChapter(chapter);
  }

  drawChapter(chapter) {
    const { title } = this;
    const words = wordsFor(title.type);
    const name = chapterName(title, chapter);
    byId("panel-heading").textContent = title.called([chapter.file]);
    byId("delete-chapter").textContent = title.isNew ? "Leave out" : `Delete ${words.chapter}`;
    byId("chapter-file").textContent = chapter.file;
    byId("download-chapter").disabled = !title.isStored(chapter.file);
    show(byId("chapter-name"), name);
    show(byId("chapter-number"), chapter.number === undefined ? "" : String(chapter.number));
    show(byId("chapter-date"), chapter.date ?? "");
    show(byId("chapter-summary"), chapter.summary ?? "");
    byId("chapter-part").replaceChildren(
      ...[...title.parts, ""].map((part) => element("option", { value: part }, part || "No part")),
      element("option", { value: NEW_PART }, "New part…"),
    );
    byId("chapter-part").value = chapter.group ?? "";
    byId("chapter-filler").checked = chapter.filler === true;
    byId("chapter-filler-row").querySelector("span").textContent =
      title.type === "BOOK" ? "Filler" : `Filler ${words.chapter}`;
    byId("still").classList.toggle("empty", !chapter.preview);
    byId("choose-still").textContent = chapter.preview ? "Replace…" : "Choose a picture…";
    byId("remove-still").hidden = !chapter.preview;
    showPicture(byId("still").querySelector(".still-picture"), chapter.preview && title.pictureAddress(chapter.preview));
    byId("tracks").hidden = title.type !== "ANIME";
    if (title.type === "ANIME") this.tracks.draw(chapter);
  }
}
