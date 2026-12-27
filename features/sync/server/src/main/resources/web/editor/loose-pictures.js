import { open } from "../localsource/dialogs.js";
import { button, element } from "../localsource/dom.js";
import { asPicture, pictureIn } from "../title/pictures.js";

/** Takes a picture pasted while nothing is open, which can be for the title's cover or its background. */
export function takeLoosePictures(title, signal) {
  document.addEventListener("paste", async (event) => {
    if (document.querySelector("dialog[open]") || event.target.closest?.("input, textarea")) return;
    const picture = await pictureIn(event.clipboardData);
    if (picture) useAs(title, picture);
  }, { signal });
}

/** Asks what `file` is for, and makes it that. */
export async function useAs(title, file) {
  const picture = await asPicture(file);
  if (!picture) return;
  const address = URL.createObjectURL(picture);
  const field = await open("Use this picture as", (close) => [
    element(
      "div",
      { className: "use-as" },
      element("img", { src: address, alt: "" }),
      element("div", {}, button("Cover", "bt o", () => close("cover")), button("Background", "bt o", () => close("background"))),
    ),
    element("div", { className: "actions" }, button("Cancel", "bt t", () => close())),
  ]);
  URL.revokeObjectURL(address);
  if (field) title.setPicture(field, picture);
}
