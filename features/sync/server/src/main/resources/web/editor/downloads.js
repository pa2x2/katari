import { ask, open, tellFailure } from "../localsource/dialogs.js";
import { button, element } from "../localsource/dom.js";
import { plural } from "../localsource/words.js";

/** Has the browser save files of the title: one as it is, and several in a zip. */
export class Downloads {
  constructor(title, api, signal) {
    this.title = title;
    this.api = api;
    this.signal = signal;
  }

  async file(path) {
    const address = await this.ask(() => this.api.fileAddress(this.title.key, path));
    if (address) save(address);
  }

  /** The files of `chapters` with their tracks. */
  chapters(chapters) {
    const paths = chapters.flatMap(({ file, subtitles = [], audio = [] }) => [file, ...[...subtitles, ...audio].map((track) => track.file)]);
    const [path, ...others] = new Set(paths);
    return others.length === 0 && this.title.isStored(path) ? this.file(path) : this.zip([path, ...others]);
  }

  /** Every file the title has, its details.json and pictures with them. */
  all() {
    return this.zip();
  }

  async zip(paths) {
    const { title } = this;
    const without = title.newFiles.map(({ path }) => path).filter((path) => !paths || paths.includes(path));
    const zip = await this.ask(() => this.api.zip(title.key, { paths, without }));
    if (!zip) return;
    const leftOut = zip.leftOut + without.length;
    if (leftOut === 0 || (await tellLeftOut(leftOut, zip.address))) save(zip.address);
  }

  /** What the server answers `request`; undefined where it didn't, which the person is told, or once the page is left. */
  async ask(request) {
    try {
      const answer = await request();
      return this.signal.aborted ? undefined : answer;
    } catch (error) {
      if (!this.signal.aborted) tellFailure(error);
      return undefined;
    }
  }
}

/** Says that `count` files are missing; resolves to whether the person takes the others, where there are any. */
function tellLeftOut(count, hasOthers) {
  const heading = `${plural(count, "file")} ${count === 1 ? "isn't" : "aren't"} on the server yet`;
  if (hasOthers) return ask({ heading, text: "The download has everything else.", confirm: "Download the rest" });
  return open(heading, (close) => [
    element("p", { className: "lede" }, "Try again once everything is sent."),
    element("div", { className: "actions" }, button("Close", "bt f", () => close())),
  ]);
}

/** Without leaving the page, which may still be sending files; the server says what the file is called. */
const save = (address) => element("a", { href: address, download: "" }).click();
