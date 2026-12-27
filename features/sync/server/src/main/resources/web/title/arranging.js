import { SignedOut } from "../localsource/api.js";

const SETTLE_MS = 150;
const RETRY_MS = 5000;

/** Has the server sort the title's files again after they change, one question at a time. */
export class Arranging {
  constructor(title, api, uploads) {
    this.title = title;
    this.api = api;
    this.uploads = uploads;
    title.addEventListener("rearrange", () => this.ask());
    // What a chapter's file says inside is only known once the server has it
    uploads.addEventListener("sent", () => title.type === "ANIME" || this.ask());
  }

  /**
   * Whether the title shows what the server makes of all its files, or can be saved without. It can't while there is a
   * details.json nobody has read yet.
   */
  get isSettled() {
    if (this.failed && !this.title.detailsText) return true;
    return !(this.isRunning || this.isDue);
  }

  ask(delay = SETTLE_MS) {
    this.isDue = true;
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.run(), delay);
  }

  stop() {
    this.isStopped = true;
    clearTimeout(this.timer);
  }

  async run() {
    // Asked again once the question before is answered
    if (this.isRunning) return;
    this.isRunning = true;
    this.isDue = false;
    const { version } = this.title;
    const draft = this.title.draft();
    let arrangement;
    try {
      arrangement = await this.api.arrange(draft);
      this.failed = undefined;
    } catch (error) {
      this.failed = error;
    }
    this.isRunning = false;
    if (this.isStopped) return;
    if (this.failed) {
      if (!(this.failed instanceof SignedOut)) this.ask(RETRY_MS);
      this.title.redraw();
      return;
    }
    // The answer to what the title was before the person changed it further would undo that
    const isCurrent = version === this.title.version;
    if (isCurrent) {
      this.title.arrange(arrangement, draft);
      this.uploads.start();
    }
    if (!isCurrent || this.isDue) this.ask();
  }
}
