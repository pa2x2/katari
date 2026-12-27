import { Chips } from "../editor/chips.js";
import { Suggestions, takeKnown } from "../editor/suggestions.js";
import { SignedOut } from "../localsource/api.js";
import { open } from "../localsource/dialogs.js";
import { button, byId, element } from "../localsource/dom.js";
import { LibraryChoice } from "../localsource/library.js";
import { plural } from "../localsource/words.js";

/** The titles that are selected in the list, and what is done with all of them at once. */
export class Selection {
  constructor({ api, pages, notices, profiles, signal }) {
    this.api = api;
    this.pages = pages;
    this.notices = notices;
    this.signal = signal;
    this.keys = new Set();
    // The titles of the list, each { key, element, type }
    this.titles = [];
    this.library = new LibraryChoice(profiles, { kind: () => this.kind });
    this.genres = new Chips(byId("several-genre"), { separator: /[,;]/, onChange: () => {} });
    this.suggestions = {
      author: new Suggestions(byId("several-author"), { onChosen: (text) => (byId("several-author").value = text) }),
      genre: new Suggestions(byId("several-genre"), {
        isTaken: (text) => this.genres.values.includes(text),
        onChosen: (text) => this.genres.enter([text]),
      }),
    };
    byId("title-list").addEventListener("click", (event) => this.press(event));
    byId("select-all-titles").addEventListener("click", () => this.selectShown());
    byId("clear-titles").addEventListener("click", () => this.clear());
    byId("add-several")?.addEventListener("click", () => this.addToLibrary());
    byId("edit-several").addEventListener("click", () => this.editDetails());
    byId("delete-several").addEventListener("click", () => this.askToDelete());
    document.querySelectorAll("dialog [data-closes]").forEach((closes) => {
      closes.addEventListener("click", () => closes.closest("dialog").close());
    });
  }

  get count() {
    return plural(this.keys.size, "title");
  }

  /** What all of them are; one name for those that differ, as in the page titles are added on. */
  get kind() {
    const types = new Set(this.titles.filter(({ key }) => this.keys.has(key)).map(({ type }) => type));
    return types.size === 1 ? [...types][0] : "mixed";
  }

  /** Takes in the titles the server wrote. Those that are gone can't be selected any more. */
  take(titles) {
    this.titles = titles;
    for (const { key, element: cell, name } of titles) {
      if (cell.querySelector(".choose-title")) continue;
      const box = element("input", { type: "checkbox", autocomplete: "off", attributes: { "aria-label": `Select ${name}` } });
      box.addEventListener("change", () => this.toggle(key));
      cell.querySelector(".cover").after(element("label", { className: "choose-title" }, box));
    }
    const there = new Set(titles.map(({ key }) => key));
    this.keys = new Set([...this.keys].filter((key) => there.has(key)));
    this.draw();
  }

  press(event) {
    const selects = event.target.closest("[data-selects]");
    if (selects) return this.toggle(selects.dataset.selects);
    // While some are selected, pressing another selects it as well
    const cell = event.target.closest("#titles > li[data-key]");
    if (this.keys.size === 0 || !cell || !event.target.closest(".title-name a") || event.ctrlKey || event.metaKey || event.shiftKey) return undefined;
    event.preventDefault();
    return this.toggle(cell.dataset.key);
  }

  toggle(key) {
    if (!this.keys.delete(key)) this.keys.add(key);
    this.draw();
  }

  selectShown() {
    this.titles.forEach(({ key, element: cell }) => cell.hidden || this.keys.add(key));
    this.draw();
  }

  clear() {
    this.keys.clear();
    this.draw();
  }

  draw() {
    for (const { key, element: cell } of this.titles) {
      const isSelected = this.keys.has(key);
      cell.classList.toggle("selected", isSelected);
      cell.querySelector(".choose-title input").checked = isSelected;
    }
    byId("titles").classList.toggle("selecting", this.keys.size > 0);
    byId("title-selection").hidden = this.keys.size === 0;
    byId("selected-count").textContent = `${this.keys.size} selected`;
  }

