import { element } from "./dom.js";

/** The fields that say which profile's library a title joins on a device, and in which category; none where there is no choice. */
export class PlaceFields {
  constructor(profiles, onChange = () => {}) {
    this.profiles = profiles;
    this.onChange = onChange;
    this.profile = element("select", { className: "in", id: "library-profile" }, profiles.map(({ uuid, name }) => element("option", { value: uuid }, name)));
    this.category = element("select", { className: "in", id: "library-category" });
    this.categoryField = labelled("Category", this.category);
    this.element = element("div", { className: "place-fields" }, labelled("Profile", this.profile), this.categoryField);
    this.element.firstChild.hidden = profiles.length < 2;
    this.place = {};
    this.profile.addEventListener("change", () => {
      this.place = { profileUuid: this.profile.value };
      onChange();
    });
    this.category.addEventListener("change", () => onChange());
  }

  get isChoice() {
    return this.profiles.length > 1 || this.profiles.some(({ categories }) => categories.length > 0);
  }

  get place() {
    return { profileUuid: this.profile.value, categoryKey: this.category.value };
  }

  set place({ profileUuid, categoryKey }) {
    const chosen = this.profiles.find(({ uuid }) => uuid === profileUuid) ?? this.profiles[0];
    this.profile.value = chosen?.uuid ?? "";
    const categories = chosen?.categories ?? [];
    this.categoryField.hidden = categories.length === 0;
    this.category.replaceChildren(
      element("option", { value: "" }, "As set in Katari"),
      ...categories.map(({ key, name }) => element("option", { value: key }, name)),
    );
    this.category.value = categories.some(({ key }) => key === categoryKey) ? categoryKey : "";
  }
}

const labelled = (label, field) =>
  element("div", { className: "labelled" }, element("label", { className: "lbl", htmlFor: field.id }, label), field);
