import { PartTooLarge, SignedOut } from "../localsource/api.js";
import { packPictures } from "./picture-folders.js";

const AT_ONCE = 3;
const SMALLEST_PART = 256 * 1024;
const FIRST_WAIT_MS = 1000;
const TRIES = 6;

/** What all titles send their files through, a few at a time, in the order the titles came. */
export class UploadLine {
  /** `partBytes` is how much of a file is sent at once, until something on the way takes less. */
  constructor(partBytes) {
    this.partBytes = partBytes;
    this.running = 0;
    this.waiting = new Set();
  }

  get isFull() {
    return this.running >= AT_ONCE;
  }

  started() {
    this.running++;
  }

  ended() {
    this.running--;
    this.waiting.forEach((uploads) => uploads.start());
  }
}

/**
 * Sends the title's new files in the background, in parts. A file goes on from where the server has got to with it when
 * a part fails, and shows a `problem` once several tries didn't help.
 *
 * "progress" says that more has gone, and "sent" that all of a file has.
 */
export class Uploads extends EventTarget {
  constructor(title, api, line) {
    super();
    this.title = title;
    this.api = api;
    this.line = line;
  }

  /** Whether each file is sent, or didn't get through. */
  get isSettled() {
    return this.title.newFiles.every((file) => file.sha256 || file.problem);
  }

  get failed() {
    return this.title.newFiles.filter((file) => file.problem);
  }

  /** Sends what isn't sent yet of the files the server has sorted, which finds the folders of pictures among them. */
  start() {
    this.line.waiting.add(this);
    for (const file of this.title.newFiles) {
      if (this.line.isFull) return;
      if (file.isSorted && !file.sha256 && !file.upload && !file.problem) this.send(file);
    }
    if (this.isSettled) this.line.waiting.delete(this);
  }

  stop() {
    this.line.waiting.delete(this);
    this.title.newFiles.forEach((file) => file.upload?.cancel());
  }

  /** Tries the files again that weren't taken. */
  retry() {
    this.failed.forEach((file) => delete file.problem);
    this.start();
    this.title.redraw();
  }

  /**
   * Sends the files at `paths` once more, which the server had and has no longer. False where this browser doesn't have
   * them all.
   */
  sendAgain(paths) {
    const files = paths.map((path) => this.title.files.get(path));
    if (!files.every((file) => file?.source || file?.pictures)) return false;
    files.forEach((file) => Object.assign(file, { sha256: undefined, sent: 0 }));
    this.start();
    this.title.redraw();
    return true;
  }

  async send(file) {
    const controller = new AbortController();
    const upload = { cancel: () => controller.abort(new DOMException("No longer wanted", "AbortError")) };
    file.upload = upload;
    this.line.started();
    try {
      const answer = await this.sendAll(file, controller.signal);
      if (answer.sha256) Object.assign(file, { sha256: answer.sha256, size: answer.size });
      else file.problem = answer.problem;
    } catch (error) {
      if (error.name === "AbortError") return;
      if (error instanceof SignedOut) this.isSignedOut = true;
      file.problem = error.said ?? "Not sent. Check your connection.";
    } finally {
      if (file.upload === upload) delete file.upload;
      this.line.ended();
      this.start();
    }
    this.dispatchEvent(new Event("sent"));
    this.title.redraw();
  }

  async sendAll(file, signal) {
    const body = file.pictures ? packPictures(file.pictures) : file.source;
    const id = newUploadId();
    let offset = 0;
    let failures = 0;
    for (;;) {
      signal.throwIfAborted();
      const part = await read(body.slice(offset, offset + this.line.partBytes));
      try {
        const answer = await this.api.uploadPart({
          id,
          offset,
          size: body.size,
          isPictureFolder: file.isPictureFolder,
          addedTo: file.addedTo,
          part,
          signal,
          onProgress: (gone) => this.progressed(file, (offset + gone) / Math.max(body.size, 1)),
        });
        if (answer.received === undefined) return answer;
        // The same as before when the server had got further than this page knew
        offset = answer.received;
        failures = 0;
      } catch (error) {
        if (error.name === "AbortError" || error instanceof SignedOut) throw error;
        failures++;
        // A proxy can also just hang up on a part that is too large for it
        const isTooLarge = error instanceof PartTooLarge || failures > 1;
        const smaller = Math.max(Math.ceil(part.byteLength / 2), SMALLEST_PART);
        if (isTooLarge && smaller < part.byteLength) {
          this.line.partBytes = Math.min(this.line.partBytes, smaller);
          if (error instanceof PartTooLarge) failures = 0;
        }
        if (failures === 0) continue;
        if (failures >= TRIES) throw error;
        await wait(FIRST_WAIT_MS * 2 ** (failures - 1), signal);
      }
    }
  }

  progressed(file, share) {
    file.sent = share;
    this.dispatchEvent(new Event("progress"));
  }
}

async function read(part) {
  try {
    return await part.arrayBuffer();
  } catch {
    const error = new Error("Unreadable");
    error.said = "Your browser can't read this file any more. Add it again.";
    throw error;
  }
}

function wait(milliseconds, signal) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(resolve, milliseconds);
    signal.addEventListener("abort", () => {
      clearTimeout(timer);
      reject(signal.reason);
    }, { once: true });
  });
}

/** Not `crypto.randomUUID`, which browsers have only on pages from HTTPS. */
function newUploadId() {
  return Array.from(crypto.getRandomValues(new Uint8Array(16)), (byte) => byte.toString(16).padStart(2, "0")).join("");
}
