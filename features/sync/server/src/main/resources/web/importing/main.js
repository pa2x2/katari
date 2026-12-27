// The page titles are imported on from a folder on the server's machine. The server writes what is in that folder
// (ImportPage.kt), and copies what is chosen whether or not the page stays open. While it does, the page asks how far
// it is.
import { SignedOut } from "../localsource/api.js";
import { byId } from "../localsource/dom.js";
import { LibraryChoice } from "../localsource/library.js";
import { pageData } from "../localsource/pages.js";
import { plural, sizeText } from "../localsource/words.js";
import { FolderRow } from "./folder-row.js";

const POLL_MILLIS = 1000;

export function openImport({ api, pages, signal }) {
  const data = pageData("import-data");
  const importButton = byId("import");
  const chooseAll = byId("choose-all");
  const rows = new Map([...document.querySelectorAll("[data-place]")].map((element) => {
    const row = new FolderRow(element, draw);
    return [row.place, row];
  }));
  // All that is imported at once joins the same libraries, whatever its types are
  const library = new LibraryChoice(data.profiles, { kind: () => "import" });
  /** The places of the folders whose titles are being imported, by what the server said last. */
  const going = new Set(data.going);
  /** How those ended that this page followed. */
  const ended = { imported: 0, failed: 0 };

  importButton.addEventListener("click", importChosen);
  chooseAll.addEventListener("click", () => {
    const possible = importable();
    const isChosen = !possible.every((row) => row.isChosen);
    possible.forEach((row) => (row.isChosen = isChosen));
    draw();
  });
  library.draw();
  draw();
  if (going.size > 0) follow();

  function importable() {
    return [...rows.values()].filter((row) => row.canImport);
  }

  function draw() {
    const possible = importable();
    const chosen = possible.filter((row) => row.isChosen);
    importButton.disabled = chosen.length === 0;
    importButton.textContent = chosen.length === 0 ? "Import" : `Import ${plural(chosen.length, "title")}`;
    const bytes = chosen.reduce((sum, row) => sum + row.bytes, 0);
    byId("chosen-size").textContent = chosen.length === 0 ? "" : `${sizeText(bytes)} selected`;
    chooseAll.hidden = possible.length < 2;
    chooseAll.textContent = chosen.length === possible.length ? "Select none" : "Select all";
    byId("stop").hidden = going.size === 0;
    byId("import-status").textContent = statusText();
  }

  function statusText() {
    if (going.size > 0) return `Importing ${plural(going.size, "title")}. You can close this page.`;
    const { imported, failed } = ended;
    return [imported > 0 && `${plural(imported, "title")} imported`, failed > 0 && `${plural(failed, "title")} couldn't be`]
      .filter(Boolean)
      .join(", ");
  }

  async function importChosen() {
    if (importButton.getAttribute("aria-busy") === "true") return;
    importButton.setAttribute("aria-busy", "true");
    showProblem();
    const places = importable().filter((row) => row.isChosen).map((row) => row.place);
    const isFollowing = going.size > 0;
    try {
      const answer = await api.post(data.importPath, { places, library: library.changes() });
      library.remember();
      places.forEach((place) => going.add(place));
      show(answer);
      if (!isFollowing) follow();
    } catch (error) {
      showFailure(error, "The server didn't answer. Try again.");
    }
    importButton.setAttribute("aria-busy", "false");
  }

  /** Asks how far the server is, until it is done. */
  async function follow() {
    while (going.size > 0) {
      await new Promise((resolve) => setTimeout(resolve, POLL_MILLIS));
      if (signal.aborted) return;
      try {
        show(await api.get(data.progressPath));
        showProblem();
      } catch (error) {
        showFailure(error, "The server doesn't answer. This page goes on once it does.");
      }
    }
  }

  /** Shows what became of the titles being imported, of all the server tells about. */
  function show(told) {
    const byPlace = new Map(told.map((row) => [row.place, row]));
    const gone = [...going].some((place) => !byPlace.has(place));
    // Stopped on another page or with the server: its folders tell what is left to import
    if (gone) return reload();
    for (const place of going) {
      const row = byPlace.get(place);
      if (!row) continue;
      rows.get(place)?.show(row);
      if (row.isGoing) continue;
      going.delete(place);
      if (row.isProblem) ended.failed++;
      else ended.imported++;
    }
    return draw();
  }

  /** Has the server write the page again. */
  const reload = () => pages.open(location.href, { replaces: true });

  function showFailure(error, message) {
    if (error instanceof SignedOut) return location.reload();
    return showProblem(message);
  }

  function showProblem(message = "") {
    const line = byId("problem");
    line.hidden = !message;
    line.textContent = message;
  }
}
