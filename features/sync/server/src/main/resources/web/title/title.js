import { capitalized, plural, wordsFor } from "../localsource/words.js";
import { endingOf, folderOf, freePath } from "./file-names.js";
import { mergePictureFolders, splitPictureFolders } from "./picture-folders.js";

const PICTURE_NAMES = { cover: "Cover", background: "Background" };

/**
 * A title as the person has it: its files, and what is set of it.
 *
 * `details` has what is set of the title itself, by the names details.json has for it: a field that isn't there is left
 * to what the title's files say, and an empty one is set to nothing. `chapters` has every chapter with all that is
 * shown of it. While `isListed` is false they are those the files' names give, and follow the files. `leftOut` has the
 * paths of the files that aren't shown for their names; any other that comes takes the place its name gives it.
 *
 * "change" has pages draw it again, once for all that happened at a time. "rearrange" asks the server to
 * sort the files again.
 */
export class Title extends EventTarget {
  constructor({ title, picturesPath, name = "", isNamedByFolder = false }) {
    super();
    this.picturesPath = picturesPath;
    this.isNew = !title;
    this.key = title?.key;
    this.folder = title?.folder;
    // By path: { path, isPictureFolder, sha256, size, modifiedAt, sender, isNew, source, sent, problem }, and whether a picture `isChosen`
    this.files = new Map((title?.files ?? []).map((file) => [file.path, { ...file, isNew: false }]));
    // The content of each file the account had when the page was opened, by path
    this.accountFiles = new Map([...this.files.values()].map((file) => [file.path, file.sha256]));
    // Paths of files the account has that go when the title is saved
    this.removed = new Set();
    const { chapters, leftOut: _, ...details } = title?.details ?? {};
    this.details = details;
    this.arrangement = title?.arrangement;
    this.leftOut = this.arrangement?.leftOut ?? [];
    this.chosenType = title?.type;
    this.isListed = Boolean(chapters);
    this.chapters = structuredClone(this.arrangement?.listed ?? this.arrangement?.named ?? []);
    // The text of a details.json that was dropped in, until the server has read it
    this.detailsText = undefined;
    // That text once `details` are what it says, for its notes to stay
    this.writtenDetails = undefined;
    // Why what a details.json says isn't shown
    this.detailsProblem = title?.detailsProblem &&
      `This title's details.json can't be read. Any change here replaces it. ${title.detailsProblem}`;
    // What was shown of a listed chapter before the server could read its file, by path
    this.guesses = new Map();
    // What a new title's folder or files are called
    this.suggestedName = name;
    this.isNamedByFolder = isNamedByFolder;
    // By id: whether the title is, or is to be, in the library of each device, and where it joins it
    this.devices = new Map();
    this.accountDevices = new Map();
    // Names what was changed last, for the person to see what was saved
    this.what = undefined;
    // Grows with every change that the server's answer to an earlier question doesn't know of
    this.version = 0;
  }

  get type() {
    return this.chosenType ?? this.arrangement?.type;
  }

  get found() {
    return this.arrangement?.found ?? {};
  }

  get name() {
    return this.details.title ?? this.found.title ?? this.folder ?? this.nameInBook ?? this.suggestedName;
  }

  /** What a book in one file is called inside, which says more than the name of a file somebody downloaded. */
  get nameInBook() {
    if (this.type !== "BOOK" || this.isNamedByFolder || this.chapters.length !== 1) return undefined;
    return this.files.get(this.chapters[0].file)?.sha256 && this.chapters[0].name;
  }

  /** Whether the title opens straight away, as the server has a new one in one file do. */
  get isSingle() {
    return this.details.singleChapter ?? (this.isNew && this.chapters.length === 1);
  }

  /** What is shown of the title's `field`: what is set, or else what its files say. */
  value(field) {
    return this.details[field] ?? this.found[field];
  }

  set(field, value) {
    this.as("Details changed", () => {
      this.details[field] = value;
      this.changed({ rearrange: this.isNew && field === "title" });
    });
  }

