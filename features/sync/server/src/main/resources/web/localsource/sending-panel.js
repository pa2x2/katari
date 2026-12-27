import { ask } from "./dialogs.js";
import { button, element, iconButton } from "./dom.js";
import { plural, sizeOfText } from "./words.js";

/** How far the files are that are on their way, over whichever page the person is on. */
export class SendingPanel {
  constructor({ works, notices }) {
    this.works = works;
    this.notices = notices;
    this.added = 0;
    // The titles that belong together in what the panel counts, until none of them is on its way any more
    this.batch = new Set();
    this.heading = element("b", { attributes: { role: "status" } });
    this.toggle = iconButton("expand", "Show less", () => {
      this.isFolded = !this.isFolded;
      this.draw();
    });
    this.bar = element("progress", { max: 1, attributes: { "aria-label": "Sending files" } });
    this.amount = element("p", { className: "sub" });
    this.stopButton = button("Stop", "bt t danger", () => this.stop());
    this.sending = element("div", { className: "sending-bar" }, this.bar, this.stopButton);
    this.failures = element("ul", { className: "failures" });
    this.body = element("div", {}, this.sending, this.amount, this.failures);
    this.panel = element(
      "section",
      { className: "sending-panel", hidden: true, attributes: { "aria-label": "Sending" } },
      element("div", { className: "sending-head" }, this.heading, this.toggle),
      this.body,
    );
    notices.floating.append(this.panel);
    works.addEventListener("change", () => this.drawSoon());
    works.addEventListener("progress", () => this.drawSoon());
    works.addEventListener("added", () => this.added++);
  }

  drawSoon() {
    if (this.isDue) return;
    this.isDue = true;
    requestAnimationFrame(() => {
      this.isDue = false;
      this.draw();
    });
  }

  draw() {
    const all = [...this.works.all].filter((work) => !work.isHeld);
    const going = all.filter((work) => work.isSending);
    // A title's own page says itself what is wrong with it
    const failed = all.filter((work) => work.failure && !work.isOpen);
    going.forEach((work) => this.batch.add(work));
    this.panel.hidden = going.length === 0 && failed.length === 0;
    if (going.length === 0) this.finish(failed);
    if (this.panel.hidden) return;

    const files = [...this.batch].flatMap((work) => work.filesOnTheWay);
    const sent = files.filter(({ sha256 }) => sha256);
    const count = [...this.batch].filter(({ isAdding }) => isAdding).length;
    this.heading.textContent = going.length === 0
      ? failureText(failed)
      : `Sending ${count > 0 ? plural(count, "title") : plural(files.length, "file")}`;
    this.toggle.setAttribute("aria-expanded", String(!this.isFolded));
    this.toggle.title = this.isFolded ? "Show more" : "Show less";
    this.toggle.setAttribute("aria-label", this.toggle.title);
    this.body.hidden = Boolean(this.isFolded);
    this.sending.hidden = this.amount.hidden = going.length === 0;
    const bytes = files.reduce((sum, { size }) => sum + size, 0);
    const sentBytes = files.reduce((sum, file) => sum + (file.sha256 ? 1 : file.sent) * file.size, 0);
    this.bar.value = bytes > 0 ? sentBytes / bytes : 0;
    this.amount.textContent = `${sent.length} of ${plural(files.length, "file")} · ${sizeOfText(sentBytes, bytes)}`;
    this.failures.replaceChildren(...failed.map((work) => this.failure(work)));
  }

  /** Once nothing is on its way any more, but what has `failed`. */
  finish(failed) {
    if (this.added > 0) {
      this.notices.tell(`${plural(this.added, "title")} added`, { isDone: true });
      this.added = 0;
    }
    if (failed.length > 0) return;
    this.batch.forEach((work) => work.arrived());
    this.batch.clear();
  }

  failure(work) {
    const { message, action, onAction } = work.failure;
    return element(
      "li",
      {},
      element("div", { className: "failure-text" }, element("b", {}, work.title.name), element("p", { className: "sub bad" }, message)),
      action && button(action, "bt t", onAction),
      iconButton("close", work.isAdding ? "Don't add it" : "Leave it", () => work.giveUp()),
    );
  }

  async stop() {
    const going = [...this.works.all].filter((work) => work.isSending);
    const isAdding = going.some((work) => work.isAdding);
    const isSure = await ask({
      heading: "Stop sending?",
      text: isAdding ? "What isn't sent yet isn't added. Titles that are done stay." : "Files that aren't sent yet aren't added.",
      confirm: "Stop",
      isDanger: true,
    });
    if (isSure) going.forEach((work) => work.isSending && work.giveUp());
  }
}

function failureText(failed) {
  const files = failed.flatMap((work) => work.uploads.failed);
  if (files.length > 0) return `${plural(files.length, "file")} ${files.length === 1 ? "wasn't" : "weren't"} sent`;
  return `${plural(failed.length, "title")} ${failed.length === 1 ? "wasn't" : "weren't"} saved`;
}
