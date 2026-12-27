/** The row of a folder: its checkbox, and what is in it or how far its title is. */
export class FolderRow {
  constructor(element, onChosen) {
    this.element = element;
    this.place = element.dataset.place;
    this.box = element.querySelector("input");
    this.box.addEventListener("change", onChosen);
  }

  get canImport() {
    return !this.box.disabled;
  }

  get bytes() {
    return Number(this.box.dataset.bytes);
  }

  get isChosen() {
    return this.box.checked;
  }

  set isChosen(isChosen) {
    this.box.checked = isChosen;
  }

  /** Shows it as the server says it is now, which leaves out what doesn't apply. */
  show({ text, copied, link, canImport = false, isProblem = false }) {
    this.box.disabled = !canImport;
    if (!canImport) this.isChosen = false;
    this.element.classList.toggle("problem", isProblem);
    this.element.querySelector(".sub").textContent = text;
    const bar = this.element.querySelector("progress");
    bar.hidden = copied === undefined;
    bar.value = copied ?? 0;
    const open = this.element.querySelector("a");
    open.hidden = link === undefined;
    if (link) open.href = link;
  }
}
