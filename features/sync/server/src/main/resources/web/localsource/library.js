import { byId } from "./dom.js";
import { PlaceFields } from "./place-fields.js";

const REMEMBERED = "katari.library";

/**
 * The devices whose library new titles join, and the profile and category they join there. What is chosen is remembered
 * for the next titles of the same `kind`.
 */
export class LibraryChoice {
  constructor(profiles, { kind }) {
    this.kind = kind;
    this.devices = [...document.querySelectorAll("#library-devices [data-device]:enabled")];
    if (this.devices.length === 0) return;
    this.fields = new PlaceFields(profiles, () => (this.isTouched = true));
    byId("library-place").append(this.fields.element);
    this.devices.forEach((device) => device.addEventListener("change", () => {
      this.isTouched = true;
      this.draw();
    }));
  }

  draw() {
    if (this.devices.length === 0) return;
    this.recall();
    byId("library-place").hidden = !this.fields.isChoice || !this.devices.some((device) => device.checked);
  }

  /** Has everything as it was left with the last title of this kind that was added, until the person changes it. */
  recall() {
    const kind = this.kind();
    if (this.isTouched || kind === this.recalled) return;
    this.recalled = kind;
    const last = remembered()[kind] ?? {};
    this.devices.forEach((device) => (device.checked = Boolean(last.devices?.[device.dataset.device])));
    this.fields.place = { profileUuid: last.profile, categoryKey: last.category };
  }

  /** Forgets what was changed without being remembered. */
  reset() {
    this.isTouched = false;
    this.recalled = undefined;
    this.draw();
  }

  /** What the devices are to do with a title that is added. */
  changes() {
    return this.devices
      .filter((device) => device.checked)
      .map((device) => ({ device: device.dataset.device, inLibrary: true, ...this.fields.place }));
  }

  /** After new titles were added. */
  remember() {
    if (this.devices.length === 0) return;
    const all = remembered();
    const kind = this.kind();
    const devices = Object.fromEntries(this.devices.map((device) => [device.dataset.device, device.checked]));
    const { profileUuid, categoryKey } = this.fields.place;
    all[kind] = {
      // Another account signed in to with this browser has devices of its own
      devices: { ...all[kind]?.devices, ...devices },
      profile: profileUuid,
      category: categoryKey,
    };
    try {
      localStorage.setItem(REMEMBERED, JSON.stringify(all));
    } catch {
      // A browser that keeps nothing starts over with the next title
    }
  }
}

function remembered() {
  try {
    return JSON.parse(localStorage.getItem(REMEMBERED)) ?? {};
  } catch {
    return {};
  }
}
