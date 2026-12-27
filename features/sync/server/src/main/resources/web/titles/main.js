// Finds, filters and sorts the titles of the local source, which the server wrote into the page by name
// (TitleGrid.kt). What was chosen stays while the person opens titles and comes back; the order stays for good.
import { byId } from "../localsource/dom.js";

const CHOSEN = "local-titles";
const ORDER = "local-titles-order";

const grid = byId("titles");
const tools = byId("tools");
if (tools) setUp();

function setUp() {
  const byName = [...grid.children].map((element) => {
    const { type, added, size, inNoLibrary } = element.dataset;
    const name = comparable(element.querySelector(".title-name a").textContent);
    return { element, name, type, added: Number(added), size: Number(size), isInNoLibrary: inNoLibrary !== undefined };
  });
  const search = byId("search");
  const sort = byId("sort");
  const types = [...tools.querySelectorAll('[name="type"]')];
  const inNoLibrary = tools.querySelector('[name="in-no-library"]');

  const chosen = JSON.parse(stored(sessionStorage, CHOSEN) ?? "{}");
  search.value = chosen.search ?? "";
  if (inNoLibrary) inNoLibrary.checked = chosen.isInNoLibrary === true;
  chooseType(chosen.type);
  sort.value = stored(localStorage, ORDER) ?? "name";
  if (sort.selectedIndex < 0) sort.value = "name";

  search.addEventListener("input", filter);
  tools.addEventListener("change", filter);
  sort.addEventListener("change", order);
  byId("show-all").addEventListener("click", () => {
    search.value = "";
    if (inNoLibrary) inNoLibrary.checked = false;
    chooseType("");
    filter();
    search.focus();
  });
  tools.hidden = false;
  order();
  filter();

  // One whose titles are all gone since can't be chosen any more
  function chooseType(type) {
    const choice = types.find((it) => it.value === type) ?? types[0];
    if (choice) choice.checked = true;
  }

  function filter() {
    const type = types.find((it) => it.checked)?.value ?? "";
    const isInNoLibrary = inNoLibrary?.checked === true;
    const words = comparable(search.value).split(/\s+/);
    let found = 0;
    for (const title of byName) {
      const isShown = (!type || title.type === type) &&
        (!isInNoLibrary || title.isInNoLibrary) &&
        words.every((word) => title.name.includes(word));
      title.element.hidden = !isShown;
      if (isShown) found++;
    }
    byId("no-match").hidden = found > 0;
    byId("found").textContent = found === byName.length ? "" : `${found} of ${byName.length} titles`;
    store(sessionStorage, CHOSEN, JSON.stringify({ search: search.value, type, isInNoLibrary }));
  }

  function order() {
    const by = sort.value;
    grid.dataset.sort = by;
    grid.append(...(by === "name" ? byName : byName.toSorted((a, b) => b[by] - a[by])).map((it) => it.element));
    store(localStorage, ORDER, by);
  }
}

/** Without what a person leaves out as they search: case and accents. */
function comparable(text) {
  return text.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim();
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
