import { isPictureFile, isTrackFile, nameOf } from "./file-names.js";

const DETAILS_FILE = "details.json";
const BY_NAME = new Intl.Collator(undefined, { numeric: true });

/** The files dropped on the page as { path, file }, each by where it lies in what was dropped. */
export async function droppedFiles(transfer) {
  // The browser takes the list back once the event is over
  const entries = [...transfer.items].filter((item) => item.kind === "file").map((item) => item.webkitGetAsEntry());
  const files = [];
  for (const entry of entries) if (entry) await collect(entry, files);
  return files;
}

async function collect(entry, files) {
  if (entry.isFile) {
    const file = await new Promise((resolve, reject) => entry.file(resolve, reject));
    files.push({ path: entry.fullPath.slice(1).normalize(), file });
    return;
  }
  const reader = entry.createReader();
  for (;;) {
    // Hands out a folder's files some at a time, and none at the end
    const some = await new Promise((resolve, reject) => reader.readEntries(resolve, reject));
    if (some.length === 0) return;
    for (const child of some) await collect(child, files);
  }
}

/** Files from one of the browser's own pickers, as `droppedFiles` has them. */
export const pickedFiles = (files) =>
  files.map((file) => ({ path: (file.webkitRelativePath || file.name).normalize(), file }));

/** Puts the dropped `files` where they belong in the title, and names a new title after them. */
export async function addToTitle(title, files) {
  const [top] = files[0]?.path.split("/") ?? [];
  const isOneFolder = files.every(({ path }) => path.startsWith(`${top}/`));
  const inside = isOneFolder && files.map(({ path, file }) => ({ path: path.slice(top.length + 1), file }));
  const isTitle = isOneFolder && isTitleFolder(title, top, inside);
  if (title.isNew && title.files.size === 0) {
    if (isTitle) title.suggestedName = top;
    else if (files.length === 1 && !isPictureFile(files[0].path)) title.suggestedName = withoutEnding(files[0].path);
  }
  const placed = isTitle ? inside : files;
  const details = placed.find(({ path }) => path === DETAILS_FILE);
  if (details) title.detailsText = await details.file.text();
  // Sent in the order they are read, so what comes first can be looked at first
  title.addFiles(placed.filter((file) => file !== details).sort((a, b) => BY_NAME.compare(a.path, b.path)));
}

/** Whether the one folder that was dropped is the title's own, rather than a part or a chapter of it. */
function isTitleFolder(title, name, inside) {
  if (title.files.size === 0) return !isChapterFolder(title, inside);
  if ([title.folder, title.name].some((known) => known?.toLowerCase() === name.toLowerCase())) return true;
  // Chapters lie in the title's folder or in one of its folders, so a deeper one has the title's own around it
  return inside.some(({ path }) => {
    const folders = path.split("/").length - 1;
    return isPictureFile(path) ? folders >= 2 : folders >= 1 && !isTrackFile(path);
  });
}

/** Whether a folder with these files is the pages of one chapter. */
function isChapterFolder(title, inside) {
  if (title.type && title.type !== "MANGA") return false;
  const pictures = inside.filter(({ path }) => isPictureFile(path));
  return pictures.length > 2 && inside.every(({ path }) => isPictureFile(path) || path === "ComicInfo.xml") &&
    inside.every(({ path }) => !path.includes("/"));
}

const withoutEnding = (path) => nameOf(path).replace(/\.[^.]+$/, "");
