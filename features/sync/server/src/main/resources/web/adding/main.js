// The page the titles found in what was dropped are checked on before they are added. Their files are sent meanwhile.
// Once they are added, all that is left goes on without this page (work.js).
import { ask } from "../localsource/dialogs.js";
import { byId } from "../localsource/dom.js";
import { takeFiles } from "../localsource/drops.js";
import { LibraryChoice } from "../localsource/library.js";
import { pageData } from "../localsource/pages.js";
import { showUnused } from "../localsource/unused-files.js";
import { plural } from "../localsource/words.js";
import { DetailsDialog } from "../editor/details.js";
import { unplacedFiles } from "../editor/unplaced.js";
import { nameOf } from "../title/file-names.js";
import { DraftRow } from "./draft-row.js";
import { Drafts } from "./drafts.js";
import { OpenDraft, takeChapterParts } from "./open-draft.js";

export function openAdding({ data, api, line, works, pages, signal }) {
  const drafts = new Drafts({ api, line, picturesPath: data.picturesPath });
  const details = new DetailsDialog({ api, signal });
  const library = new LibraryChoice(pageData("add-data").profiles, { kind: () => drafts.type ?? "mixed" });
  const rows = new Map();
  const parts = takeChapterParts();
  // The one title whose chapters are shown, and the one that was opened or folded last
  let opened;
  let lastToggled;
  let isAdded = false;

  drafts.addEventListener("change", draw, { signal });
  drafts.addEventListener("progress", ({ work }) => {
    rows.get(work)?.showStatus();
    if (opened?.work === work) opened.list.progressed();
  }, { signal });
  signal.addEventListener("abort", () => isAdded || drafts.discard());
  takeFiles({ signal, invitation: "Drop to add titles", onFiles: (files) => drafts.find(files) });
  byId("discard").addEventListener("click", leave);
  byId("add").addEventListener("click", add);
  byId("combine").addEventListener("click", () => drafts.combine(drafts.all));
  const { incoming } = pages;
  pages.incoming = undefined;
  if (incoming) drafts.find(incoming);
  draw();
  return {
    get isUnfinished() {
      return !isAdded && drafts.all.length > 0;
    },
    mayLeave: () => ask({
      heading: drafts.all.length === 1 ? "Discard this title?" : `Discard ${plural(drafts.all.length, "title")}?`,
      text: "Nothing is added yet.",
      confirm: "Discard",
      isDanger: true,
    }),
  };

  function open(work) {
    opened?.close();
    opened = work && new OpenDraft(work, rows.get(work), { parts, api, signal });
  }

  function toggle(work) {
    lastToggled = work;
    open(opened?.work === work ? undefined : work);
    draw();
  }

  async function leave() {
    await opened?.closeChapter();
    return pages.open(data.listPath, { replaces: true });
  }

  function draw() {
    const { all, isLooking, problem, unused } = drafts;
    const isEmpty = all.length === 0;
    byId("heading").textContent = isLooking && isEmpty ? "Looking through the files…" : isEmpty ? "Add titles" : `${plural(all.length, "title")} found`;
    byId("adding-actions").hidden = isEmpty;
    byId("add").textContent = `Add ${all.length === 1 ? "title" : plural(all.length, "title")}`;
    byId("drop-place").hidden = !isEmpty || isLooking;
    byId("found").hidden = isEmpty;
    byId("combine").hidden = all.length < 2;
    byId("problem").hidden = !problem;
    byId("problem").textContent = problem ?? "";
    if (byId("library")) byId("library").hidden = isEmpty;
    library.draw();
    drawRows(all);
    showUnused(byId("unused"), [
      ...unused.map((path) => ({ name: nameOf(path), about: "Katari can't use this file" })),
      ...all.flatMap(({ title }) => unplacedFiles(title)),
    ]);
  }

  function drawRows(all) {
    for (const work of all) {
      if (!rows.has(work)) rows.set(work, new DraftRow(work, { data, api, details, drafts, onToggle: toggle }));
    }
    if (opened && !all.includes(opened.work)) open(undefined);
    const shown = all.map((work) => rows.get(work).element);
    const list = byId("drafts");
    if (shown.length !== list.children.length || shown.some((row, index) => row !== list.children[index])) list.replaceChildren(...shown);
    [...rows.keys()].filter((work) => !all.includes(work)).forEach((work) => rows.delete(work));
    if (all.length === 1 && !opened && lastToggled !== all[0]) {
      [lastToggled] = all;
      open(lastToggled);
    }
    for (const work of all) rows.get(work).draw(drafts.problemOf(work), opened?.work === work);
    opened?.draw();
  }

  function add() {
    const wrong = drafts.all.find((work) => drafts.problemOf(work));
    if (wrong) return showProblem(wrong);
    isAdded = true;
    for (const work of drafts.all) {
      library.changes().forEach(({ device, inLibrary, ...where }) => work.title.setDevice(device, inLibrary, where));
      works.add(work);
      work.release();
    }
    library.remember();
    return leave();
  }

  function showProblem(work) {
    const { chapter, message } = drafts.problemOf(work);
    if (!chapter) return rows.get(work).focus();
    if (opened?.work !== work) toggle(work);
    return opened.panel.showNumberProblem(chapter, message);
  }
}
