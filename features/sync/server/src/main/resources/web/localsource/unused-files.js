import { element } from "./dom.js";
import { plural } from "./words.js";

/** A quiet line in `box` about files that nothing uses, which opens to a row for each: { name, about, actions }. */
export function showUnused(box, files) {
  box.hidden = files.length === 0;
  const isOpen = box.querySelector("details")?.open;
  if (files.length === 0) return box.replaceChildren();
  const [{ name }] = files;
  const isOne = files.length === 1;
  box.replaceChildren(element(
    "details",
    { open: Boolean(isOpen) },
    element(
      "summary",
      {},
      element("span", { className: "sub" }, `${plural(files.length, "file")} ${isOne ? "isn't" : "aren't"} used: ${name}${isOne ? "" : "…"}`),
      element("span", { className: "bt t show-more" }, "Show"),
      element("span", { className: "bt t show-less" }, "Hide"),
    ),
    element("ul", { className: "unused-list" }, files.map((file) => element(
      "li",
      {},
      element("div", { className: "file-text" }, element("b", {}, file.name), element("p", { className: "sub" }, file.about)),
      ...(file.actions ?? []),
    ))),
  ));
  return undefined;
}
