import { endingOf, isPictureFile } from "./file-names.js";

/** The picture among what was pasted or dropped, as Katari can show it; undefined without any. */
export async function pictureIn(transfer) {
  const file = [...transfer.files].find(({ type }) => type.startsWith("image/"));
  return file && asPicture(file);
}

/** `file` with a name that says what it is, and as a PNG where Katari doesn't open its kind; undefined for no picture. */
export async function asPicture(file) {
  const name = file.name && isPictureFile(file.name) ? file.name : `picture.${ENDINGS[file.type] ?? file.type.split("/")[1]}`;
  if (isPictureFile(name)) return new File([file], name, { type: file.type, lastModified: Date.now() });
  try {
    const bitmap = await createImageBitmap(file);
    const canvas = Object.assign(document.createElement("canvas"), { width: bitmap.width, height: bitmap.height });
    canvas.getContext("2d").drawImage(bitmap, 0, 0);
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, "image/png"));
    return new File([blob], `${name.slice(0, -endingOf(name).length)}.png`, { type: blob.type });
  } catch {
    return undefined;
  }
}

const ENDINGS = { "image/jpeg": "jpg" };

/** The address of the picture dragged from another page, where the browser gives no file for it. */
export function linkIn(transfer) {
  const page = new DOMParser().parseFromString(transfer.getData("text/html"), "text/html");
  const address = page.querySelector("img")?.src || transfer.getData("text/uri-list").split(/\r?\n/).find((line) => line && !line.startsWith("#"));
  return address && /^https?:/.test(address) ? address : undefined;
}