  /** Calls all that `change` changes `what`, unless it is part of a change that has a name. */
  as(what, change) {
    if (this.naming) return change();
    this.naming = what;
    try {
      return change();
    } finally {
      this.naming = undefined;
    }
  }

  /** After the person changed anything. With `rearrange`, the server may sort the files differently for it. */
  changed({ rearrange = false } = {}) {
    this.what = this.naming ?? "Changes saved";
    this.version++;
    if (rearrange) this.dispatchEvent(new Event("rearrange"));
    this.redraw();
  }

  redraw() {
    if (this.isRedrawing) return;
    this.isRedrawing = true;
    queueMicrotask(() => {
      this.isRedrawing = false;
      this.dispatchEvent(new Event("change"));
    });
  }

  chooseType(type) {
    this.chosenType = type;
    // Only of comics is a folder of pictures one chapter
    this.files = splitPictureFolders(this.files);
    this.isListed = false;
    this.leftOut = [];
    this.changed({ rearrange: true });
  }

  /** Adds files, each { path, file }, in place of those that are at the same paths. */
  addFiles(files) {
    this.as(`${plural(files.length, "file")} added`, () => this.putFiles(files));
  }

  putFiles(files) {
    for (const { path, file } of files) {
      this.files.get(path)?.upload?.cancel();
      this.files.set(path, {
        path,
        isPictureFolder: false,
        size: file.size,
        modifiedAt: file.lastModified,
        isNew: true,
        source: file,
        sent: 0,
      });
      this.removed.delete(path);
    }
    this.showNamed(files.map(({ path }) => path));
  }

  /** Has the files at `paths` shown where their names put them. */
  showNamed(paths) {
    const shown = new Set(paths);
    this.leftOut = this.leftOut.filter((path) => !shown.has(path));
    this.changed({ rearrange: true });
  }

  /** Has the chapter in the file at `path` shown, also where its name says nothing that Katari could place it by. */
  addChapter(path) {
    if (this.leftOut.includes(path)) return this.showNamed([path]);
    this.list();
    this.chapters.push({ file: path });
    this.changed({ rearrange: true });
  }

  /** Deletes the chapters at `paths`, with the files that are only there for them. */
  removeChapters(paths) {
    this.as(`${this.called(paths)} deleted`, () => {
      this.list();
      this.removeFiles([...new Set([...paths, ...this.filesOfChapters(paths)])]);
    });
  }

  /** Takes files out of the title, which are deleted where the account has them. */
  removeFiles(paths) {
    this.as(`${plural(paths.length, "file")} deleted`, () => this.dropFiles(paths));
  }

  dropFiles(paths) {
    const gone = new Set(paths);
    gone.forEach((path) => {
      const file = this.files.get(path);
      file?.upload?.cancel();
      // One that was dropped in over a file the account has goes with that one
      if (this.accountFiles.has(path)) this.removed.add(path);
      this.files.delete(path);
    });
    this.leftOut = this.leftOut.filter((path) => !gone.has(path));
    for (const field of ["cover", "background"]) if (gone.has(this.details[field])) delete this.details[field];
    this.chapters = this.chapters.filter((chapter) => !gone.has(chapter.file));
    for (const chapter of this.chapters) {
      if (gone.has(chapter.preview)) delete chapter.preview;
      for (const kind of ["subtitles", "audio"]) {
        if (chapter[kind]) chapter[kind] = chapter[kind].filter((track) => !gone.has(track.file));
      }
    }
    this.changed({ rearrange: true });
  }

  /** Before a chapter is changed: from now on the chapters are what the page says, not what the names give. */
  list() {
    if (this.isListed) return;
    this.isListed = true;
    this.chapters = structuredClone(this.chapters);
    for (const chapter of this.chapters) this.guessed(chapter);
  }

  guessed(chapter) {
    if (this.type !== "ANIME" && this.files.has(chapter.file) && !this.files.get(chapter.file).sha256) {
      this.guesses.set(chapter.file, structuredClone(chapter));
    }
  }

