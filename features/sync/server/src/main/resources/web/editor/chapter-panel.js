import { byId, element, pickFiles, show } from "../localsource/dom.js";
import { capitalized, plural, wordsFor } from "../localsource/words.js";
import { chapterName } from "./chapter-list.js";
import { askPartName } from "./dialogs.js";
import { showPicture } from "./pictures.js";
import { Tracks } from "./tracks.js";

const NEW_PART = "\n";

/** The fields of one chapter, beside the list. On a phone it is a page of its own, which Back closes. */
export class ChapterPanel {
  constructor(title) {
    this.title = title;
    this.tracks = new Tracks(title);
    this.page = byId("editor");
    byId("close-panel").addEventListener("click", () => this.close());
    byId("close-chapter-page").addEventListener("click", () => this.close());
    window.addEventListener("popstate", () => this.closed());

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
    if (!this.isOpen) {
      this.scrolledTo = window.scrollY;
      history.pushState({ isChapterOpen: true }, "");
    }
    this.file = file;
    this.showProblem(undefined);
    this.title.addEventListener("change", () => this.reveal(), { once: true });
    this.title.redraw();
  }

  /** Brings what was just opened into view: the row, which moved up as the cards above it went, or the whole page. */
  reveal() {
    const isOwnPage = getComputedStyle(byId("chapters")).display === "none";
    if (isOwnPage) window.scrollTo(0, 0);
    else byId("chapter-list").querySelector(".open")?.scrollIntoView({ block: "nearest" });
    // The fields come next for the keyboard, not the rest of the list
    byId(isOwnPage ? "chapter-heading" : "panel-heading").focus({ preventScroll: true });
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
    this.title.addEventListener("change", () => {
      window.scrollTo(0, this.scrolledTo);
      const row = [...byId("chapter-list").children].find((child) => child.dataset.file === file);
      row?.querySelector(".chapter-body").focus({ preventScroll: true });
    }, { once: true });
    this.title.redraw();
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
    this.title.addEventListener("change", () => byId("chapter-number").focus(), { once: true });
    this.title.redraw();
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
    this.page.classList.toggle("chapter-open", Boolean(chapter));
    byId("panel").hidden = !chapter;
    if (chapter) this.drawChapter(chapter);
  }

  drawChapter(chapter) {
    const { title } = this;
    const words = wordsFor(title.type);
    const name = chapterName(title, chapter);
    byId("panel-heading").textContent = [capitalized(words.chapter), chapter.number].filter((part) => part !== undefined).join(" ");
    byId("chapter-heading").textContent = name;
    byId("close-chapter-page").textContent = `← ${plural(title.chapters.length, words.chapter)}`;
    byId("chapter-file").textContent = chapter.file;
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
