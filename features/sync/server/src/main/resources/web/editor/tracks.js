import { ask, choose } from "../localsource/dialogs.js";
import { byId, element, iconButton, pickFiles } from "../localsource/dom.js";
import { folderOf, freePath, isSubtitleFile, nameOf } from "../title/file-names.js";
import { languageField, languageInName, languageLabel, languageName } from "./languages.js";

const KINDS = ["subtitles", "audio"];

/** The subtitles and audio of the episode that is open. */
export class Tracks {
  constructor(title) {
    this.title = title;
    byId("add-track").addEventListener("click", () => this.add());
  }

  draw(chapter) {
    this.chapter = chapter;
    for (const kind of KINDS) {
      const tracks = chapter[kind] ?? [];
      byId(kind).replaceChildren(...tracks.map((track) => this.row(kind, track)));
      byId(kind).hidden = tracks.length === 0;
      byId(kind).previousElementSibling.hidden = tracks.length === 0;
    }
  }

  row(kind, track) {
    const label = [track.language && languageName(track.language), track.name].filter(Boolean).join(" · ") || "No language set";
    const isThere = this.title.files.has(track.file);
    return element(
      "li",
      {},
      element(
        "button",
        { type: "button", className: "track-body", title: "Change", on: { click: () => this.change(kind, track) } },
        element("b", {}, label),
        element("span", { className: isThere ? "sub" : "sub bad" }, isThere ? nameOf(track.file) : `${nameOf(track.file)} · Not on the server`),
      ),
      iconButton("close", `Take ${nameOf(track.file)} out of the episode`, () => {
        // Its name may say it is this episode's
        this.title.leftOut.push(track.file);
        this.set(kind, (tracks) => tracks.filter(({ file }) => file !== track.file));
      }),
    );
  }

  set(kind, change) {
    this.title.changeChapters([this.chapter.file], (chapter) => ({ [kind]: change(chapter[kind] ?? []) }), { rearrange: true });
  }

  async change(kind, track) {
    const language = languageField("track-language", track.language);
    const name = element("input", { type: "text", className: "in", id: "track-name", value: track.name ?? "", autocomplete: "off" });
    const changed = await ask({
      heading: nameOf(track.file),
      content: [
        languageLabel(language.id),
        language,
        element("label", { className: "lbl", htmlFor: name.id }, "Name"),
        name,
      ],
      confirm: "Done",
      read: () => ({ file: track.file, language: language.value || undefined, name: name.value.trim() || undefined }),
    });
    if (changed) this.set(kind, (tracks) => tracks.map((other) => (other.file === track.file ? changed : other)));
  }

  /** Adds one of the title's files that no episode has, or one from this computer. */
  async add() {
    const { file } = this.chapter;
    const pick = (picker, what) => () => pickFiles(picker, ([track]) => this.title.as(what, () => {
      const folder = folderOf(file);
      const path = freePath(this.title, folder ? `${folder}/${track.name}` : track.name);
      this.title.addFiles([{ path, file: track }]);
      placeTrack(this.title, path, file);
    }));
    const unplaced = this.title.arrangement.unplaced.filter(({ kind }) => kind === "SUBTITLES" || kind === "AUDIO");
    const added = await choose("Add a track", [
      ...unplaced.map(({ path }) => ({ label: nameOf(path), about: "Not placed yet", value: () => placeTrack(this.title, path, file) })),
      { label: "Choose subtitles…", value: pick("pick-subtitles", "Subtitles added") },
      { label: "Choose audio…", value: pick("pick-audio", "Audio added") },
    ]);
    added?.();
  }
}

/** Gives the episode in `file` the track at `path`, in the language its name says. */
export function placeTrack(title, path, file) {
  const kind = isSubtitleFile(path) ? "subtitles" : "audio";
  title.changeChapters(
    [file],
    (chapter) => ({ [kind]: [...(chapter[kind] ?? []), { file: path, language: languageInName(path) }] }),
    { rearrange: true },
  );
}
