// The files Katari can use are known by their endings, which the server lists in the page's file pickers.
const endingsOf = (picker) => new Set(document.getElementById(picker).accept.split(","));
const PICTURES = endingsOf("pick-picture");
const SUBTITLES = endingsOf("pick-subtitles");
const AUDIO = endingsOf("pick-audio");

export const nameOf = (path) => path.slice(path.lastIndexOf("/") + 1);
export const folderOf = (path) => path.slice(0, Math.max(path.lastIndexOf("/"), 0));

/** The ending of the file at `path` with its dot, such as ".jpg". */
export function endingOf(path) {
  const name = nameOf(path);
  const dot = name.lastIndexOf(".");
  return dot > 0 ? name.slice(dot).toLowerCase() : "";
}

export const isPictureFile = (path) => PICTURES.has(endingOf(path));
export const isSubtitleFile = (path) => SUBTITLES.has(endingOf(path));
export const isTrackFile = (path) => isSubtitleFile(path) || AUDIO.has(endingOf(path));

/** `path`, or one like it where the title has another file there. */
export function freePath(title, path) {
  const ending = endingOf(path);
  const start = path.slice(0, path.length - ending.length);
  let free = path;
  for (let count = 2; title.files.has(free); count++) free = `${start} (${count})${ending}`;
  return free;
}
