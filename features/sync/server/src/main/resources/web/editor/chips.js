import { element, iconButton } from "../localsource/dom.js";

/**
 * A field of several texts, each a chip beside the `input` it was written in. Enter ends one, as does whatever
 * `separator` matches, and leaving the field.
 */
export class Chips {
  constructor(input, { separator, onChange }) {
    this.input = input;
    this.onChange = onChange;
    this.values = [];
    input.addEventListener("keydown", (event) => {
      if (event.isComposing) return;
      if (event.key === "Enter") {
        event.preventDefault();
        this.enter();
      } else if (event.key === "Backspace" && input.value === "" && this.values.length > 0) {
        this.change(this.values.slice(0, -1));
      }
    });
    input.addEventListener("input", (event) => {
      if (!event.isComposing && separator?.test(input.value)) this.enter(input.value.split(separator));
    });
    input.addEventListener("change", () => this.enter());
    input.parentElement.addEventListener("click", (event) => event.target === input.parentElement && input.focus());
  }

  enter(written = [this.input.value]) {
    const added = written.map((text) => text.trim()).filter((text) => text && !this.values.includes(text));
    this.input.value = "";
    if (added.length > 0) this.change([...this.values, ...new Set(added)]);
  }

  change(values) {
    this.show(values);
    this.onChange(values);
  }

  show(values) {
    if (JSON.stringify(values) === JSON.stringify(this.values)) return;
    this.values = values;
    this.input.parentElement.querySelectorAll(".value-chip").forEach((chip) => chip.remove());
    this.input.before(...values.map((value) => element(
      "span",
      { className: "value-chip" },
      value,
      iconButton("close", `Remove ${value}`, () => {
        this.change(this.values.filter((other) => other !== value));
        this.input.focus();
      }),
    )));
  }
}
