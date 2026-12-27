import { choose } from "./dialogs.js";
import { byId, element, pickFiles } from "./dom.js";

/** The title's cover and background, each with a button to change it. */
export function showPictures(title) {
  const boxes = ["cover", "background"].map((field) => {
    const box = byId(field);
    const pick = () => pickFiles("pick-picture", ([picture]) => title.setPicture(field, picture));
    box.querySelector("button").addEventListener("click", async () => {
      if (!title.arrangement?.[field]) return pick();
      const change = await choose(field === "cover" ? "Cover" : "Background", [
        { label: "Choose a picture…", value: pick },
        { label: "Remove", value: () => title.removeFiles([title.arrangement[field]]) },
      ]);
      return change?.();
    });
    return { field, box };
  });

  return () => boxes.forEach(({ field, box }) => {
    const { [field]: path, chapterCover } = title.arrangement ?? {};
    const inChapter = field === "cover" && chapterCover ? `${title.picturesPath}/${chapterCover}` : undefined;
    showPicture(box, path ? title.pictureAddress(path) : inChapter);
  });
}

/** Shows the picture at `address` in `box`, or none. A picture the browser can't show is left out. */
export function showPicture(box, address) {
  const shown = box.querySelector("img");
  if ((shown?.getAttribute("src") ?? undefined) === address) return;
  shown?.remove();
  if (address) box.prepend(element("img", { src: address, alt: "", on: { error: (event) => event.target.remove() } }));
}
