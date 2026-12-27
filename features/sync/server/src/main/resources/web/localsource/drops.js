import { droppedFiles, pickedFiles } from "../title/dropped-files.js";
import { element, icon, pickFiles } from "./dom.js";

export const hasFiles = (event) => Boolean(event.dataTransfer?.types.includes("Files"));

/**
 * Takes files dropped anywhere on the page, which says `invitation` while they are over it, and those chosen with one of
 * its buttons. `onFiles` gets them as { path, file }.
 */
export function takeFiles({ signal, invitation, onFiles }) {
  const over = element("div", { className: "drop-over", hidden: true }, element("div", {}, icon("upload"), invitation));
  document.body.append(over);
  signal.addEventListener("abort", () => over.remove());
  // The pointer leaves one element for another all the time; it left the page once it has left as many as it entered
  let depth = 0;
  const show = (change) => {
    depth = Math.max(depth + change, 0);
    over.hidden = depth === 0 || isAsking();
  };
  const listen = (type, listener) => document.addEventListener(type, (event) => hasFiles(event) && listener(event), { signal });
  listen("dragenter", () => show(1));
  listen("dragleave", () => show(-1));
  // Else the browser opens them in place of the page
  listen("dragover", (event) => event.preventDefault());
  listen("drop", async (event) => {
    event.preventDefault();
    show(-depth);
    if (isAsking()) return;
    const files = await droppedFiles(event.dataTransfer);
    if (files.length > 0) onFiles(files);
  });
  document.addEventListener("click", (event) => {
    const picks = event.target.closest("[data-picks]")?.dataset.picks;
    if (picks) pickFiles(picks, (files) => onFiles(pickedFiles(files)));
  }, { signal });
}

const isAsking = () => document.querySelector("dialog[open]") !== null;
