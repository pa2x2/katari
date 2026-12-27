import { byId, show, showOption } from "../localsource/dom.js";
import { Chips } from "./chips.js";
import { languageName } from "./languages.js";
import { lookUp } from "./look-up.js";
import { changePicture, pictureAddress, showPicture } from "./picture-window.js";
import { Suggestions, takeKnown } from "./suggestions.js";

const TEXTS = ["author", "artist", "description"];
const PICTURES = ["cover", "background"];

/** The dialog with what a title says about itself. All that is changed in it is kept together once it closes. */
export class DetailsDialog {
  constructor({ api, signal }) {
    this.dialog = byId("details");
    this.signal = signal;
    this.api = api;
    TEXTS.forEach((field) => byId(field).addEventListener("input", (event) => this.title.set(field, event.target.value)));
    byId("title").addEventListener("input", (event) => {
      this.showNameProblem(undefined);
      this.title.set("title", event.target.value);
    });
    ["status", "language"].forEach((field) => {
      byId(field).addEventListener("change", (event) => this.title.set(field, event.target.value));
    });
    byId("readingMode").addEventListener("change", (event) => this.title.set("readingMode", event.target.value || undefined));
    byId("singleChapter").addEventListener("change", (event) => this.title.set("singleChapter", event.target.checked));
    byId("type")?.addEventListener("change", (event) => this.title.chooseType(event.target.value));
    PICTURES.forEach((field) => {
      byId(field).querySelector("button").addEventListener("click", () => changePicture(this.title, field, api));
    });
    this.lists = {
      alternativeTitles: new Chips(byId("alternativeTitles"), { onChange: (values) => this.title.set("alternativeTitles", values) }),
      genre: new Chips(byId("genre"), { separator: /[,;]/, onChange: (values) => this.title.set("genre", values) }),
    };
    this.suggestions = {
      author: new Suggestions(byId("author"), {
        onChosen: (text) => {
          byId("author").value = text;
          this.title.set("author", text);
        },
      }),
      genre: new Suggestions(byId("genre"), {
        isTaken: (text) => this.lists.genre.values.includes(text),
        onChosen: (text) => this.lists.genre.enter([text]),
      }),
    };
    byId("look-up")?.addEventListener("click", async () => {
      await lookUp(this.title, { api, catalog: this.catalog });
      if (this.hasMore()) byId("more-details").open = true;
    });
    byId("details-done").addEventListener("click", () => this.finish());
    this.dialog.addEventListener("cancel", (event) => {
      // What is typed as a genre is taken in as its field is left
      event.preventDefault();
      this.finish();
    });
  }

  /** Has the person change what `work`'s title says about itself; resolves once they are done. */
  edit(work) {
    const { title } = work;
    this.title = title;
    const wasHeld = work.isHeld;
    work.hold();
    const open = new AbortController();
    return new Promise((resolve) => {
      const closed = () => {
        if (open.signal.aborted) return;
        open.abort();
        if (!wasHeld) work.release();
        resolve();
      };
      title.addEventListener("change", () => this.draw(), { signal: open.signal });
      this.dialog.addEventListener("close", closed, { signal: open.signal });
      this.signal.addEventListener("abort", closed, { signal: open.signal });
      this.showNameProblem(undefined);
      takeKnown(this.suggestions, this.api);
      this.draw();
      byId("more-details").open = this.hasMore();
      this.dialog.showModal();
      this.dialog.scrollTo(0, 0);
    });
  }

  /** The site that titles like this one are looked up on; undefined where the server doesn't do that. */
  get catalog() {
    return byId("look-up")?.dataset[(this.title.type ?? "").toLowerCase()];
  }

  finish() {
    document.activeElement?.blur();
    if (!this.title.name.trim()) {
      this.showNameProblem("Give the title a name.");
      byId("title").focus();
      return;
    }
    this.dialog.close();
  }

  showNameProblem(message) {
    byId("title-problem").hidden = !message;
    byId("title-problem").textContent = message ?? "";
    byId("title").setAttribute("aria-invalid", String(Boolean(message)));
  }

  /** Whether any of what is under More details is filled in. */
  hasMore() {
    const { title } = this;
    return [title.value("artist"), title.value("language"), title.value("readingMode")].some(Boolean) ||
      (title.value("alternativeTitles") ?? []).length > 0 || title.details.singleChapter === true;
  }

  draw() {
    const { title, lists } = this;
    if (byId("look-up")) byId("look-up").hidden = !this.catalog;
    byId("type")?.querySelectorAll("input").forEach((choice) => (choice.checked = choice.value === title.type));
    PICTURES.forEach((field) => showPicture(byId(field), pictureAddress(title, field)));
    show(byId("title"), title.name);
    TEXTS.forEach((field) => show(byId(field), title.value(field) ?? ""));
    for (const [field, chips] of Object.entries(lists)) chips.show(title.value(field) ?? []);
    byId("status").value = title.value("status") ?? "unknown";
    const language = title.value("language") ?? "";
    showOption(byId("language"), language, languageName(language));
    this.drawReadingMode();
    byId("singleChapter").checked = title.isSingle;
    // A title of several chapters isn't one, but one that says so has to be able to say otherwise
    byId("singleChapter-row").hidden = title.chapters.length > 1 && !title.isSingle;
  }

  drawReadingMode() {
    const { title } = this;
    const field = byId("readingMode");
    const type = (title.type ?? "").toLowerCase();
    const [asSet, ...modes] = field.options;
    // A video has none
    byId("reading-mode-field").hidden = !modes[0].dataset[type];
    modes.forEach((mode) => (mode.textContent = mode.dataset[type] ?? ""));
    field.value = title.value("readingMode") ?? "";
    // What the files say stands again where nothing is set, so there it can't be chosen
    asSet.hidden = Boolean(title.found.readingMode);
  }
}
