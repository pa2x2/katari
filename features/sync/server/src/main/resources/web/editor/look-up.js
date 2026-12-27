import { SignedOut } from "../localsource/api.js";
import { open } from "../localsource/dialogs.js";
import { button, element, icon, iconButton } from "../localsource/dom.js";
import { capitalized, wordsFor } from "../localsource/words.js";
import { asPicture } from "../title/pictures.js";
import { pictureAddress } from "./picture-window.js";

const FIELDS = [
  ["cover", "Cover"],
  ["background", "Background"],
  ["title", "Title"],
  ["alternativeTitles", "Other titles"],
  ["author", "Author"],
  ["artist", "Artist"],
  ["genre", "Genres"],
  ["status", "Status"],
  ["description", "Description"],
];
const PICTURES = ["cover", "background"];

/** Has the person look `title` up on `catalog`, the site that has titles like it, and take over what they choose. */
export async function lookUp(title, { api, catalog }) {
  const search = { type: title.type, words: wordsIn(title.name), found: undefined };
  for (;;) {
    const found = await pick(search, { api, catalog });
    if (!found) return;
    if (await take(title, found, api) !== "back") return;
  }
}

/** Resolves to the title the person picks. `search` keeps what was found, for them to come back to. */
async function pick(search, { api, catalog }) {
  const closing = new AbortController();
  const { signal } = closing;
  const picked = await open("Look it up", (close) => {
    const field = element("input", {
      type: "search",
      value: search.words,
      required: true,
      autocomplete: "off",
      attributes: { "aria-label": "What to look for", enterkeyhint: "search" },
    });
    const status = element("p", { className: "sub", hidden: true, attributes: { role: "status" } });
    const list = element("ul", { className: "options found-titles" });
    const say = (text, isProblem = false) => {
      status.hidden = !text;
      status.textContent = text;
      status.classList.toggle("bad", isProblem);
    };
    const show = () => list.replaceChildren(...(search.found ?? []).map((found) => element("li", {}, element(
      "button",
      { type: "button", on: { click: () => close(found) } },
      thumbnail(found, search.type, api, signal),
      element("span", {}, element("b", {}, found.details.title), element("span", { className: "sub" }, found.about)),
    ))));
    const ask = async () => {
      const words = field.value.trim();
      if (!words) return;
      Object.assign(search, { words, found: undefined });
      show();
      say("Searching…");
      let answer;
      try {
        answer = await api.lookUp(search, signal);
      } catch (error) {
        if (signal.aborted) return;
        if (error instanceof SignedOut) return say("You are signed out. Sign in again and start over.", true);
        answer = {};
      }
      // Other words may have been searched for since
      if (search.words !== words) return;
      if (!answer.found) return say(`${catalog} didn't answer. Try again in a minute.`, true);
      search.found = answer.found;
      say(search.found.length === 0 ? "Nothing found. Try fewer words, or the original title." : "");
      show();
    };
    show();
    return [
      iconButton("close", "Close", () => close()),
      element(
        "form",
        {
          className: "look-up-search",
          on: {
            submit(event) {
              event.preventDefault();
              ask();
            },
          },
        },
        element("label", { className: "search" }, icon("search"), field),
        element("button", { type: "submit", className: "bt f" }, "Search"),
      ),
      element("p", { className: "sub" }, `From ${catalog}. Only these words are sent there.`),
      status,
      list,
    ];
  }, "look-up-dialog");
  closing.abort();
  return picked;
}

/** Has the person choose what of `found` the title takes over; resolves to "back" when they want another one. */
async function take(title, found, api) {
  const closing = new AbortController();
  const { signal } = closing;
  const change = await open("Use these details?", (close) => {
    const { type } = title;
    const values = valuesOf(found, type, api, signal);
    const rows = FIELDS.filter(([field]) => values[field]).map(([field, label]) => {
      const box = element("input", { type: "checkbox", name: field, checked: !isFilledIn(title, field), autocomplete: "off" });
      const shown = element("span", { className: PICTURES.includes(field) ? `found-${field}` : "found-text" });
      const row = element("label", { className: "found-row" }, box, element("span", { className: "sub" }, label), shown);
      const show = (value) => {
        if (!value) row.remove();
        else shown.replaceChildren(PICTURES.includes(field) ? element("img", { src: addressOf(value, signal), alt: "" }) : textOf(field, value));
      };
      if (values[field] instanceof Promise) values[field].then((value) => signal.aborted || show(value));
      else show(values[field]);
      return row;
    });
    return [
      element(
        "form",
        {
          on: {
            async submit(event) {
              event.preventDefault();
              const form = event.currentTarget;
              form.querySelector("[type=submit]").setAttribute("aria-busy", "true");
              const all = Object.fromEntries(await Promise.all(Object.entries(values).map(async ([field, value]) => [field, await value])));
              if (signal.aborted) return;
              const chosen = FIELDS.map(([field]) => field).filter((field) => form.elements.namedItem(field)?.checked);
              close(() => title.as("Details changed", () => chosen.forEach((field) => {
                if (PICTURES.includes(field)) title.setPicture(field, all[field]);
                else title.set(field, all[field]);
              })));
            },
          },
        },
        rows,
        element("p", { className: "sub" }, "What you already filled in starts unchecked."),
        element(
          "div",
          { className: "actions" },
          button("Back", "bt t", () => close("back")),
          element("button", { type: "submit", className: "bt f" }, "Use"),
        ),
      ),
    ];
  }, "look-up-dialog");
  closing.abort();
  if (typeof change !== "function") return change;
  change();
  return undefined;
}

/** What there is of `found` by field, each at once or as a promise of it, which gives nothing where the site doesn't. */
function valuesOf(found, type, api, signal) {
  const values = { ...found.details };
  for (const field of PICTURES) if (found[field]) values[field] = load(found[field], api, signal);
  if (found.describedBy) values.description = api.describe(type, found.describedBy, signal).catch(() => undefined);
  return values;
}

/** Whether the title or its files say something there, other than what a file or a folder is called. */
function isFilledIn(title, field) {
  if (PICTURES.includes(field)) return Boolean(pictureAddress(title, field));
  const value = title.value(field);
  return field === "status" ? Boolean(value) && value !== "unknown" : Boolean(value?.length);
}

function textOf(field, value) {
  if (field === "status") return capitalized(value);
  return Array.isArray(value) ? value.join(", ") : value;
}

/** A file's name as words, without what is said in brackets of who made it. */
function wordsIn(name) {
  const words = name.replace(/\[[^\]]*\]|\([^)]*\)/g, " ").replace(/[\s_.-]+/g, " ").trim();
  return words || name;
}

function thumbnail(found, type, api, signal) {
  const box = element("span", { className: "cover" }, element("span", { className: "no-cover" }, icon(wordsFor(type).icon)));
  if (found.smallCover) {
    load(found.smallCover, api, signal).then((picture) => {
      if (picture) box.replaceChildren(element("img", { src: addressOf(picture, signal), alt: "" }));
    });
  }
  return box;
}

/** The picture at `address`; undefined where the site doesn't give it. */
async function load(address, api, signal) {
  try {
    return await asPicture(await api.linkedPicture(address, signal));
  } catch {
    return undefined;
  }
}

/** Where the page has `picture`, until `signal` ends. */
function addressOf(picture, signal) {
  const address = URL.createObjectURL(picture);
  signal.addEventListener("abort", () => URL.revokeObjectURL(address));
  return address;
}
