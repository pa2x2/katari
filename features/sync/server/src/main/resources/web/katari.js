// What the pages do with the script; they work without it. Copy buttons for one-time codes and passwords, and their
// status line, show only with it: every value is shown as text either way. Menus, each a <details>, also close on a
// click elsewhere or Escape, sync times, backup times and the Activity list move into the viewer's time zone, and a
// sent form's button shows that it is waiting. An invite link's page fills in its code.
const status = document.getElementById("copy-status");

document.querySelectorAll("[data-copy]").forEach((button) => {
  const label = button.textContent;
  button.hidden = false;
  button.addEventListener("click", async () => {
    const copied = await copy(button.dataset.copy);
    button.focus();
    if (status) status.textContent = copied ? "Copied to the clipboard" : "Couldn't copy. Select the text and copy it.";
    if (!copied) return;
    button.textContent = "Copied";
    setTimeout(() => { button.textContent = label; }, 2000);
  });
});

async function copy(text) {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    // The clipboard API exists only over HTTPS and on localhost, and most servers at home are opened over plain HTTP.
    // The older copy command still works there while the click lasts.
    const area = document.createElement("textarea");
    area.value = text;
    area.setAttribute("readonly", "");
    area.style.position = "fixed";
    area.style.opacity = "0";
    document.body.append(area);
    area.select();
    let copied = false;
    try {
      copied = document.execCommand("copy");
    } catch {
      copied = false;
    }
    area.remove();
    return copied;
  }
}

const openMenus = () => document.querySelectorAll(".menu-of[open]");
document.addEventListener("click", (event) => {
  openMenus().forEach((menu) => {
    // An item that does something on the page leaves its menu behind it
    if (!menu.contains(event.target) || event.target.closest('.menu button[type="button"]')) menu.open = false;
  });
});
document.addEventListener("keydown", (event) => {
  if (event.key !== "Escape") return;
  openMenus().forEach((menu) => {
    menu.open = false;
    menu.querySelector("summary").focus();
  });
});

// Sync times in the viewer's time zone: the exact time on hover, and the date of one older than a week. A backup's
// time is exact already.
const exact = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: false });
const thisYear = new Date().getFullYear();
document.querySelectorAll("time[datetime]:not(.activity time)").forEach((time) => {
  const when = new Date(time.getAttribute("datetime"));
  if (time.classList.contains("exact")) {
    time.textContent = exact.format(when);
    return;
  }
  time.title = exact.format(when);
  if (!time.classList.contains("date")) return;
  const parts = { day: "numeric", month: "short" };
  if (when.getFullYear() !== thisYear) parts.year = "numeric";
  time.textContent = when.toLocaleDateString("en-GB", parts);
});

// The Activity list in the viewer's time zone: each row's time, and the day headings written again for the viewer's
// days, as the page writes them ("Today", "Yesterday", "Mon 30 Nov").
const activity = document.querySelector("table.activity tbody");
if (activity) {
  const clock = new Intl.DateTimeFormat("en-GB", { hour: "2-digit", minute: "2-digit", hour12: false });
  const dayName = new Intl.DateTimeFormat("en-GB", { weekday: "short", day: "numeric", month: "short" });
  const dayOf = (date) => new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime();
  const today = dayOf(new Date());
  const yesterday = dayOf(new Date(Date.now() - 86400000));
  const heading = activity.querySelector("tr.day");
  activity.querySelectorAll("tr.day").forEach((row) => row.remove());
  let shown = null;
  for (const row of [...activity.rows]) {
    const time = row.querySelector("td.at time");
    const when = new Date(time.getAttribute("datetime"));
    time.textContent = clock.format(when);
    const day = dayOf(when);
    if (day === shown) continue;
    shown = day;
    const dayRow = heading.cloneNode(true);
    dayRow.querySelector("th").textContent =
      day === today ? "Today" : day === yesterday ? "Yesterday" : dayName.format(when).replace(",", "");
    row.before(dayRow);
  }
}

// A sent form's button shows that the server is working, and pressing it again doesn't send the form twice (two
// Invite presses would make two working invites).
document.querySelectorAll("form").forEach((form) => {
  form.addEventListener("submit", (event) => {
    if (form.dataset.sent) {
      event.preventDefault();
      return;
    }
    form.dataset.sent = "true";
    event.submitter?.setAttribute("aria-busy", "true");
  });
});
// Going back to a page restores it as it was left, sent forms included.
window.addEventListener("pageshow", (event) => {
  if (!event.persisted) return;
  document.querySelectorAll("form[data-sent]").forEach((form) => delete form.dataset.sent);
  document.querySelectorAll('[aria-busy="true"]').forEach((button) => button.removeAttribute("aria-busy"));
});

// An invite link's page: the code comes in the address's fragment, which never reaches the server, and goes into
// the Open in Katari link the page wrote with a slot for it.
const join = document.getElementById("join");
const joinCode = decodeURIComponent(location.hash.slice(1)).trim();
if (join && /^[0-9A-Za-z-]{4,32}$/.test(joinCode)) {
  join.querySelector("a").href = join.dataset.link.replace(join.dataset.slot, joinCode);
  join.querySelector("code").textContent = joinCode;
  join.hidden = false;
}
