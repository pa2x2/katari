// What the pages do with the script; they work without it. Copy buttons for one-time codes and passwords, and their
// status line, show only with it: every value is shown as text either way. The account menu, a <details>, also closes
// on a click elsewhere or Escape, sync times move into the viewer's time zone, and a sent form's button shows that it
// is waiting. An invite link's page fills in its code.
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

const accountMenu = document.querySelector(".account-menu");
if (accountMenu) {
  document.addEventListener("click", (event) => {
    if (!accountMenu.contains(event.target)) accountMenu.open = false;
  });
  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape" || !accountMenu.open) return;
    accountMenu.open = false;
    accountMenu.querySelector("summary").focus();
  });
}

// Sync times in the viewer's time zone: the exact time on hover, and the date of one older than a week.
const exact = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: false });
const thisYear = new Date().getFullYear();
document.querySelectorAll("time[datetime]").forEach((time) => {
  const when = new Date(time.getAttribute("datetime"));
  time.title = exact.format(when);
  if (!time.classList.contains("date")) return;
  const parts = { day: "numeric", month: "short" };
  if (when.getFullYear() !== thisYear) parts.year = "numeric";
  time.textContent = when.toLocaleDateString("en-GB", parts);
});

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
