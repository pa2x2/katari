import { readdirSync } from "node:fs";
import { resolve } from "node:path";

/** The build runs in website/, beside the app's translations. */
const translations = resolve("../core/i18n/src/commonMain/moko-resources");

export interface AppLanguage {
  tag: string;
  /** In the language itself, which is how its readers look for it. */
  name: string;
}

/** The languages the app is translated into, one per folder of its translations, so a new one is listed by itself. */
export const appLanguages: AppLanguage[] = readdirSync(translations)
  .map((folder) => (folder === "base" ? "en" : folder.replace("-r", "-")))
  .map((tag) => ({ tag, name: ownName(tag) }))
  .sort((one, other) => one.name.localeCompare(other.name, "en"));

function ownName(tag: string): string {
  const name = new Intl.DisplayNames(tag, { type: "language" }).of(tag)!;
  // Many languages write their names in lowercase, which reads as a slip in a list
  return name.charAt(0).toLocaleUpperCase(tag) + name.slice(1);
}
