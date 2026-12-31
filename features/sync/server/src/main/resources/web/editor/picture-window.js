import { SignedOut } from "../localsource/api.js";
import { open } from "../localsource/dialogs.js";
import { button, element, icon, iconButton, pickFiles } from "../localsource/dom.js";
import { nameOf } from "../title/file-names.js";
import { asPicture, linkIn, pictureIn } from "../title/pictures.js";

const LABELS = { cover: "Cover", background: "Background" };

/** Where the title's `field`, its cover or background, can be seen from; undefined without one. */
export function pictureAddress(title, field) {
  const { [field]: path, chapterCover } = title.arrangement ?? {};
  if (path) return title.pictureAddress(path);
  return field === "cover" && chapterCover ? `${title.picturesPath}/${chapterCover}` : undefined;
}

/** Shows the picture at `address` in `box`, or none; a box is `wide` for a wide one. One the browser can't show is left out. */
export function showPicture(box, address) {
  const shown = box.querySelector("img");
  if ((shown?.getAttribute("src") ?? undefined) === address) return;
  shown?.remove();
  box.classList.remove("wide");
  if (address) {
    box.prepend(element("img", {
      src: address,
      alt: "",
      on: {
        load: ({ target }) => target.parentElement === box && box.classList.toggle("wide", isWide(target)),
        error: (event) => event.target.remove(),
      },
    }));
  }
}

export const isWide = (picture) => picture.naturalWidth > picture.naturalHeight;

/** Has the person change the title's `field`, its cover or background, in every way there is to give a picture. */
export async function changePicture(title, field, api) {
  const label = LABELS[field];
  const closing = new AbortController();
  const { signal } = closing;
  const change = await open(label, (close) => {
    const use = async (file) => {
      const picture = file && await asPicture(file);
      if (picture) close(() => title.setPicture(field, picture));
      else say("That isn't a picture Katari can show.");
    };
    const link = element("input", { type: "url", className: "in", placeholder: "Or paste a link to one", autocomplete: "off", attributes: { "aria-label": "Link to a picture" } });
    const note = element("p", { className: "sub", hidden: true, attributes: { role: "status" } });
    const say = (text, isProblem = true) => {
      note.hidden = !text;
      note.textContent = text;
      note.classList.toggle("bad", isProblem);
    };
    const follow = async (address) => {
      link.value = address;
      say("Getting the picture…", false);
      try {
        await use(await api.linkedPicture(address, signal));
      } catch (error) {
        if (signal.aborted) return;
        say(error instanceof SignedOut
          ? "You are signed out. Sign in again and start over."
          : "That site didn't give the picture. Copy the picture itself and paste it here.");
      }
    };
    link.addEventListener("change", () => link.value.trim() && follow(link.value.trim()));
    document.addEventListener("paste", async (event) => {
      const picture = await pictureIn(event.clipboardData);
      if (picture) return use(picture);
      const text = event.clipboardData.getData("text/plain").trim();
      if (event.target !== link && /^https?:\S+$/.test(text)) follow(text);
      else if (event.target === link && text) setTimeout(() => link.dispatchEvent(new Event("change")));
    }, { signal });

    const zone = pictureZone({
      label,
      onDrop: async (transfer) => {
        const address = linkIn(transfer);
        const picture = await pictureIn(transfer);
        if (picture) use(picture);
        else if (address) follow(address);
        else say("That isn't a picture Katari can show.");
      },
      onFile: use,
    });
    const own = ownPictures(title, field);
    const current = title.arrangement?.[field];
    const preview = element("div", { className: `picture ${field}` });
    showPicture(preview, pictureAddress(title, field));
    return [
      iconButton("close", "Close", () => close()),
      element(
        "div",
        { className: `picture-window of-${field}` },
        preview,
        element(
          "div",
          { className: "picture-ways" },
          zone,
          link,
          note,
          own.length > 0 && element("h3", { className: "lbl" }, "Pictures in its files"),
          own.length > 0 && element("div", { className: "own-pictures" }, own.map((path) => element(
            "button",
            { type: "button", title: nameOf(path), attributes: { "aria-label": `Use ${nameOf(path)}` }, on: { click: () => close(() => title.usePicture(field, path)) } },
            element("img", { src: title.pictureAddress(path), alt: "", loading: "lazy" }),
          ))),
        ),
      ),
      current && button(`Remove ${label.toLowerCase()}`, "bt t danger", () => close(() => title.removePicture(field))),
    ];
  }, "picture-dialog");
  closing.abort();
  change?.();
}

/** Where a picture is dropped or pasted, and what else can give one. */
function pictureZone({ label, onDrop, onFile }) {
  const hint = element("p", {}, "Drop a picture here from any window");
  const zone = element(
    "div",
    { className: "picture-zone" },
    icon("image"),
    element("p", { className: "paste-hint" }, element("kbd", {}, "Ctrl"), " ", element("kbd", {}, "V"), " pastes a copied picture"),
    hint,
    element(
      "div",
      { className: "card-actions" },
      button("Choose file", "bt o", () => pickFiles("pick-picture", ([file]) => onFile(file))),
      // Browsers have it only on pages from HTTPS
      navigator.clipboard?.read && button("Paste", "bt o", async () => onFile(await copiedPicture())),
    ),
  );
  const over = (isOver) => (event) => {
    event.preventDefault();
    zone.classList.toggle("over", isOver);
    hint.textContent = isOver ? `Drop to use it as the ${label.toLowerCase()}` : "Drop a picture here from any window";
  };
  zone.addEventListener("dragover", over(true));
  zone.addEventListener("dragleave", over(false));
  zone.addEventListener("drop", (event) => {
    over(false)(event);
    event.stopPropagation();
    onDrop(event.dataTransfer);
  });
  return zone;
}

async function copiedPicture() {
  try {
    for (const item of await navigator.clipboard.read()) {
      const type = item.types.find((each) => each.startsWith("image/"));
      if (type) return new File([await item.getType(type)], "", { type });
    }
  } catch {
    // The person didn't allow it
  }
  return undefined;
}

/** The pictures among the title's files that aren't pages: the unused ones, and what the other field and the stills show. */
function ownPictures(title, field) {
  const { arrangement } = title;
  if (!arrangement) return [];
  const other = arrangement[field === "cover" ? "background" : "cover"];
  const paths = [
    other,
    ...arrangement.unplaced.filter(({ kind }) => kind === "PICTURE").map(({ path }) => path),
    ...title.chapters.map(({ preview }) => preview),
  ];
  return [...new Set(paths)].filter((path) => path && title.pictureAddress(path));
}