  chapter(path) {
    return this.chapters.find((chapter) => chapter.file === path);
  }

  /** What the chapters at `paths` are called in what is said of them: "Chapter 3", or "4 chapters". */
  called(paths) {
    const { chapter } = wordsFor(this.type);
    if (paths.length > 1) return plural(paths.length, chapter);
    const number = this.chapter(paths[0])?.number;
    return number === undefined ? capitalized(chapter) : `${capitalized(chapter)} ${number}`;
  }

  /** Changes fields of the chapters at `paths` to what `change` makes of each; a field that is undefined goes. */
  changeChapters(paths, change, options) {
    this.as(`${this.called(paths)} changed`, () => this.putChapters(paths, change, options));
  }

  putChapters(paths, change, options) {
    this.list();
    const chosen = new Set(paths);
    this.chapters.filter((chapter) => chosen.has(chapter.file)).forEach((chapter, index) => {
      for (const [field, value] of Object.entries(change(chapter, index))) {
        if (value === undefined) delete chapter[field];
        else chapter[field] = value;
      }
    });
    this.changed(options);
  }

  /** Puts the chapters at `paths` before the one at `before`, or last without one, in the part called `part`. */
  moveChapters(paths, before, part) {
    this.as(`${this.called(paths)} moved`, () => this.putInPlace(paths, before, part));
  }

  putInPlace(paths, before, part) {
    this.list();
    const chosen = new Set(paths);
    const moved = this.chapters.filter((chapter) => chosen.has(chapter.file));
    const others = this.chapters.filter((chapter) => !chosen.has(chapter.file));
    const at = before ? others.findIndex((chapter) => chapter.file === before) : others.length;
    for (const chapter of moved) {
      if (part) chapter.group = part;
      else delete chapter.group;
    }
    this.chapters = [...others.slice(0, at), ...moved, ...others.slice(at)];
    // Another chapter may be first now, which is where the title's cover and details are found
    this.changed({ rearrange: true });
  }

  /** Puts the chapters at `paths` at the end of the part called `part`, after all others where that is a new one. */
  moveToPart(paths, part) {
    const chosen = new Set(paths);
    const others = this.chapters.filter((chapter) => !chosen.has(chapter.file));
    const last = others.findLastIndex((chapter) => (chapter.group ?? "") === part);
    this.moveChapters(paths, last < 0 ? undefined : others[last + 1]?.file, part);
  }

  /** Puts the chapters back in the order the files' names give. */
  sortByName() {
    this.as("Sorted by name", () => this.putInNamedOrder());
  }

  putInNamedOrder() {
    const order = new Map(this.arrangement.named.map((chapter, index) => [chapter.file, index]));
    const place = (chapter) => order.get(chapter.file) ?? order.size;
    this.chapters = this.chapters.toSorted((a, b) => place(a) - place(b));
    this.isListed = JSON.stringify(this.chapters.map(comparable)) !== JSON.stringify(this.arrangement.named.map(comparable));
    this.changed({ rearrange: true });
  }

  get parts() {
    return [...new Set(this.chapters.map((chapter) => chapter.group).filter(Boolean))];
  }

  /** What the server is asked to sort. */
  draft() {
    return {
      key: this.key,
      type: this.chosenType,
      files: [...this.files.values()].map(({ path, isPictureFolder, sha256 }) => ({ path, isPictureFolder, sha256 })),
      detailsText: this.detailsText,
      details: {
        ...this.details,
        title: this.name || undefined,
        chapters: this.isListed ? this.chapters : undefined,
        leftOut: this.leftOut,
      },
    };
  }

