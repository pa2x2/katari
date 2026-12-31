/**
 * The languages the site is in besides English: those of the app that have a folder in src/translations. A page is in a
 * language once that folder has its file, such as docs/first-steps.json, and stands under the language's path,
 * such as /ru/docs/first-steps/. shared.json holds the texts of more than one page, such as the header's.
 *
 * Read from the disk rather than imported, since Astro's config and the scripts need them outside a build too.
 */
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { resolve } from "node:path";
import { appLanguages } from "./app-languages.ts";

/** The build runs in website/. */
const translations = resolve("src/translations");

export interface SiteLanguage {
  /** Such as `pt-BR`. */
  tag: string;
  /** In the language itself. */
  name: string;
  /** What its addresses start with, such as `pt-br`. */
  path: string;
}

/** English texts and their translations. One without a translation yet is empty. */
export type Texts = Record<string, string>;

export const siteLanguages: SiteLanguage[] = appLanguages
  .filter(({ tag }) => existsSync(resolve(translations, tag)))
  .map(({ tag, name }) => ({ tag, name, path: tag.toLowerCase() }));

const languagePath = new RegExp(`^(${siteLanguages.map(({ path }) => path).join("|") || "-"})/`);

/** The path of a page in English, such as `docs/first-steps/`, whatever language `pathname` is in. */
export function englishPath(pathname: string): string {
  const path = pathname.replace(/^\/|\.html$/g, "").replace(/([^/])$/, "$1/");
  return path.replace(languagePath, "");
}

/** The languages the page at an English path is in. */
export function languagesOf(path: string): SiteLanguage[] {
  return siteLanguages.filter((language) => existsSync(textsFile(language, path)));
}

/** Where a link to a page leads from a page in the language `tag`: to the same language if it has that page. */
export function addressIn(tag: string | undefined, address: string): string {
  const [, path, rest] = /^\/([^?#]*)(.*)$/.exec(address)!;
  const language = languagesOf(path!).find((candidate) => candidate.tag === tag);
  return language ? `/${language.path}/${path}${rest}` : address;
}

export function textsFile(language: SiteLanguage, path: string): string {
  return resolve(translations, language.tag, `${path.replace(/\/$/, "") || "index"}.json`);
}

export function sharedTextsFile(language: SiteLanguage): string {
  return textsFile(language, "shared");
}

export function readTexts(file: string): Texts {
  return existsSync(file) ? JSON.parse(readFileSync(file, "utf8")) : {};
}

/** The English paths of the pages a language has. */
export function pagesIn(language: SiteLanguage): string[] {
  return (readdirSync(resolve(translations, language.tag), { recursive: true, encoding: "utf8" }) as string[])
    .filter((file) => file.endsWith(".json") && !["shared.json", "offer.json"].includes(file))
    .map((file) => file.replace(/\.json$/, "/").replace(/^index\/$/, ""))
    .sort();
}

/** What a page in English says to someone whose browser prefers the language. */
export interface Offer {
  text: string;
  open: string;
  close: string;
}

export function offerIn(language: SiteLanguage): Offer {
  return JSON.parse(readFileSync(resolve(translations, language.tag, "offer.json"), "utf8"));
}
