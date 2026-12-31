import { SignedOut } from "./api.js";
import { button, byId, element } from "./dom.js";

/**
 * Asks something over the page. Resolves to what `read` makes of the fields in `content` once `confirm` is pressed, and
 * to undefined when it is closed otherwise.
 */
export function ask({ heading, text, content = [], confirm, isDanger = false, read = () => true }) {
  return open(heading, (close) => [
    text && element("p", { className: "lede" }, text),
    element(
      "form",
      {
        on: {
          submit(event) {
            event.preventDefault();
            close(read());
          },
        },
      },
      content,
      element(
        "div",
        { className: "actions" },
        button("Cancel", "bt t", () => close()),
        element("button", { type: "submit", className: isDanger ? "bt ef" : "bt f" }, confirm),
      ),
    ),
  ]);
}

/** Has the person pick one of `options`, each { label, about, value }, or undefined when they pick none. */
export function choose(heading, options) {
  return open(heading, (close) => [
    element(
      "ul",
      { className: "options" },
      options.map(({ label, about, value }) =>
        element("li", {}, element(
          "button",
          { type: "button", on: { click: () => close(value) } },
          element("b", {}, label),
          about && element("span", { className: "sub" }, about),
        ))),
    ),
    element("div", { className: "actions" }, button("Cancel", "bt t", () => close())),
  ]);
}

/** Opens a dialog with what `contentFor` makes, given what closes it with an answer; undefined when it is just closed. */
export function open(heading, contentFor, classes = "") {
  return new Promise((resolve) => {
    const dialog = byId("ask");
    let answer;
    const close = (given) => {
      answer = given;
      dialog.close();
    };
    const title = element("h2", { id: "ask-heading", tabIndex: -1 }, heading);
    dialog.setAttribute("aria-labelledby", title.id);
    dialog.className = `dialog ${classes}`;
    dialog.replaceChildren(title, ...contentFor(close).filter(Boolean));
    dialog.onclose = () => resolve(answer);
    dialog.onclick = (event) => {
      const { left, right, top, bottom } = dialog.getBoundingClientRect();
      const isBeside = event.clientX < left || event.clientX > right || event.clientY < top || event.clientY > bottom;
      // A key pressed on a button also comes as a click, from nowhere
      if (event.target === dialog && isBeside) close();
    };
    dialog.showModal();
    // The browser goes to the first field there is to fill in, but else to whichever button comes first
    if (!dialog.querySelector("form")) title.focus();
  });
}

/** Says over the page why the server didn't do what was asked of it. */
export function tellFailure(error) {
  const text = error instanceof SignedOut ? "You are signed out. Sign in again and start over." : "The server didn't answer. Try again.";
  return open("That didn't work", (close) => [
    element("p", { className: "lede" }, text),
    element("div", { className: "actions" }, button("Close", "bt f", () => close())),
  ]);
}

/** Asks before files the account has are deleted; true at once when there are none among `paths`. */
export async function confirmDeletion(title, paths, what) {
  if (!paths.some((path) => title.accountFiles.has(path) && title.files.has(path))) return true;
  return ask({
    heading: `Delete ${what}?`,
    text: "It goes from the server. Devices delete what they downloaded of it, and keep files you put there yourself.",
    confirm: "Delete",
    isDanger: true,
  });
}

/** Asks what a new part is called. */
export function askPartName() {
  const field = element("input", { type: "text", className: "in", id: "part-name", required: true, autocomplete: "off" });
  return ask({
    heading: "New part",
    text: "Such as a volume or a season.",
    content: [element("label", { className: "lbl", htmlFor: field.id }, "Name"), field],
    confirm: "Use",
    read: () => field.value.trim() || undefined,
  });
}
