/** Scrolls a side list that is taller than the window to the middle of `link`, which would otherwise be out of view or faded. */
export function showInSideList(list: HTMLElement, link: HTMLElement): void {
  if (list.scrollHeight <= list.clientHeight) return;
  const offset = link.getBoundingClientRect().top - list.getBoundingClientRect().top + list.scrollTop;
  list.scrollTop = offset - (list.clientHeight - link.offsetHeight) / 2;
}
