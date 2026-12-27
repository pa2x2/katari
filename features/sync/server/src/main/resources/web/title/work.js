import { SignedOut } from "../localsource/api.js";
import { Arranging } from "./arranging.js";
import { nameOf } from "./file-names.js";
import { Uploads } from "./uploads.js";

// Long enough for what is typed to be saved as a whole
const SETTLE_MS = 700;
// For how long changes of the same kind are undone together
const TOGETHER_MS = 10000;
const SIGNED_OUT = "You are signed out, so nothing more can be sent or saved. Sign in again and start over.";
const UNANSWERED = "The server didn't answer.";

/**
 * A title in the works: its files on their way to the server, and what is changed of it, which is saved once it can be.
 * A new title is saved when all its files are there. One the account has is saved after each change, and with the files
 * that are added once they are sent.
 *
 * "change" says that anything about it changed, "progress" that more of a file has gone, and "saved" that all until then
 * is kept: `what` that was, and how to `undo` it, or that a new title `isAdded` with it.
 */
export class TitleWork extends EventTarget {
  constructor(title, { api, line, detailsBefore }) {
    super();
    this.title = title;
    this.api = api;
    this.detailsBefore = detailsBefore;
    this.isAdding = title.isNew;
    this.uploads = new Uploads(title, api, line);
    this.arranging = new Arranging(title, api, this.uploads);
    /** Whether nothing is saved yet, as the person is still at it. */
    this.isHeld = false;
    /** Whether the title's own page is open. */
    this.isOpen = false;
    this.kept = title.snapshot();
    this.saidLast = this.isAdding ? undefined : says(this.changes());
    title.addEventListener("change", () => this.changed());
    this.uploads.addEventListener("progress", () => this.dispatchEvent(new Event("progress")));
  }

  changed() {
    // What didn't work may do so now
    if (this.problem && this.problem.version !== this.title.version) this.problem = undefined;
    this.saveWhenReady();
    this.dispatchEvent(new Event("change"));
  }

  hold() {
    this.isHeld = true;
  }

  release() {
    this.isHeld = false;
    this.changed();
  }

  get isUnsaved() {
    return this.isAdding ? this.title.isNew : says(this.changes()) !== this.saidLast;
  }

  /** Whether some of its files, or a new title as a whole, are on their way. */
  get isSending() {
    if (this.isStopped || this.isHeld || this.failure) return false;
    return this.isAdding ? this.title.isNew : !this.uploads.isSettled;
  }

  get isUnfinished() {
    return !this.isStopped && (Boolean(this.isSaving) || !this.uploads.isSettled || Boolean(this.failure) || this.isUnsaved);
  }

  /** Its files that came from this browser, until all that is sent with them has arrived. */
  get filesOnTheWay() {
    if (this.isStopped) return [];
    return [...this.title.files.values()].filter((file) => (file.source || file.pictures) && !file.hasArrived);
  }

  arrived() {
    this.filesOnTheWay.forEach((file) => (file.hasArrived = Boolean(file.sha256)));
  }

  /** Why it isn't sent or saved, with what can be done about that. */
  get failure() {
    if (this.isStopped) return undefined;
    if (this.uploads.isSignedOut || this.arranging.failed instanceof SignedOut) return { message: SIGNED_OUT };
    if (this.problem) return this.problem;
    const { failed, isSettled } = this.uploads;
    if (failed.length === 0 || !isSettled) return undefined;
    return {
      message: failed.length === 1 ? failed[0].problem : `${nameOf(failed[0].path)}: ${failed[0].problem}`,
      action: "Try again",
      onAction: () => this.uploads.retry(),
    };
  }

  saveWhenReady() {
    clearTimeout(this.timer);
    if (this.isStopped || this.isHeld || this.isSaving || this.problem) return;
    if (!this.uploads.isSettled || !this.arranging.isSettled || !this.isUnsaved) return;
    if (this.isAdding && this.uploads.failed.length > 0) return;
    this.timer = setTimeout(() => this.save(), this.isAdding ? 0 : SETTLE_MS);
  }

