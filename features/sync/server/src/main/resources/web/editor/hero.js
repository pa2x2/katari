import { byId, element, icon } from "../localsource/dom.js";
import { capitalized, plural, sizeText, wordsFor } from "../localsource/words.js";
import { pictureAddress, showPicture } from "./picture-window.js";

/** What the title is, over its chapters. */
export function showHero(title) {
  const cover = byId("title-cover");
  const wash = byId("wash");
  const description = byId("shown-description");
  const more = byId("more-description");
  more.addEventListener("click", () => {
    description.classList.toggle("whole");
    showMore();
  });
  const showMore = () => {
    const isWhole = description.classList.contains("whole");
    more.hidden = !isWhole && description.scrollHeight <= description.clientHeight + 1;
    more.textContent = isWhole ? "Show less" : "Show more";
  };

  return () => {
    const { name, type, files, chapters } = title;
    byId("heading").textContent = name;
    if (document.title !== name) document.title = `${name} · Katari sync`;
    showCover(cover, title);
    const washed = pictureAddress(title, "background") ?? pictureAddress(title, "cover");
    wash.hidden = !washed;
    wash.classList.toggle("of-cover", !title.arrangement?.background);
    showPicture(wash, washed);
    byId("byline").textContent = byline(title);
    const bytes = [...files.values()].reduce((sum, { size }) => sum + size, 0);
    const words = wordsFor(type);
    byId("about").textContent = [words.name, plural(chapters.length, words.counted), sizeText(bytes)].join(" · ");
    description.textContent = title.value("description") ?? "";
    description.hidden = !description.textContent;
    showMore();
  };
}

/** Shows the title's cover in `box`, or its name in the place of one, as the list of titles does. */
export function showCover(box, title) {
  const address = pictureAddress(title, "cover");
  if (address) {
    box.querySelector(".no-cover")?.remove();
    return showPicture(box, address);
  }
  box.replaceChildren(element("span", { className: "no-cover" }, element("span", {}, title.name), icon(wordsFor(title.type).icon)));
  return undefined;
}

function byline(title) {
  const people = [title.value("author"), title.value("artist")].filter(Boolean);
  const status = title.value("status");
  return [...new Set(people), status && status !== "unknown" && capitalized(status)].filter(Boolean).join(" · ");
}