  /** Takes in what the server made of a draft that was as the title still is but for what has been sent since. */
  arrange(arrangement, draft) {
    arrangement.systemFiles.forEach((path) => this.files.delete(path));
    this.files = mergePictureFolders(this.files, new Set(arrangement.pictureFolders));
    this.files.forEach((file) => (file.isSorted = true));
    this.arrangement = arrangement;
    if (draft.detailsText) this.takeDetails(arrangement, draft.detailsText);
    if (this.isListed) {
      const known = new Set(this.chapters.map((chapter) => chapter.file));
      this.chapters = structuredClone(arrangement.listed ?? this.chapters);
      const named = new Map(arrangement.named.map((chapter) => [chapter.file, chapter]));
      for (const chapter of this.chapters) {
        if (!known.has(chapter.file)) this.guessed(chapter);
        this.fillIn(chapter, named.get(chapter.file), draft);
      }
    } else {
      this.chapters = structuredClone(arrangement.named);
    }
    this.redraw();
  }

  takeDetails({ written, writtenProblem, leftOut }, text) {
    this.detailsText = undefined;
    this.detailsProblem = writtenProblem && `The details.json you added can't be read, so it was left out. ${writtenProblem}`;
    if (!written) return;
    this.writtenDetails = text;
    const { chapters, leftOut: _, ...details } = written;
    this.details = details;
    this.leftOut = leftOut;
    this.isListed = Boolean(chapters);
    // Written by the person, so nothing their files say inside goes in place of it
    if (chapters) this.chapters = chapters;
    this.guesses.clear();
  }

  /** Once the server has read the chapter's file: what it says goes where nobody wrote anything else since. */
  fillIn(chapter, read, draft) {
    const guess = this.guesses.get(chapter.file);
    if (!guess || !read || !draft.files.find((file) => file.path === chapter.file)?.sha256) return;
    this.guesses.delete(chapter.file);
    for (const field of ["name", "number", "group", "date"]) {
      if (chapter[field] === guess[field] && read[field] !== undefined) chapter[field] = read[field];
    }
  }

  /** Where the page can show the picture at `path` from. */
  pictureAddress(path) {
    const file = this.files.get(path);
    if (!file) return undefined;
    if (file.source) return (file.address ??= URL.createObjectURL(file.source));
    return file.sender ? undefined : `${this.picturesPath}/${file.sha256}`;
  }

  /**
   * Makes `picture` the title's own `field`, its cover or background. It is kept as the picture named so, which a
   * title needs no details for; the one it had goes, or devices would find two.
   */
  setPicture(field, picture) {
    return this.as(`${PICTURE_NAMES[field]} changed`, () => this.putPicture(field, picture));
  }

  putPicture(field, picture) {
    const ending = endingOf(picture.name);
    let path = field + ending;
    for (let count = 2; this.isShownElsewhere(path, field); count++) path = `${field} ${count}${ending}`;
    const before = this.arrangement?.[field];
    if (before && before !== path && !this.isShownElsewhere(before, field)) this.removeFiles([before]);
    this.addFiles([{ path, file: picture }]);
    this.files.get(path).isChosen = true;
    // A device keeps the file its person put there, which this then stands before
    if (before && before !== path) this.details[field] = path;
    return path;
  }

  /** Whether the title shows the picture at `path`, as its cover, its background or a still, but for `field`. */
  isShownElsewhere(path, field) {
    const others = ["cover", "background"].filter((other) => other !== field);
    return others.some((other) => this.ownPictures(other).includes(path)) || this.chapters.some((chapter) => chapter.preview === path);
  }

  /** Where the title's `field` may lie: as it is set, and as the server last found it among the files. */
  ownPictures(field) {
    return [this.details[field], this.arrangement?.[field]];
  }

  /** Makes the picture at `path`, one of the title's files, its `field`. */
  usePicture(field, path) {
    this.as(`${PICTURE_NAMES[field]} changed`, () => {
      this.details[field] = path;
      this.changed({ rearrange: true });
    });
  }

  /** Takes the title's `field` away, with its file unless the title shows that in another place too. */
  removePicture(field) {
    this.as(`${PICTURE_NAMES[field]} removed`, () => {
      const path = this.arrangement[field];
      const isShared = this.details[field] === path && this.isShownElsewhere(path, field);
      delete this.details[field];
      if (isShared) this.changed({ rearrange: true });
      else this.removeFiles([path]);
    });
  }

