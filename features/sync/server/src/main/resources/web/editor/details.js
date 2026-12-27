import { byId, show, showOption } from "../localsource/dom.js";
import { wordsFor } from "../localsource/words.js";
import { Chips } from "./chips.js";
import { languageName } from "./languages.js";

/** What the title says about itself. */
export function showDetails(title, saving) {
  const texts = ["author", "artist", "description"];
  texts.forEach((field) => {
    byId(field).addEventListener("input", (event) => title.set(field, event.target.value));
  });
  byId("title").addEventListener("input", (event) => {
    saving.clearProblem();
    title.set("title", event.target.value);
  });
  ["status", "language"].forEach((field) => {
    byId(field).addEventListener("change", (event) => title.set(field, event.target.value));
  });
  byId("readingMode").addEventListener("change", (event) => title.set("readingMode", event.target.value || undefined));
  byId("singleChapter").addEventListener("change", (event) => title.set("singleChapter", event.target.checked));
  const lists = {
    alternativeTitles: new Chips(byId("alternativeTitles"), {
      onChange: (values) => title.set("alternativeTitles", values),
    }),
    genre: new Chips(byId("genre"), { separator: /[,;]/, onChange: (values) => title.set("genre", values) }),
  };

  return () => {
    show(byId("title"), title.name);
    texts.forEach((field) => show(byId(field), title.value(field) ?? ""));
    for (const [field, chips] of Object.entries(lists)) chips.show(title.value(field) ?? []);
    byId("status").value = title.value("status") ?? "unknown";
    const language = title.value("language") ?? "";
    showOption(byId("language"), language, languageName(language));
    byId("reading-mode-field").hidden = title.type !== "MANGA";
    byId("readingMode").value = title.value("readingMode") ?? "";
    // What the files say stands again where nothing is set, so there it can't be chosen
    byId("readingMode").options[0].hidden = Boolean(title.found.readingMode);
    byId("singleChapter").checked = title.details.singleChapter === true;
    // A title of several chapters isn't one, but one that says so has to be able to say otherwise
    byId("singleChapter-row").hidden = title.chapters.length > 1 && !title.details.singleChapter;
    byId("singleChapter-row").querySelector("span").textContent = wordsFor(title.type).single;
  };
}
