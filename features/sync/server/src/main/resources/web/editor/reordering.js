const EDGE = 72;
const SCROLL_STEP = 12;

/**
 * Moves the rows of `list` by their handles: dragged with a mouse or a finger, or with the arrow keys. A row can go
 * between any two of the list's children, so also to either side of a part's heading.
 *
 * `onMove` gets the files of the moved chapters, that of the chapter they come before (undefined for the end), and the
 * name of the part they are in then. Dragging one of the `selected` takes them all along.
 */
export class Reordering {
  constructor(list, onMove, selected) {
    this.list = list;
    this.onMove = onMove;
    this.selected = selected;
    list.addEventListener("pointerdown", (event) => this.start(event));
    list.addEventListener("keydown", (event) => this.step(event));
  }

  start(event) {
    const handle = event.target.closest(".handle");
    if (!handle || event.button !== 0) return;
    event.preventDefault();
    handle.focus();
    const row = handle.closest("li");
    const { file } = row.dataset;
    this.moved = this.selected.has(file) ? [...this.selected] : [file];
    this.rowsMoved().forEach((moved) => moved.classList.add("moving"));
    this.pointerY = event.clientY;
    // On the page, since the rows may be drawn again meanwhile
    const dragging = new AbortController();
    const listen = (type, listener) => document.addEventListener(type, listener, { signal: dragging.signal });
    const end = () => {
      dragging.abort();
      cancelAnimationFrame(this.frame);
      this.rowsMoved().forEach((moved) => moved.classList.remove("moving"));
      this.mark(undefined);
    };
    listen("pointermove", (move) => (this.pointerY = move.clientY));
    listen("pointerup", () => {
      const { slot } = this;
      end();
      if (slot !== undefined) this.moveTo(slot);
    });
    listen("pointercancel", end);
    listen("keydown", (key) => key.key === "Escape" && end());
    this.follow();
  }

  /** Marks where the rows would go, and scrolls the page when the pointer is near its edge. */
  follow() {
    const bottom = window.innerHeight - EDGE;
    if (this.pointerY < EDGE) window.scrollBy(0, -SCROLL_STEP);
    else if (this.pointerY > bottom) window.scrollBy(0, SCROLL_STEP);
    const children = [...this.list.children];
    const slot = children.findIndex((child) => {
      const { top, height } = child.getBoundingClientRect();
      return this.pointerY < top + height / 2;
    });
    this.mark(slot < 0 ? children.length : slot);
    this.frame = requestAnimationFrame(() => this.follow());
  }

  mark(slot) {
    // Nothing comes before the first part's heading
    this.slot = slot === 0 && this.list.firstElementChild?.matches(".part") ? 1 : slot;
    const children = [...this.list.children];
    children.forEach((child, index) => {
      child.classList.toggle("drop-before", index === this.slot);
      child.classList.toggle("drop-after", index === children.length - 1 && this.slot === children.length);
    });
  }

  step(event) {
    const row = event.target.closest(".handle")?.closest("li");
    const direction = { ArrowUp: -1, ArrowDown: 1 }[event.key];
    if (!row || !direction) return;
    event.preventDefault();
    const children = [...this.list.children];
    const index = children.indexOf(row);
    const slot = direction < 0 ? index - 1 : index + 2;
    if (slot < 0 || slot > children.length || (slot === 0 && children[0].matches(".part"))) return;
    this.moved = [row.dataset.file];
    this.moveTo(slot);
  }

  moveTo(slot) {
    const children = [...this.list.children];
    const isMoved = (child) => this.moved.includes(child.dataset.file);
    // As it was: beside itself, in the same part
    if (this.moved.length === 1 && [children[slot], children[slot - 1]].some((child) => child && isMoved(child))) return;
    const before = children.slice(slot).find((child) => child.dataset.file && !isMoved(child));
    const part = children.slice(0, slot).findLast((child) => child.matches(".part"));
    this.onMove(this.moved, before?.dataset.file, part?.dataset.part);
  }

  rowsMoved() {
    return [...this.list.children].filter((child) => this.moved.includes(child.dataset.file));
  }
}
