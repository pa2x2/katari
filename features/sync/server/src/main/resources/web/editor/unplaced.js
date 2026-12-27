import { choose, confirmDeletion } from "../localsource/dialogs.js";
import { button } from "../localsource/dom.js";
import { wordsFor } from "../localsource/words.js";
import { nameOf } from "../title/file-names.js";
import { chapterName } from "./chapter-list.js";
import { placeTrack } from "./tracks.js";

/** The files of the title that nothing of it shows, each with what can be done about that, for `showUnused`. */
export function unplacedFiles(title) {
  return (title.arrangement?.unplaced ?? []).filter(({ path }) => title.files.has(path)).map(({ path, kind }) => {
    const { about, action, onAction } = ways(title, path)[kind];
    return {
      name: nameOf(path),
      about,
      actions: [
        action && button(action, "bt t", onAction),
        button(title.accountFiles.has(path) ? "Delete" : "Leave out", "bt t danger", async () => {
          if (await confirmDeletion(title, [path], nameOf(path))) title.removeFiles([path]);
        }),
      ].filter(Boolean),
    };
  });
}

function ways(title, path) {
  const { chapter } = wordsFor(title.type);
  const forEpisode = title.chapters.length > 0
    ? { action: `Choose ${chapter}…`, onAction: () => chooseEpisode(title, path) }
    : {};
  return {
    CHAPTER: { about: `Not in the list of ${chapter}s`, action: "Add to the list", onAction: () => title.addChapter(path) },
    SUBTITLES: { about: `Subtitles that no ${chapter} uses`, ...forEpisode },
    AUDIO: { about: `Audio that no ${chapter} uses`, ...forEpisode },
    PICTURE: { about: "Picture, not used", action: "Use as…", onAction: () => usePicture(title, path) },
    OTHER: { about: "Katari can't use this file" },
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
  if (field) title.usePicture(field, path);
}
