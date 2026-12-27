/** The element with this id, which the server wrote into the page. */
export const byId = (id) => document.getElementById(id);

/** A new element. `properties` are set as they are named in scripts, and those in `attributes` as in HTML. */
export function element(tag, { attributes = {}, on = {}, ...properties } = {}, ...children) {
  const made = Object.assign(document.createElement(tag), properties);
  for (const [name, value] of Object.entries(attributes)) if (value !== undefined) made.setAttribute(name, value);
  for (const [event, listener] of Object.entries(on)) made.addEventListener(event, listener);
  made.append(...children.flat().filter((child) => child !== undefined && child !== null && child !== false));
  return made;
}

export function icon(name) {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("class", "ic");
  svg.setAttribute("aria-hidden", "true");
  const use = document.createElementNS("http://www.w3.org/2000/svg", "use");
  use.setAttribute("href", `${iconsPath()}#${name}`);
  svg.append(use);
  return svg;
}

const iconsPath = () => document.querySelector("main").dataset.icons;

export const button = (label, classes, onClick, attributes) =>
  element("button", { type: "button", className: classes, attributes, on: { click: onClick } }, label);

export const iconButton = (name, label, onClick) =>
  element(
    "button",
    { type: "button", className: "icon-button", title: label, attributes: { "aria-label": label }, on: { click: onClick } },
    icon(name),
  );

/** A ⋮ menu of `items`, each { label, onClick, isDanger }, as the server writes them. */
export function rowMenu(label, items) {
  return element(
    "details",
    { className: "menu-of row-menu" },
    element("summary", { className: "more-button", title: "More" }, element("span", { className: "hidden-label" }, label)),
    element("div", { className: "menu" }, items.filter(Boolean).map(({ label: name, onClick, isDanger }) =>
      button(name, isDanger ? "bt t danger" : "bt t", onClick))),
  );
}

/** Shows `value` in a field, unless the person is writing in it. */
export function show(field, value) {
  if (document.activeElement !== field && field.value !== value) field.value = value;
}

/** Shows `value` in a select, also one the server didn't list. */
export function showOption(select, value, name = value) {
  if (![...select.options].some((option) => option.value === value)) {
    select.append(element("option", { value, textContent: name }));
  }
  select.value = value;
}

/** Has the browser ask for files with the page's picker `id`, and hands them on. */
export function pickFiles(id, onPicked) {
  const picker = byId(id);
  picker.onchange = () => {
    const files = [...picker.files];
    // So that picking the same file again counts as a change
    picker.value = "";
    if (files.length > 0) onPicked(files);
  };
  picker.click();
}
