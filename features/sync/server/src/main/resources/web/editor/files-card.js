import { byId, pickFiles } from "../localsource/dom.js";
import { plural, sizeOfText, wordsFor } from "../localsource/words.js";
import { addToTitle, droppedFiles, pickedFiles } from "./dropped-files.js";
import { nameOf } from "./file-names.js";

/** Takes files in from anywhere on the page, and shows how far they have been sent. */
export function showFiles(title, uploads, arranging, saving) {
  const add = (files) => files.length > 0 && addToTitle(title, files);
  document.querySelectorAll("[data-picks]").forEach((button) => {
    button.addEventListener("click", () => pickFiles(button.dataset.picks, (files) => add(pickedFiles(files))));
  });
  takeDrops(add);
  byId("type")?.addEventListener("change", (event) => title.chooseType(event.target.value));
  byId("send-again").addEventListener("click", () => uploads.retry());
  uploads.addEventListener("progress", () => showProgress(title, uploads, arranging, saving));

  return () => {
    byId("type")?.querySelectorAll("input").forEach((choice) => (choice.checked = choice.value === title.type));
    byId("drop-hint").textContent = wordsFor(title.type).sorted;
    showProgress(title, uploads, arranging, saving);
  };
}

function takeDrops(add) {
  const area = byId("drop");
  const hasFiles = (event) => event.dataTransfer?.types.includes("Files");
  // The pointer leaves one element for another all the time; it left the page once it has left as many as it entered
  let depth = 0;
  const show = (change) => {
    depth = Math.max(depth + change, 0);
    area.classList.toggle("over", depth > 0);
  };
  document.addEventListener("dragenter", (event) => hasFiles(event) && show(1));
  document.addEventListener("dragleave", (event) => hasFiles(event) && show(-1));
  document.addEventListener("dragover", (event) => hasFiles(event) && event.preventDefault());
  document.addEventListener("drop", async (event) => {
    if (!hasFiles(event)) return;
    event.preventDefault();
    show(-depth);
    add(await droppedFiles(event.dataTransfer));
  });
}

function showProgress(title, uploads, arranging, saving) {
  const files = title.newFiles;
  const line = byId("sending");
  line.hidden = files.length === 0 && !arranging.failed;
  if (line.hidden) return;
  const sentBytes = files.reduce((sum, file) => sum + (file.sha256 ? 1 : file.sent) * file.size, 0);
  const allBytes = files.reduce((sum, file) => sum + file.size, 0);
  const sent = files.filter((file) => file.sha256).length;
  const { failed } = uploads;
  const bar = line.querySelector("progress");
  bar.hidden = sent === files.length;
  bar.value = allBytes > 0 ? sentBytes / allBytes : 0;
  byId("send-again").hidden = failed.length === 0;
  // Files are sent once the server has sorted them
  line.querySelector("span").textContent = arranging.failed ? "The server doesn't answer. Trying again…" : progressText({
    files,
    failed,
    sent,
    sentBytes,
    allBytes,
    note: saving.isWaiting ? "then the title is saved" : "you can keep editing",
  });
}

function progressText({ files, failed, sent, sentBytes, allBytes, note }) {
  if (sent === files.length) return `${plural(sent, "file")} sent`;
  if (sent + failed.length === files.length) {
    return `${plural(failed.length, "file")} not sent · ${nameOf(failed[0].path)}: ${failed[0].problem}`;
  }
  const current = Math.min(sent + failed.length + 1, files.length);
  return `Sending ${current} of ${plural(files.length, "file")} · ${sizeOfText(sentBytes, allBytes)} · ${note}`;
}
