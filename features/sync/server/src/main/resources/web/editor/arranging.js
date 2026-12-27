import { SignedOut } from "./api.js";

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

  ask(delay = SETTLE_MS) {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.run(), delay);
  }

  async run() {
    if (this.isRunning) {
      this.isStale = true;
      return;
    }
    this.isRunning = true;
    this.isStale = false;
    const { version } = this.title;
    const draft = this.title.draft();
    try {
      const arrangement = await this.api.arrange(draft);
      // The answer to what the title was before the person changed it further would undo that
      if (version === this.title.version) this.title.arrange(arrangement, draft);
      else this.isStale = true;
      this.failed = undefined;
      this.uploads.start();
    } catch (error) {
      this.failed = error;
      if (!(error instanceof SignedOut)) this.ask(RETRY_MS);
      this.title.redraw();
    } finally {
      this.isRunning = false;
    }
    if (this.isStale) this.ask();
  }
}
