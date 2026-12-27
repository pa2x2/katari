import { button, element, icon, iconButton } from "./dom.js";

const PLAIN_MS = 4000;
const WITH_ACTION_MS = 10000;

/** What was just done, at the bottom of the window for a few seconds, one at a time. */
export class Notices {
  constructor() {
    this.area = element("div", { className: "notices", attributes: { role: "status" } });
    this.floating = element("div", { className: "floating" }, this.area);
    document.body.append(this.floating);
    // Whoever is about to press something in it has the time to
    for (const [event, isRead] of [["pointerenter", true], ["pointerleave", false], ["focusin", true], ["focusout", false]]) {
      this.area.addEventListener(event, () => (isRead ? clearTimeout(this.timer) : this.wait()));
    }
  }

  /** `about` names what it is about, for `forget` to take it back. */
  tell(message, { about, action, onAction, isDone = false } = {}) {
    this.about = about;
    this.lasts = action ? WITH_ACTION_MS : PLAIN_MS;
    this.area.replaceChildren(element(
      "div",
      { className: "notice-line" },
      isDone && icon("done"),
      element("span", {}, message),
      action && button(action, "bt t", () => {
        this.close();
        onAction();
      }),
      iconButton("close", "Close", () => this.close()),
    ));
    this.wait();
  }

  wait() {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.close(), this.lasts);
  }

  close() {
    clearTimeout(this.timer);
    this.area.replaceChildren();
  }

  forget(about) {
    if (this.about === about) this.close();
  }
}
