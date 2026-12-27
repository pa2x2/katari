import { SignedOut } from "../localsource/api.js";
import { byId, element } from "../localsource/dom.js";
import { ask } from "./dialogs.js";

const SIGNED_OUT = "You are signed out, so nothing more can be sent or saved. Sign in again and start over.";
const UNANSWERED = "The server didn't answer, so this may or may not be saved. Look in Local source before you try again.";

/** Saves the title once all its files are sent and sorted, or leaves the page without. */
export class Saving {
  constructor({ title, api, uploads, arranging, panel, library, data }) {
    this.title = title;
    this.api = api;
    this.uploads = uploads;
    this.arranging = arranging;
    this.panel = panel;
    this.library = library;
    this.listPath = data.listPath;
    this.detailsBefore = data.title?.detailsBefore;
    this.button = byId("save");
    this.button.addEventListener("click", () => this.press());
    // As it is after all that can end the wait: a file that was sent or taken out, and the server's answer to it
    title.addEventListener("change", () => this.isWaiting && this.saveWhenReady());
    document.querySelectorAll(`#editor .sticky-head a`).forEach((link) => {
      link.addEventListener("click", (event) => this.leave(event));
    });
    window.addEventListener("beforeunload", (event) => {
      if (this.title.isChanged && !this.isLeaving) event.preventDefault();
    });
  }

  press() {
    if (this.isWaiting || this.isSaving) return;
    this.clearProblem();
    this.isWaiting = true;
    this.uploads.retry();
  }

  saveWhenReady() {
    if (this.uploads.failed.length > 0) {
      this.isWaiting = false;
      this.problem = { message: "Some files couldn't be sent. Try them again, or leave them out." };
      this.title.redraw();
    } else if (this.uploads.isDone && this.arranging.isSettled) {
      this.save();
    }
  }

  async save(overOthers = false) {
    this.isWaiting = false;
    this.isSaving = true;
    this.title.redraw();
    try {
      const { saved, problem } = await this.api.save(this.changes(overOthers));
      if (saved) {
        this.library.remember();
        this.isLeaving = true;
        location.assign(saved);
        return;
      }
      this.isSaving = false;
      await this.answerProblem(problem);
    } catch (error) {
      this.isSaving = false;
      this.problem = { message: error instanceof SignedOut ? SIGNED_OUT : UNANSWERED };
    }
    this.title.redraw();
  }

  changes(overOthers) {
    const { title } = this;
    return {
      key: title.key,
      type: title.type ?? "MANGA",
      details: { ...title.draft().details, title: title.isNew ? title.name : title.details.title },
      newFiles: title.newFiles.map(({ path, isPictureFolder, sha256, modifiedAt }) => ({ path, isPictureFolder, sha256, modifiedAt })),
      removedFiles: [...title.removed],
      writtenDetails: title.writtenDetails,
      detailsBefore: this.detailsBefore,
      filesBefore: Object.fromEntries(title.accountFiles),
      overOthers,
      library: this.library.changes(),
    };
  }

  async answerProblem(problem) {
    if (problem.filesGone?.length > 0) {
      this.isWaiting = true;
      this.uploads.sendAgain(problem.filesGone);
    } else if (problem.chapter) {
      this.panel.showNumberProblem(problem.chapter, problem.message);
    } else if (problem.isChangedMeanwhile) {
      const isOver = await ask({
        heading: "Changed meanwhile",
        text: `${problem.message} Your changes here would replace that.`,
        confirm: "Save anyway",
      });
      if (isOver) await this.save(true);
    } else {
      this.problem = problem;
      if (problem.isAboutName) byId("title").focus();
    }
  }

  async leave(event) {
    if (!this.title.isChanged) return;
    event.preventDefault();
    const isLeft = await ask({
      heading: this.title.isNew ? "Discard this title?" : "Discard your changes?",
      text: this.title.isNew ? "Nothing of it is kept on the server." : "The title stays as it was.",
      confirm: "Discard",
      isDanger: true,
    });
    if (!isLeft) return;
    this.isLeaving = true;
    location.assign(this.listPath);
  }

  clearProblem() {
    this.problem = undefined;
  }

  draw() {
    this.button.setAttribute("aria-busy", String(Boolean(this.isWaiting || this.isSaving)));
    this.button.title = this.isWaiting ? "As soon as all files are sent" : "";
    const isSignedOut = this.uploads.isSignedOut || this.arranging.failed instanceof SignedOut;
    const problem = isSignedOut ? { message: SIGNED_OUT } : this.problem ?? (this.title.detailsProblem && { message: this.title.detailsProblem });
    showProblem(byId("problem"), problem?.isAboutName ? undefined : problem);
    showProblem(byId("title-problem"), problem?.isAboutName ? problem : undefined);
    byId("title").setAttribute("aria-invalid", String(Boolean(problem?.isAboutName)));
  }
}

function showProblem(line, problem) {
  const isNew = line.dataset.message !== problem?.message;
  line.hidden = !problem;
  if (!isNew) return;
  line.dataset.message = problem?.message ?? "";
  line.replaceChildren(...[
    problem?.message,
    problem?.link && " ",
    problem?.link && element("a", { href: problem.link }, problem.linkText),
  ].filter(Boolean));
  if (problem) line.scrollIntoView({ block: "center" });
}
