/**
 * The titles being added and changed, on whichever page the person is.
 *
 * "change" says that one of them changed, "progress" that more of its files has gone, "saved" that changes of a title
 * the account has were kept, and "added" that a new one was.
 */
export class Works extends EventTarget {
  constructor() {
    super();
    this.all = new Set();
  }

  add(work) {
    if (this.all.has(work)) return;
    this.all.add(work);
    const watching = new AbortController();
    const { signal } = watching;
    work.addEventListener("change", () => {
      this.tidy(work, watching);
      this.tell("change", { work });
    }, { signal });
    work.addEventListener("progress", () => this.tell("progress", { work }), { signal });
    work.addEventListener("saved", ({ what, undo, isAdded }) => {
      if (isAdded) return this.tell("added", { work });
      this.tell("saved", {
        work,
        what,
        undo: undo && (() => {
          this.add(work);
          undo();
        }),
      });
    }, { signal });
    this.tell("change", { work });
  }

  tell(type, detail) {
    this.dispatchEvent(Object.assign(new Event(type), detail));
  }

  /** Lets go of `work` once all of it is saved and no page shows it. */
  tidy(work, watching) {
    if (work.isOpen || work.isUnfinished) return;
    watching.abort();
    this.all.delete(work);
  }

  /** The work on the title the account has under `key`. */
  find(key) {
    return [...this.all].find(({ title }) => title.key === key);
  }

  get isUnfinished() {
    return [...this.all].some((work) => work.isUnfinished);
  }
}