  async addToLibrary() {
    this.library.reset();
    const isSure = await this.fillIn("several-library", `Add ${this.count} to library on`, `Add ${this.count}`, () => this.library.changes().length > 0);
    if (!isSure) return;
    const library = this.library.changes();
    const devices = library.map(({ device }) => document.querySelector(`#library-devices [data-device="${device}"]`).dataset);
    const { count } = this;
    const [{ name, connected }] = devices;
    const told = devices.length > 1
      ? `${count} added. Each device adds them to its library when it next syncs`
      : connected !== undefined ? `${count} added to the library on ${name}` : `${name} adds ${count} to its library when it next syncs`;
    await this.change({ library }, told);
  }

  async editDetails() {
    byId("several-author").value = "";
    byId("several-status").value = "";
    byId("several-language").value = "";
    this.genres.show([]);
    takeKnown(this.suggestions, this.api);
    const read = () => ({
      author: byId("several-author").value.trim() || undefined,
      genre: this.genres.values.length > 0 ? this.genres.values : undefined,
      status: byId("several-status").value || undefined,
      language: byId("several-language").value || undefined,
    });
    const isAnything = () => Object.values(read()).some(Boolean);
    if (await this.fillIn("several-details", `Details of ${this.count}`, `Change ${this.count}`, isAnything)) {
      await this.change({ details: read() }, `${this.count} changed`);
    }
  }

  /** Opens the dialog `id`; resolves to whether the person confirmed it, which takes that something `isFilledIn`. */
  fillIn(id, heading, confirm, isFilledIn) {
    const dialog = byId(id);
    byId(`${id}-heading`).textContent = heading;
    const confirms = dialog.querySelector("[type=submit]");
    confirms.textContent = confirm;
    return new Promise((resolve) => {
      let isSure = false;
      dialog.querySelector("form").onsubmit = (event) => {
        event.preventDefault();
        isSure = isFilledIn();
        if (isSure) dialog.close();
      };
      dialog.onclose = () => resolve(isSure);
      dialog.showModal();
    });
  }

  change(changes, told) {
    return this.send((keys) => this.api.changeSeveral({ keys, ...changes }), told, "changed");
  }

  async askToDelete() {
    const keys = [...this.keys];
    let text;
    try {
      text = await this.api.askToDeleteSeveral(keys);
    } catch (error) {
      return this.tellFailure(error);
    }
    if (this.signal.aborted) return undefined;
    const dialog = new DOMParser().parseFromString(text, "text/html").querySelector("[popover]");
    document.querySelector("main").append(dialog);
    dialog.addEventListener("toggle", ({ newState }) => newState === "closed" && dialog.remove());
    dialog.querySelector("form").addEventListener("submit", (event) => {
      event.preventDefault();
      const ownFilesToo = new FormData(event.target).has("own_files");
      const told = `${this.count} deleted from the server. Each device follows when it next syncs.`;
      dialog.hidePopover();
      this.send(() => this.api.deleteSeveral({ keys, ownFilesToo }), told, "deleted");
    });
    return dialog.showPopover();
  }

  /** Has the server do something with the titles; says it was `told`, or which of them weren't `done`. */
  async send(request, told, done) {
    const bar = byId("title-selection");
    bar.inert = true;
    let failed;
    try {
      ({ failed } = await request([...this.keys]));
    } catch (error) {
      bar.inert = false;
      return this.tellFailure(error);
    }
    bar.inert = false;
    if (this.signal.aborted) return undefined;
    this.clear();
    this.pages.refresh();
    if (failed.length === 0) return this.notices.tell(told, { isDone: true });
    return this.explain(failed.length === 1 ? `1 title wasn't ${done}` : `${failed.length} titles weren't ${done}`, failed);
  }

  explain(heading, failed) {
    return open(heading, (close) => [
      element("ul", { className: "options" }, failed.map(({ name, problem }) => element("li", { className: "failed-title" }, element("b", {}, name), element("span", { className: "sub" }, problem)))),
      element("div", { className: "actions" }, button("Close", "bt f", () => close())),
    ]);
  }

  tellFailure(error) {
    if (this.signal.aborted) return undefined;
    const text = error instanceof SignedOut ? "You are signed out. Sign in again and start over." : "The server didn't answer. Try again.";
    return open("That didn't work", (close) => [
      element("p", { className: "lede" }, text),
      element("div", { className: "actions" }, button("Close", "bt f", () => close())),
    ]);
  }
}
