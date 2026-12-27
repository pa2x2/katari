import { button, byId, element } from "../localsource/dom.js";
import { plural, wordsFor } from "../localsource/words.js";
import { chapterName } from "./chapter-list.js";
import { choose, confirmDeletion } from "./dialogs.js";
import { nameOf } from "./file-names.js";
import { placeTrack } from "./tracks.js";

/** The files of the title that nothing of it shows, each with what can be done about that. */
export function showUnplaced(title) {
  const list = byId("unplaced-list");
  return () => {
    const files = (title.arrangement?.unplaced ?? []).filter(({ path }) => title.files.has(path));
    byId("unplaced").hidden = files.length === 0;
    byId("unplaced-count").textContent = plural(files.length, "file");
    list.replaceChildren(...files.map((file) => row(title, file)));
  };
}

function row(title, { path, kind }) {
  const { reason, action, onAction } = ways(title, path)[kind];
  return element(
    "li",
    {},
    element("div", { className: "file-text" }, element("b", { title: path }, nameOf(path)), element("p", { className: "sub" }, reason)),
    action && button(action, "bt t", onAction),
    button(title.accountPaths.has(path) ? "Delete" : "Leave out", "bt t danger", async () => {
      if (await confirmDeletion(title, [path], nameOf(path))) title.removeFiles([path]);
    }),
  );
}

function ways(title, path) {
  const { chapter } = wordsFor(title.type);
  const forEpisode = title.chapters.length > 0
    ? { action: `Choose ${chapter}…`, onAction: () => chooseEpisode(title, path) }
    : {};
  return {
    CHAPTER: { reason: `Not in the list of ${chapter}s`, action: "Add to the list", onAction: () => title.showNamed([path]) },
    SUBTITLES: { reason: `Subtitles that no ${chapter} uses`, ...forEpisode },
    AUDIO: { reason: `Audio that no ${chapter} uses`, ...forEpisode },
    PICTURE: { reason: "Picture, not used", action: "Use as…", onAction: () => usePicture(title, path) },
    OTHER: { reason: "Katari can't use this file" },
  };
}

async function chooseEpisode(title, path) {
  const file = await choose(`Which ${wordsFor(title.type).chapter} is ${nameOf(path)} for?`, title.chapters.map((chapter) => ({
    label: [chapter.number, chapterName(title, chapter)].filter((text) => text !== undefined).join(" · "),
    about: chapter.group,
    value: chapter.file,
  })));
  if (file) placeTrack(title, path, file);
}

async function usePicture(title, path) {
  const field = await choose(`Use ${nameOf(path)} as`, [
    { label: "Cover", value: "cover" },
    { label: "Background", value: "background" },
  ]);
  if (!field) return;
  title.details[field] = path;
  title.changed({ rearrange: true });
}