  async save(overOthers = false) {
    this.problem = undefined;
    this.isSaving = true;
    const { title } = this;
    const { what, version } = title;
    const changes = this.changes();
    const kept = title.snapshot();
    let answer;
    try {
      answer = await this.api.save({
        ...changes,
        detailsBefore: this.detailsBefore,
        filesBefore: Object.fromEntries(title.accountFiles),
        overOthers,
      });
    } catch (error) {
      answer = { problem: { message: error instanceof SignedOut ? SIGNED_OUT : UNANSWERED } };
    }
    this.isSaving = false;
    if (this.isStopped) return;
    if (answer.saved) {
      this.detailsBefore = answer.saved.detailsBefore;
      title.saved(changes, answer.saved.key);
      this.saidLast = says({ ...changes, newFiles: [], removedFiles: [], writtenDetails: undefined, library: [] });
      this.tellSaved(what, kept);
    } else {
      this.fail(answer.problem, version);
    }
    title.redraw();
  }

  tellSaved(what, kept) {
    const now = Date.now();
    const isMore = this.last?.what === what && now - this.last.at < TOGETHER_MS;
    const before = isMore ? this.last.before : this.kept;
    this.kept = kept;
    this.last = { what, before, at: now };
    const isUndone = what === UNDONE;
    this.dispatchEvent(Object.assign(new Event("saved"), {
      what,
      isAdded: this.isAdding,
      undo: isUndone ? undefined : () => this.title.as(UNDONE, () => this.title.restore(before)),
    }));
  }

  fail(problem, version) {
    const gone = problem.filesGone ?? [];
    if (gone.length > 0 && this.uploads.sendAgain(gone)) return;
    this.problem = {
      ...problem,
      version,
      message: gone.length > 0 ? "The server doesn't have the files for this any more." : problem.message,
      action: problem.isChangedMeanwhile ? "Save anyway" : "Try again",
      onAction: () => this.save(problem.isChangedMeanwhile),
    };
  }

  /** What the server is to change of the title, without the files that aren't sent. */
  changes() {
    const { title } = this;
    const sent = title.newFiles.filter(({ sha256 }) => sha256);
    const missing = title.newFiles.filter(({ path, sha256 }) => !sha256 && !title.accountFiles.has(path));
    const { details } = title.draft();
    return {
      key: title.key,
      type: title.type ?? "MANGA",
      details: withoutFiles({ ...details, title: title.isNew ? title.name : title.details.title }, new Set(missing.map(({ path }) => path))),
      newFiles: sent.map(({ path, isPictureFolder, sha256, modifiedAt }) => ({ path, isPictureFolder, sha256, modifiedAt })),
      removedFiles: [...title.removed],
      writtenDetails: title.writtenDetails,
      library: title.deviceChanges(),
    };
  }

  /** Leaves out what isn't sent or saved: all of a new title, and else the files that didn't get through. */
  giveUp() {
    if (this.isAdding) return this.stop();
    this.uploads.isSignedOut = false;
    if (this.problem) this.title.restore(this.kept);
    this.problem = undefined;
    this.title.takeBack(this.title.newFiles.filter(({ sha256 }) => !sha256).map(({ path }) => path), this.kept);
  }

  stop() {
    this.isStopped = true;
    clearTimeout(this.timer);
    this.arranging.stop();
    this.uploads.stop();
    this.dispatchEvent(new Event("change"));
  }
}

const UNDONE = "Undone";

const says = ({ details, newFiles, removedFiles, writtenDetails, library }) =>
  JSON.stringify([details, newFiles, removedFiles, writtenDetails, library]);

/** `details` without what they say of the files at `paths`. */
function withoutFiles(details, paths) {
  if (paths.size === 0) return details;
  const left = (tracks) => tracks?.filter(({ file }) => !paths.has(file));
  const leftPicture = (path) => (paths.has(path) ? undefined : path);
  return {
    ...details,
    cover: leftPicture(details.cover),
    background: leftPicture(details.background),
    chapters: details.chapters?.filter(({ file }) => !paths.has(file)).map((chapter) => ({
      ...chapter,
      preview: leftPicture(chapter.preview),
      subtitles: left(chapter.subtitles),
      audio: left(chapter.audio),
    })),
  };
}
