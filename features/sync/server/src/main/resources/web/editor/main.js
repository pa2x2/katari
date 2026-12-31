// The page of a title. The server writes everything that stays in place (TitlePage.kt), and sorts the title's files as
// the apps would show them (TitleArranging.kt) each time they change. What the person sets is kept in one Title, which
// its TitleWork saves; each part of the page draws itself from it.
import { ask } from "../localsource/dialogs.js";
import { byId, element } from "../localsource/dom.js";
import { takeFiles } from "../localsource/drops.js";
import { pageData } from "../localsource/pages.js";
import { showUnused } from "../localsource/unused-files.js";
import { addToTitle } from "../title/dropped-files.js";
import { isPictureFile } from "../title/file-names.js";
import { Title } from "../title/title.js";
import { TitleWork } from "../title/work.js";
import { ChapterList } from "./chapter-list.js";
import { ChapterPanel } from "./chapter-panel.js";
import { DetailsDialog } from "./details.js";
import { Downloads } from "./downloads.js";
import { showHero } from "./hero.js";
import { takeLoosePictures, useAs } from "./loose-pictures.js";
import { changePicture } from "./picture-window.js";
import { TitleDevices, takeDevices } from "./title-devices.js";
import { unplacedFiles } from "./unplaced.js";

export function openTitle({ data, api, line, works, notices, pages, signal }) {
  const { title: edited, profiles } = pageData("title-data");
  const work = works.find(edited.key) ?? newWork(edited);
  const { title } = work;
  work.isOpen = true;
  works.add(work);
  signal.addEventListener("abort", () => {
    work.isOpen = false;
    title.redraw();
  });

  const details = new DetailsDialog({ api, signal });
  const downloads = new Downloads(title, api, signal);
  const panel = new ChapterPanel(title, downloads, signal);
  const list = new ChapterList(title, panel, downloads, signal);
  const devices = new TitleDevices(title, profiles);
  byId("edit-details").addEventListener("click", () => details.edit(work));
  byId("title-cover").addEventListener("click", () => changePicture(title, "cover", api));
  byId("download-all").addEventListener("click", () => downloads.all());
  byId("change-cover").addEventListener("click", () => changePicture(title, "cover", api));
  byId("change-background").addEventListener("click", () => changePicture(title, "background", api));
  takeLoosePictures(title, signal);
  takeFiles({
    signal,
    invitation: "Drop to add to this title",
    onFiles: (files) => {
      const [{ path, file }] = files;
      if (files.length === 1 && isPictureFile(path) && !path.includes("/")) useAs(title, file);
      else addToTitle(title, files);
    },
  });

  const parts = [
    showHero(title),
    () => devices.draw(),
    () => list.draw(),
    () => panel.draw(),
    () => showUnused(byId("unused"), unplacedFiles(title)),
    () => showProblem(work),
  ];
  const draw = () => parts.forEach((part) => part());
  title.addEventListener("change", draw, { signal });
  work.addEventListener("progress", () => list.progressed(), { signal });
  work.addEventListener("change", () => answerProblem(work, panel, pages), { signal });
  draw();

  function newWork(edited) {
    // What an earlier one offers to undo isn't what this one starts from
    notices.forget(edited.key);
    const title = new Title({ title: edited, picturesPath: data.picturesPath });
    // Before anything is changed, for an undo to bring them back
    takeDevices(title);
    return new TitleWork(title, { api, line, detailsBefore: edited.detailsBefore });
  }
}

/** Has the person deal with what keeps `work` from being saved, where that is more than a line can say. */
async function answerProblem(work, panel, pages) {
  const { problem } = work;
  if (!problem || problem.isAsked) return;
  problem.isAsked = true;
  if (problem.chapter) {
    panel.showNumberProblem(problem.chapter, problem.message);
  } else if (problem.isChangedMeanwhile) {
    const isOver = await ask({
      heading: "Changed meanwhile",
      text: `${problem.message} Your change here would replace that.`,
      confirm: "Save anyway",
    });
    if (isOver) return work.save(true);
    work.stop();
    pages.open(location.href, { replaces: true });
  }
  return undefined;
}

/** Says why the title isn't saved, and what helps. */
function showProblem(work) {
  const line = byId("problem");
  const problem = work.failure ?? (work.title.detailsProblem && { message: work.title.detailsProblem });
  // Those are said where they are about
  const isElsewhere = problem?.chapter || problem?.isChangedMeanwhile;
  line.hidden = !problem || Boolean(isElsewhere);
  line.replaceChildren(...[
    problem?.message,
    problem?.link && " ",
    problem?.link && element("a", { href: problem.link }, problem.linkText),
    problem?.action && element("button", { type: "button", className: "bt t", on: { click: problem.onAction } }, problem.action),
    problem?.action && element("button", { type: "button", className: "bt t", on: { click: () => work.giveUp() } }, "Undo"),
  ].filter(Boolean));
}
