// Finds, filters and sorts the titles of the local source, which the server wrote into the page by name
// (TitleGrid.kt), and shows those that are being added first. What was chosen stays while the person opens titles and
// comes back; the order stays for good.
import { byId } from "../localsource/dom.js";
import { takeFiles } from "../localsource/drops.js";
import { pageData } from "../localsource/pages.js";
import { comparable } from "../localsource/words.js";
import { PendingTitles } from "./pending-titles.js";
import { Selection } from "./selection.js";

const CHOSEN = "local-titles";
const ORDER = "local-titles-order";

export function openTitles({ data, api, works, notices, pages, signal }) {
  takeFiles({
    signal,
    invitation: "Drop to add titles",
    onFiles: (files) => {
      pages.incoming = files;
      pages.open(data.addPath);
    },
  });
  const pending = new PendingTitles(works, signal);
  const selection = new Selection({ api, pages, notices, signal, profiles: pageData("titles-data").profiles });
  let list = byId("tools") && new TitleList(pending, selection);
  pending.draw();
  return {
    refresh(page) {
      // Drawing the titles anew would close what is open on one of them
      if (document.querySelector("main :popover-open, main .title-grid details[open], dialog[open]")) {
        setTimeout(() => signal.aborted || pages.refresh(), 1000);
        return;
      }
      const hadTools = Boolean(byId("tools"));
      if (hadTools && page.querySelector("#tools")) {
        byId("titles").replaceChildren(...page.querySelector("#titles").children);
        list.take();
      } else {
        for (const id of ["title-list", "list-head"]) byId(id).replaceChildren(...page.getElementById(id).childNodes);
        list = byId("tools") && new TitleList(pending, selection);
        if (!list) selection.take([]);
      }
      pending.draw();
    },
  };
}

class TitleList {
  constructor(pending, selection) {
    this.pending = pending;
    this.selection = selection;
    const tools = byId("tools");
    this.search = byId("search");
    this.sort = byId("sort");
    this.types = [...tools.querySelectorAll('[name="type"]')];
    this.inNoLibrary = tools.querySelector('[name="in-no-library"]');

    const chosen = JSON.parse(stored(sessionStorage, CHOSEN) ?? "{}");
    this.search.value = chosen.search ?? "";
    if (this.inNoLibrary) this.inNoLibrary.checked = chosen.isInNoLibrary === true;
    this.chooseType(chosen.type);
    this.sort.value = stored(localStorage, ORDER) ?? "name";
    if (this.sort.selectedIndex < 0) this.sort.value = "name";

    this.search.addEventListener("input", () => this.filter());
    tools.addEventListener("change", () => this.filter());
    this.sort.addEventListener("change", () => this.order());
    byId("show-all").addEventListener("click", () => {
      this.search.value = "";
      if (this.inNoLibrary) this.inNoLibrary.checked = false;
      this.chooseType("");
      this.filter();
      this.search.focus();
    });
    tools.hidden = false;
    this.take();
  }

  /** Takes in the titles the server wrote, which are by name. */
  take() {
    this.byName = [...byId("titles").children].map((element) => {
      const { key, type, added, size, inNoLibrary } = element.dataset;
      const name = element.querySelector(".title-name a").textContent;
      return { element, key, name, comparableName: comparable(name), type, added: Number(added), size: Number(size), isInNoLibrary: inNoLibrary !== undefined };
    });
    this.selection.take(this.byName);
    this.order();
    this.filter();
  }

  // One whose titles are all gone since can't be chosen any more
  chooseType(type) {
    const choice = this.types.find((it) => it.value === type) ?? this.types[0];
    if (choice) choice.checked = true;
  }

  filter() {
    const type = this.types.find((it) => it.checked)?.value ?? "";
    const isInNoLibrary = this.inNoLibrary?.checked === true;
    const words = comparable(this.search.value).split(/\s+/);
    let found = 0;
    for (const title of this.byName) {
      const isShown = (!type || title.type === type) &&
        (!isInNoLibrary || title.isInNoLibrary) &&
        words.every((word) => title.comparableName.includes(word));
      title.element.hidden = !isShown;
      if (isShown) found++;
    }
    byId("no-match").hidden = found > 0;
    byId("found").textContent = found === this.byName.length ? "" : `${found} of ${this.byName.length} titles`;
    store(sessionStorage, CHOSEN, JSON.stringify({ search: this.search.value, type, isInNoLibrary }));
  }

  order() {
    const by = this.sort.value;
    const grid = byId("titles");
    grid.dataset.sort = by;
    const sorted = by === "name" ? this.byName : this.byName.toSorted((a, b) => b[by] - a[by]);
    grid.append(...sorted.map((it) => it.element));
    this.pending.draw();
    store(localStorage, ORDER, by);
  }
}

// A browser that blocks the site's data throws on both
function stored(storage, key) {
  try {
    return storage.getItem(key);
  } catch {
    return null;
  }
}

function store(storage, key, value) {
  try {
    storage.setItem(key, value);
  } catch {
    // The choice then lasts for as long as the page is open
  }
}
