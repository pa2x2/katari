import { element } from "../localsource/dom.js";
import { comparable, plural } from "../localsource/words.js";

const MOST = 6;

/** Offers under `input`, as it is written in, which of the `known` texts go with that, each { text, titles }. */
export class Suggestions {
  constructor(input, { onChosen, isTaken = () => false }) {
    this.input = input;
    this.onChosen = onChosen;
    this.isTaken = isTaken;
    this.known = [];
    this.list = element("ul", { id: `${input.id}-suggestions`, className: "suggestions", hidden: true, attributes: { role: "listbox" } });
    input.closest(".labelled").append(this.list);
    for (const [name, value] of Object.entries({ role: "combobox", "aria-autocomplete": "list", "aria-expanded": "false", "aria-controls": this.list.id })) {
      input.setAttribute(name, value);
    }
    input.addEventListener("input", () => this.suggest());
    input.addEventListener("blur", () => this.close());
    // Before the field takes Enter as the end of what is written
    input.addEventListener("keydown", (event) => this.press(event), { capture: true });
  }

  suggest() {
    const written = comparable(this.input.value);
    const found = written
      ? this.known.map((each) => ({ ...each, place: placeOf(written, comparable(each.text)) }))
        .filter(({ text, place }) => place >= 0 && text !== this.input.value && !this.isTaken(text))
        .sort((a, b) => a.place - b.place)
        .slice(0, MOST)
      : [];
    if (found.length === 0) return this.close();
    this.list.replaceChildren(...found.map(({ text, titles }, index) => element(
      "li",
      {
        id: `${this.list.id}-${index}`,
        attributes: { role: "option", "aria-selected": "false" },
        on: {
          // The field stays the one that is written in
          mousedown: (event) => event.preventDefault(),
          click: () => this.choose(text),
        },
      },
      element("span", {}, text),
      element("span", { className: "sub" }, plural(titles, "title")),
    )));
    this.texts = found.map(({ text }) => text);
    this.list.hidden = false;
    this.input.setAttribute("aria-expanded", "true");
    return this.mark(-1);
  }

  press(event) {
    if (this.list.hidden || event.isComposing) return;
    const last = this.texts.length - 1;
    if (event.key === "ArrowDown") this.mark(this.marked === last ? -1 : this.marked + 1);
    else if (event.key === "ArrowUp") this.mark(this.marked === -1 ? last : this.marked - 1);
    else if (event.key === "Enter" && this.marked >= 0) this.choose(this.texts[this.marked]);
    else if (event.key === "Escape") this.close();
    else return;
    event.preventDefault();
    event.stopImmediatePropagation();
  }

  mark(index) {
    this.marked = index;
    [...this.list.children].forEach((option, at) => option.setAttribute("aria-selected", String(at === index)));
    if (index >= 0) this.input.setAttribute("aria-activedescendant", this.list.children[index].id);
    else this.input.removeAttribute("aria-activedescendant");
  }

  choose(text) {
    this.close();
    this.onChosen(text);
  }

  close() {
    if (this.list.hidden) return;
    this.list.hidden = true;
    this.input.setAttribute("aria-expanded", "false");
    this.input.removeAttribute("aria-activedescendant");
  }
}

/** Has each of `suggestions`, by field, know what the account's titles say there. */
export async function takeKnown(suggestions, api) {
  try {
    const used = await api.usedDetails();
    for (const [field, each] of Object.entries(suggestions)) each.known = used[field];
  } catch {
    // Everything can be written without them
  }
}

/** 0 where `text` starts with what is `written`, 1 where one of its words does, and -1 elsewhere. */
function placeOf(written, text) {
  if (text.startsWith(written)) return 0;
  return ` ${text}`.includes(` ${written}`) ? 1 : -1;
}