  /** Gives the chapter at `path` the still `picture`, in a folder Katari keeps out of the chapters. */
  setStill(path, picture) {
    this.as(`${this.called([path])} changed`, () => this.putStill(path, picture));
  }

  putStill(path, picture) {
    const still = `.previews/${path.replaceAll("/", " - ")}${endingOf(picture.name)}`;
    this.removeStill(path, still);
    this.addFiles([{ path: still, file: picture }]);
    this.changeChapters([path], () => ({ preview: still }));
  }

  /** Takes the still of the chapter at `path` away, whose file goes unless it is `kept` or shown in another place. */
  removeStill(path, kept) {
    this.as(`${this.called([path])} changed`, () => this.dropStill(path, kept));
  }

  dropStill(path, kept) {
    const { preview } = this.chapter(path);
    if (!preview) return;
    this.changeChapters([path], () => ({ preview: undefined }), { rearrange: true });
    if (preview !== kept && !this.isShownElsewhere(preview)) this.removeFiles([preview]);
  }

  /** Has the chapter in the file at `path` be in `file` from now on, with all else that is set of it. */
  replaceChapter(path, file) {
    this.as("File replaced", () => {
      const folder = folderOf(path);
      const place = folder ? `${folder}/${file.name}` : file.name;
      const to = place === path ? path : freePath(this, place);
      this.addFiles([{ path: to, file }]);
      if (to === path) return;
      if (this.isListed) this.chapter(path).file = to;
      this.guesses.delete(path);
      this.removeFiles([path]);
    });
  }

  /**
   * Takes what the person set of `other`, which becomes part of this new title, but for what is set of this already.
   * This has the files that `other` was `found` in.
   */
  takeOver(other, found) {
    this.as("Titles combined", () => {
      this.suggestedName ||= other.name;
      const { cover: _, background: __, ...set } = other.details;
      this.details = { ...set, ...this.details };
      for (const field of ["cover", "background"]) {
        const picture = other.files.get(other.arrangement?.[field]);
        if (picture?.isChosen) this.details[field] ??= this.setPicture(field, picture.source);
      }
      this.takeOverChapters(other, this.takeOverFiles(other, found));
      this.changed({ rearrange: true });
    });
  }

  /** Has the files of `other` here as it has them now. Returns where each of them lies here, by its path there. */
  takeOverFiles(other, found) {
    const places = new Map([...this.files.values()].map(({ source, path }) => [source, path]));
    const placed = new Map();
    const kept = new Set();
    for (const { path, source, pictures, isChosen } of other.files.values()) {
      const sources = pictures?.map(({ file }) => file) ?? [source];
      sources.forEach((file) => kept.add(file));
      const place = places.get(sources[0]);
      if (place) {
        placed.set(path, pictures ? folderOf(place) : place);
      } else if (source && !isChosen) {
        placed.set(path, freePath(this, path));
        this.putFiles([{ path: placed.get(path), file: source }]);
      }
    }
    this.dropFiles(found.filter((file) => places.has(file) && !kept.has(file)).map((file) => places.get(file)));
    return placed;
  }

  /** Has the chapters of `other` be as they are set there, with their files where they are `placed` here. */
  takeOverChapters(other, placed) {
    if (!other.isListed) return;
    const tracks = (all) => all?.filter(({ file }) => placed.has(file)).map((track) => ({ ...track, file: placed.get(track.file) }));
    const here = (chapter) => ({
      ...chapter,
      file: placed.get(chapter.file),
      preview: placed.get(chapter.preview),
      subtitles: tracks(chapter.subtitles),
      audio: tracks(chapter.audio),
    });
    this.isListed = true;
    this.chapters.push(...other.chapters.filter(({ file }) => placed.has(file)).map(here));
    this.leftOut.push(...other.leftOut.filter((path) => placed.has(path)).map((path) => placed.get(path)));
    for (const [path, guess] of other.guesses) if (placed.has(path)) this.guesses.set(placed.get(path), here(guess));
  }

