import { byId } from "./dom.js";

/**
 * Shows the pages of the local source in place of one another, without loading any anew, so that files are sent on while
 * the person goes from one to the next. The server writes each page whole; here only its `<main>` is taken from it. A
 * page that can't be shown so is left to the browser.
 *
 * `views` has what brings each page to life by its `data-view`: a function that gets `context` with a `signal` that ends
 * as the page goes. It may return an object with `isUnfinished` and `mayLeave()`, which asks the person before what is
 * unfinished is lost, and with `refresh(page)`, which takes in how the server writes the page now.
 */
export class Pages {
  constructor({ listPath, views, context }) {
    this.listPath = listPath;
    this.views = views;
    this.context = { ...context, pages: this };
    this.main = document.querySelector("main");
    this.path = here();
    // Where each entry of the browser's history was scrolled to, by the number this gives it
    this.scrolled = new Map();
    this.entries = 0;
    history.scrollRestoration = "manual";
    document.addEventListener("click", (event) => this.follow(event));
    document.addEventListener("submit", (event) => this.submit(event));
    window.addEventListener("popstate", () => this.travel());
    window.addEventListener("pagehide", () => history.replaceState({ ...history.state, scrollY: window.scrollY }, ""));
  }

  start() {
    this.entry = ++this.entries;
    const { scrollY = 0 } = history.state ?? {};
    history.replaceState({ entry: this.entry }, "");
    this.enliven();
    window.scrollTo(0, scrollY);
  }

  enliven() {
    this.leaving = new AbortController();
    this.view = this.views[this.main.dataset.view]({ ...this.context, signal: this.leaving.signal }) ?? {};
  }

  /** Whether the page at `path` is one of the local source's. */
  has(path) {
    return path === this.listPath || path.startsWith(`${this.listPath}/`);
  }

  follow(event) {
    if (event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    const link = event.target.closest("a[href]");
    if (!link || link.target || link.origin !== location.origin || !this.has(link.pathname)) return;
    event.preventDefault();
    this.open(link.href);
  }

  /** Opens the page at `address`, in place of this one also in the history where it `replaces` it. */
  async open(address, { replaces = false, isSure = false } = {}) {
    if (!isSure && this.view.isUnfinished && !(await this.view.mayLeave())) return;
    const page = await this.load(address);
    if (page === null) return;
    if (!page) return location.assign(address);
    this.show(page, () => this.arrive(page.path, replaces));
  }

  async submit(event) {
    const form = event.target;
    if (event.defaultPrevented || !this.has(new URL(form.action).pathname)) return;
    event.preventDefault();
    if (this.isSubmitting) return;
    this.isSubmitting = true;
    event.submitter?.setAttribute("aria-busy", "true");
    const page = await this.load(form.action, { method: form.method, body: new URLSearchParams(new FormData(form, event.submitter)) });
    this.isSubmitting = false;
    if (page) this.show(page, () => this.arrive(page.path, page.path === this.path));
    else if (page === undefined) form.submit();
  }

  /** After Back or Forward, which has changed the address already. */
  async travel() {
    const path = here();
    // Something on the page has an entry of its own
    if (path === this.path) return;
    if (this.view.isUnfinished) {
      history.pushState({ entry: this.entry }, "", this.path);
      if (await this.view.mayLeave()) this.open(path, { isSure: true });
      return;
    }
    const { entry } = history.state ?? {};
    const page = await this.load(path);
    if (page === null) return;
    if (!page) return location.reload();
    this.show(page, () => {
      this.entry = entry;
      this.path = path;
      return this.scrolled.get(entry);
    });
  }

  arrive(path, replaces) {
    if (!replaces) this.entry = ++this.entries;
    history[replaces ? "replaceState" : "pushState"]({ entry: this.entry }, "", path);
    this.path = path;
  }

  /** The page at `address`; undefined where it can't be shown in place, and null where another was asked for since. */
  async load(address, request) {
    const turn = (this.turn = (this.turn ?? 0) + 1);
    this.isOutdated = false;
    let page;
    try {
      const response = await fetch(address, request);
      const read = new DOMParser().parseFromString(await response.text(), "text/html");
      const main = read.querySelector("main[data-view]");
      const url = new URL(response.url);
      // It says what was just done, which isn't so when the page is opened again
      url.searchParams.delete("done");
      if (main) page = { main, title: read.title, path: url.pathname + url.search };
    } catch {
      page = undefined;
    }
    return turn === this.turn ? page : null;
  }

  /** Puts `page` in place of this one; `arrive` changes the history, and says how far the page is scrolled. */
  show(page, arrive) {
    this.scrolled.set(this.entry, window.scrollY);
    this.leaving.abort();
    this.main.replaceChildren(...page.main.childNodes);
    this.main.dataset.view = page.main.dataset.view;
    document.title = page.title;
    const scrollY = arrive() ?? 0;
    this.enliven();
    window.scrollTo(0, scrollY);
    // A screen reader goes on from the start of the page, as it does with one the browser opens
    this.main.tabIndex = -1;
    this.main.focus({ preventScroll: true });
    if (this.isOutdated) this.refresh();
  }

  /** Has the page show what the server knows since, where it can. */
  async refresh() {
    // The server may have written the page that is on its way before
    this.isOutdated = true;
    const { view, path } = this;
    if (!view.refresh) return;
    let page;
    try {
      const response = await fetch(path);
      page = new DOMParser().parseFromString(await response.text(), "text/html");
    } catch {
      return;
    }
    if (view === this.view) view.refresh(page);
  }
}

/** What the server wrote for the script of this page under `id`. */
export const pageData = (id) => JSON.parse(byId(id).textContent);

const here = () => location.pathname + location.search;
