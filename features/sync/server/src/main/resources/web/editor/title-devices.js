import { ask } from "../localsource/dialogs.js";
import { PlaceFields } from "../localsource/place-fields.js";

const chipsOnPage = () => [...document.querySelectorAll("#library [data-device]:enabled")];

/** Has `title` know which of the page's devices have it in their library, as the server wrote them. */
export function takeDevices(title) {
  for (const { dataset: { device }, checked } of chipsOnPage()) {
    if (title.accountDevices.has(device)) continue;
    title.accountDevices.set(device, { inLibrary: checked });
    title.devices.set(device, { inLibrary: checked });
  }
}

/** The devices whose library the title is in. Pressing one adds it there, or takes it out. */
export class TitleDevices {
  constructor(title, profiles) {
    this.title = title;
    this.profiles = profiles;
    this.chips = chipsOnPage();
    this.chips.forEach((chip) => chip.addEventListener("change", () => this.change(chip)));
  }

  async change(chip) {
    const { device, name, connected } = chip.dataset;
    const inLibrary = chip.checked;
    let place = { profileUuid: "", categoryKey: "" };
    if (inLibrary) {
      const chosen = await this.askPlace(name);
      if (!chosen) return this.title.redraw();
      place = chosen;
    }
    const isNow = connected !== undefined;
    const added = isNow ? `Added to the library on ${name}` : `${name} adds it to its library when it next syncs`;
    const taken = isNow ? `Taken out of the library on ${name}` : `${name} takes it out of its library when it next syncs`;
    return this.title.setDevice(device, inLibrary, place, inLibrary ? added : taken);
  }

  /** Where the title joins the library on the device called `name`; the only place there is, without asking. */
  askPlace(name) {
    const fields = new PlaceFields(this.profiles);
    fields.place = {};
    if (!fields.isChoice) return fields.place;
    return ask({ heading: `Add to library on ${name}`, content: [fields.element], confirm: "Add", read: () => fields.place });
  }

  draw() {
    this.chips.forEach((chip) => (chip.checked = this.title.devices.get(chip.dataset.device)?.inLibrary === true));
  }
}
