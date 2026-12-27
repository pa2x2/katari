import { byId, element, showOption } from "../localsource/dom.js";
import { nameOf } from "../title/file-names.js";

/** The name of the language `tag` stands for, or the tag where the browser knows none either. */
export function languageName(tag) {
  const option = [...byId("language").options].find(({ value }) => value === tag);
  if (option) return option.text;
  try {
    return new Intl.DisplayNames(["en"], { type: "language" }).of(tag);
  } catch {
    return tag;
  }
}

/** A field to choose a language in, set to `tag`. */
export function languageField(id, tag = "") {
  const field = byId("language").cloneNode(true);
  field.id = id;
  showOption(field, tag, languageName(tag));
  return field;
}

/** The language the file at `path` names, as "commentary.en.srt" does. */
export function languageInName(path) {
  const known = [...byId("language").options].map(({ value }) => value.toLowerCase());
  return nameOf(path).split(".").slice(1, -1).find((word) => word && known.includes(word.toLowerCase()));
}

export const languageLabel = (id) => element("label", { className: "lbl", htmlFor: id }, "Language");