  /** Has the title be in the library of `device`, or not, `where` it joins it. */
  setDevice(device, inLibrary, where, what) {
    this.as(what, () => {
      this.devices.set(device, { inLibrary, ...where });
      this.changed();
    });
  }

  /** What the devices are to do that they weren't asked for yet. */
  deviceChanges() {
    return [...this.devices]
      .filter(([device, wanted]) => JSON.stringify(wanted) !== JSON.stringify(this.accountDevices.get(device)))
      .map(([device, wanted]) => ({ device, ...wanted }));
  }

  /** All that is set of the title as it is now, for `restore` to bring back. */
  snapshot() {
    return {
      files: new Map([...this.files].map(([path, file]) => [path, { ...file }])),
      details: structuredClone(this.details),
      chapters: structuredClone(this.chapters),
      isListed: this.isListed,
      leftOut: [...this.leftOut],
      devices: new Map(this.devices),
    };
  }

  /** Makes the title what it was at `snapshot`. The server keeps files for a day after they were deleted. */
  restore({ files, details, chapters, isListed, leftOut, devices }) {
    this.files.forEach((file) => file.upload?.cancel());
    this.files = new Map([...files].map(([path, file]) => [path, { ...file, upload: undefined, isNew: this.accountFiles.get(path) !== file.sha256 }]));
    this.removed = new Set([...this.accountFiles.keys()].filter((path) => !files.has(path)));
    this.details = structuredClone(details);
    this.chapters = structuredClone(chapters);
    this.isListed = isListed;
    this.leftOut = [...leftOut];
    this.devices = new Map(devices);
    this.changed({ rearrange: true });
  }

  /** Has the files at `paths` be as they were at the snapshot `before`, or not there. */
  takeBack(paths, before) {
    for (const path of paths) {
      this.files.get(path)?.upload?.cancel();
      if (before.files.has(path)) this.files.set(path, { ...before.files.get(path) });
    }
    this.removeFiles(paths.filter((path) => !before.files.has(path)));
  }

  /** After the server saved `changes`, which made the title be under `key`. */
  saved(changes, key) {
    this.key = key;
    this.isNew = false;
    for (const { path, sha256 } of changes.newFiles) {
      this.accountFiles.set(path, sha256);
      const file = this.files.get(path);
      if (file?.sha256 === sha256) file.isNew = false;
    }
    for (const path of changes.removedFiles) {
      this.removed.delete(path);
      if (!changes.newFiles.some((file) => file.path === path)) this.accountFiles.delete(path);
    }
    for (const { device, ...wanted } of changes.library) this.accountDevices.set(device, wanted);
    if (this.writtenDetails === changes.writtenDetails) this.writtenDetails = undefined;
    this.detailsProblem = undefined;
  }

  /** Every file that is only there for the chapters at `paths`: these, and their tracks and stills. */
  filesOfChapters(paths) {
    const chosen = new Set(paths);
    const filesOf = (chapters) =>
      chapters.flatMap((chapter) => [
        chapter.file,
        chapter.preview,
        ...[...(chapter.subtitles ?? []), ...(chapter.audio ?? [])].map((track) => track.file),
      ]);
    const others = new Set([
      ...this.ownPictures("cover"),
      ...this.ownPictures("background"),
      ...filesOf(this.chapters.filter((chapter) => !chosen.has(chapter.file))),
    ]);
    return filesOf(this.chapters.filter((chapter) => chosen.has(chapter.file)))
      .filter((path) => path && !others.has(path) && (this.files.has(path) || chosen.has(path)));
  }

  /** Whether the server has the file at `path` as it is here. */
  isStored(path) {
    const file = this.files.get(path);
    return Boolean(file) && !file.isNew && !file.sender;
  }

  /** What has to be sent to the server before the title can be saved. */
  get newFiles() {
    return [...this.files.values()].filter((file) => file.isNew);
  }
}

/** A chapter's fields in one order, without those that say nothing. */
function comparable({ file, name, number, group, date, summary, preview, filler, subtitles, audio }) {
  return [file, name, number && String(number), group, date, summary, preview, filler, subtitles ?? [], audio ?? []];
}
