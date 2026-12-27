import { byId, element } from "./dom.js";

const REMEMBERED = "katari.library";

/**
 * The devices whose library a title is in, or joins as it is saved, and the profile and category it joins there.
 *
 * What is chosen for one that `isNew` is remembered for the next of the same `kind`. `onChange` hears of each change.
 */
export class LibraryChoice {
  constructor(profiles, { isNew, kind, onChange }) {
    this.profiles = profiles;
    this.isNew = isNew;
    this.kind = kind;
    this.onChange = onChange;
    this.switches = [...document.querySelectorAll("#library .switch:enabled")];
    if (this.switches.length === 0) return;
    this.place = byId("library-place");
    this.profile = byId("library-profile");
    this.category = byId("library-category");
    this.profile.append(...profiles.map(({ uuid, name }) => element("option", { value: uuid }, name)));
    const { profile, category } = this.place.dataset;
    this.choosePlace({ profile, category });
    this.switches.forEach((device) => device.addEventListener("change", () => this.changed()));
    this.profile.addEventListener("change", () => {
      this.choosePlace({ profile: this.profile.value });
      this.changed();
    });
    this.category.addEventListener("change", () => this.changed());
  }

  changed() {
    this.isTouched = true;
    this.onChange();
  }

  choosePlace({ profile, category }) {
    const chosen = this.profiles.find(({ uuid }) => uuid === profile) ?? this.profiles[0];
    this.profile.value = chosen?.uuid ?? "";
    const categories = chosen?.categories ?? [];
    this.category.replaceChildren(
      element("option", { value: "" }, "As set in Katari"),
      ...categories.map(({ key, name }) => element("option", { value: key }, name)),
    );
    this.category.value = categories.some(({ key }) => key === category) ? category : "";
  }

  draw() {
    if (this.switches.length === 0) return;
    this.recall();
    const hasProfiles = this.profiles.length > 1;
    const hasCategories = this.category.options.length > 1;
    this.profile.closest(".labelled").hidden = !hasProfiles;
    this.category.closest(".labelled").hidden = !hasCategories;
    this.place.hidden = !this.switches.some(isToJoin) || (!hasProfiles && !hasCategories);
  }

  /** Has everything as it was left with the last title of this kind that was added, until the person changes it. */
  recall() {
    const { isNew } = this;
    const kind = this.kind();
    if (this.isTouched || kind === this.recalled) return;
    this.recalled = kind;
    const last = remembered()[kind] ?? {};
    if (isNew) this.switches.forEach((device) => (device.checked = Boolean(last.devices?.[device.dataset.device])));
    if (isNew || !("profile" in this.place.dataset)) this.choosePlace(last);
  }

  /** What the title's devices are to do, of which the server leaves out what is so already. */
  changes() {
    return this.switches
      .filter((device) => device.checked !== device.defaultChecked || isToJoin(device))
      .map((device) => ({
        device: device.dataset.device,
        inLibrary: device.checked,
        profileUuid: this.profile.value,
        categoryKey: this.category.value,
      }));
  }

  /** After a new title was added. */
  remember() {
    if (!this.isNew || this.switches.length === 0) return;
    const all = remembered();
    const kind = this.kind();
    const devices = Object.fromEntries(this.switches.map((device) => [device.dataset.device, device.checked]));
    all[kind] = {
      // Another account signed in to with this browser has devices of its own
      devices: { ...all[kind]?.devices, ...devices },
      profile: this.profile.value,
      category: this.category.value,
    };
    try {
      localStorage.setItem(REMEMBERED, JSON.stringify(all));
    } catch {
      // A browser that keeps nothing starts over with the next title
    }
  }
}

/** Whether the switch of a device whose library the title isn't in is on. */
const isToJoin = (device) => device.checked && !device.closest(".there");

function remembered() {
  try {
    return JSON.parse(localStorage.getItem(REMEMBERED)) ?? {};
  } catch {
    return {};
  }
}
