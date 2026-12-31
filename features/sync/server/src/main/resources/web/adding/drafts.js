import { valueOf } from "../editor/chapter-list.js";
import { placeInTitle } from "../title/dropped-files.js";
import { endingOf } from "../title/file-names.js";
import { Title } from "../title/title.js";
import { TitleWork } from "../title/work.js";

/** The titles found in what was dropped so far, none of which is added yet. "change" says that anything about them changed. */
export class Drafts extends EventTarget {
  constructor({ api, line, picturesPath }) {
    super();
    this.api = api;
    this.line = line;
    this.picturesPath = picturesPath;
    this.all = [];
    // The files that belong to no title, by where they lay in what was dropped
    this.unused = [];
    // What each draft was found in: its files as { path, file }
    this.sources = new Map();
  }

  /** What all of them are; undefined where they differ. */
  get type() {
    const types = new Set(this.all.map(({ title }) => title.type));
    return types.size === 1 ? [...types][0] : undefined;
  }

  changed() {
    this.dispatchEvent(new Event("change"));
  }

  /** Has the server tell which titles `files` are, and adds them to these. */
  async find(files) {
    const found = await this.ask(files, false);
    if (!found) return;
    this.unused.push(...found.unused);
    this.all.push(...found.works);
    this.problem = this.all.length === 0 ? "None of these files is something Katari can open." : undefined;
    this.changed();
  }

  /** Makes `works` one title, whose files lie in it as they lay together. */
  async combine(works) {
    const files = withoutDoubles(works.flatMap((work) => this.sources.get(work)));
    const found = await this.ask(files, true);
    if (!found) return;
    const [combined] = found.works;
    works.forEach((work) => combined.title.takeOver(work.title, this.sources.get(work).map(({ file }) => file)));
    // In a list of its own, as `works` may be the one there is
    this.all = this.all.with(this.all.indexOf(works[0]), combined);
    works.forEach((work) => this.drop(work));
    this.changed();
  }

  async ask(files, isOneTitle) {
    this.isLooking = true;
    this.problem = undefined;
    this.changed();
    let found;
    try {
      const byPath = new Map(files.map((dropped) => [dropped.path, dropped.file]));
      const { titles, unused } = await this.api.find({ paths: [...byPath.keys()], isOneTitle });
      const works = await Promise.all(titles.map((title) => this.begin(title, byPath)));
      found = { works, unused };
    } catch {
      this.problem = "The server didn't answer. Add the files again.";
    }
    this.isLooking = false;
    if (!found || this.isDiscarded) {
      found?.works.forEach((work) => work.stop());
      this.changed();
      return undefined;
    }
    return found;
  }

  async begin({ name, isNamedByFolder, files }, byPath) {
    const title = new Title({ picturesPath: this.picturesPath, name, isNamedByFolder });
    const work = new TitleWork(title, { api: this.api, line: this.line });
    work.hold();
    this.sources.set(work, files.map(({ dropped }) => ({ path: dropped, file: byPath.get(dropped) })));
    work.addEventListener("change", () => this.changed());
    work.addEventListener("progress", () => this.dispatchEvent(Object.assign(new Event("progress"), { work })));
    await placeInTitle(title, files.map(({ dropped, path }) => ({ path, file: byPath.get(dropped) })));
    return work;
  }

  /** After the person added `files` to `work` themselves. */
  grew(work, files) {
    this.sources.get(work).push(...files);
  }

  drop(work) {
    work.stop();
    this.sources.delete(work);
    this.all = this.all.filter((other) => other !== work);
    if (this.all.length === 0) this.unused = [];
    this.changed();
  }

  discard() {
    this.isDiscarded = true;
    this.all.forEach((work) => work.stop());
  }

  /** What keeps `work` from being added, with the title that has its name where the account has one, or its `chapter`. */
  problemOf({ title }) {
    const name = title.name.trim();
    if (!name) return { message: "Give the title a name.", isAboutName: true };
    const { existing } = title.arrangement ?? {};
    // The server told of it for the name the title had then
    if (existing && isSame(existing.name, name)) return { message: "You already have a title with this name.", existing, isAboutName: true };
    const isAlike = (other) => other.title !== title && other.title.type === title.type && isSame(other.title.name, name);
    if (this.all.some(isAlike)) return { message: "Another title here has this name.", isAboutName: true };
    if (title.arrangement && title.chapters.length === 0) return { message: "Add at least one file to read or watch." };
    const misnumbered = title.chapters.find(({ number }) => number !== undefined && Number.isNaN(valueOf(String(number))));
    return misnumbered && { message: "Write a number, such as 12, 12.5 or 12a.", chapter: misnumbered.file };
  }
}

const isSame = (a, b) => a.trim().normalize().toLowerCase() === b.normalize().toLowerCase();

/** `files`, of which those from different places that lie at the same path get names of their own. */
function withoutDoubles(files) {
  const taken = new Set();
  return files.map(({ path, file }) => {
    const ending = endingOf(path);
    const start = path.slice(0, path.length - ending.length);
    let free = path;
    for (let count = 2; taken.has(free); count++) free = `${start} (${count})${ending}`;
    taken.add(free);
    return { path: free, file };
  });
}
