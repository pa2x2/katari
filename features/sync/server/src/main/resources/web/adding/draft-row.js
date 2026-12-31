import { showCover } from "../editor/hero.js";
import { changePicture } from "../editor/picture-window.js";
import { choose } from "../localsource/dialogs.js";
import { button, element, icon, iconButton, pickFiles, rowMenu, show } from "../localsource/dom.js";
import { plural, sizeText, wordsFor } from "../localsource/words.js";
import { addToTitle, pickedFiles } from "../title/dropped-files.js";

/** A title that was found, whose name is corrected in place. */
export class DraftRow {
  constructor(work, { data, api, details, drafts, onToggle }) {
    this.work = work;
    this.titlesPath = data.titlesPath;
    const { title } = work;
    this.fold = iconButton("expand", "Show what is in it", () => onToggle(work));
    this.fold.classList.add("fold");
    this.cover = element("button", {
      type: "button",
      className: "cover",
      title: "Change cover",
      attributes: { "aria-label": "Change cover" },
      on: { click: () => changePicture(title, "cover", api) },
    });
    this.name = element("input", {
      type: "text",
      className: "in",
      placeholder: "Name this title",
      autocomplete: "off",
      attributes: { "aria-label": "Title" },
      on: { input: (event) => title.set("title", event.target.value) },
    });
    this.about = element("p", { className: "sub" });
    this.problem = element("p", { className: "field-error", hidden: true, attributes: { role: "alert" } });
    this.status = element("span", { className: "draft-status" });
    const edit = () => details.edit(work);
    const add = () => pickFiles("pick-files", async (picked) => {
      const files = pickedFiles(picked);
      drafts.grew(work, files);
      await addToTitle(title, files);
    });
    this.element = element(
      "li",
      { className: "draft" },
      this.fold,
      this.cover,
      element("div", { className: "draft-text" }, this.name, this.problem, this.about),
      this.status,
      button("Edit details", "bt t edit", edit),
      rowMenu("More", [
        { label: "Edit details", onClick: edit },
        { label: "Add files to it", onClick: add },
        { label: "Combine with another title…", onClick: () => combineWith(drafts, work) },
        { label: "Remove", onClick: () => drafts.drop(work), isDanger: true },
      ]),
    );
    this.menuItems = [...this.element.querySelectorAll(".menu .bt")];
    this.combineItem = this.menuItems[2];
    this.drafts = drafts;
  }

  draw(problem, isOpen) {
    const { title } = this.work;
    const words = wordsFor(title.type);
    this.fold.setAttribute("aria-expanded", String(isOpen));
    showCover(this.cover, title);
    show(this.name, title.name);
    const bytes = [...title.files.values()].reduce((sum, { size }) => sum + size, 0);
    this.about.textContent = title.arrangement
      ? [title.value("author"), words.name, plural(title.chapters.length, words.counted), sizeText(bytes)].filter(Boolean).join(" · ")
      : sizeText(bytes);
    // Nothing is wrong yet with a name that wasn't looked at
    const shown = title.arrangement && problem;
    this.problem.hidden = !shown;
    this.problem.replaceChildren(...(shown ? [
      problem.chapter ? `${title.called([problem.chapter])}: ${problem.message}` : problem.message,
      ...(problem.existing ? [" ", element("a", { href: `${this.titlesPath}/${problem.existing.key}`, target: "_blank" }, "Open it")] : []),
    ] : []));
    this.name.setAttribute("aria-invalid", String(Boolean(shown?.isAboutName)));
    this.combineItem.hidden = this.drafts.all.length < 2;
    this.showStatus();
  }

  /** How far its files are. */
  showStatus() {
    const { uploads, title } = this.work;
    const files = title.newFiles;
    const { failed } = uploads;
    const bytes = files.reduce((sum, { size }) => sum + size, 0);
    const sent = files.reduce((sum, file) => sum + (file.sha256 ? 1 : file.sent) * file.size, 0);
    const state = failed.length > 0 ? "failed" : files.length > 0 && uploads.isSettled ? "sent" : sent > 0 ? "sending" : "waiting";
    if (state !== this.state || state === "failed") {
      this.state = state;
      this.status.replaceChildren(...{
        failed: () => [element("span", { className: "sub bad" }, failed[0].problem), button("Try again", "bt t", () => uploads.retry())],
        sent: () => [icon("done"), element("span", { className: "hidden-label" }, "Sent")],
        sending: () => [element("progress", { max: 1, attributes: { "aria-label": "Sending" } })],
        waiting: () => [element("span", { className: "sub" }, "Waiting")],
      }[state]());
      this.status.dataset.state = state;
    }
    if (state === "sending") this.status.firstChild.value = sent / Math.max(bytes, 1);
  }

  focus() {
    this.name.focus();
    this.element.scrollIntoView({ block: "center" });
  }
}

const nameOrNone = ({ title }) => title.name.trim() || "No name yet";

async function combineWith(drafts, work) {
  const others = drafts.all.filter((other) => other !== work);
  const other = await choose(`Combine ${work.title.name.trim() || "this title"} with`, others.map((each) => ({
    label: nameOrNone(each),
    about: plural(each.title.chapters.length, wordsFor(each.title.type).counted),
    value: each,
  })));
  if (other) await drafts.combine([work, other]);
}
