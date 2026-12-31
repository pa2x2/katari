import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { pageTexts } from "./page-texts.ts";
import { pagesIn, readTexts, sharedTextsFile, type SiteLanguage, textsFile } from "./site-languages.ts";

/** The texts of a page in English, from the site built in `site`. */
export function builtTexts(site: string, page: string): string[] {
  const file = [join(site, page, "index.html"), join(site, page.replace(/\/$/, ".html"))].find((candidate) => existsSync(candidate));
  if (!file) throw new Error(`${site} has no page ${page || "index"}`);
  return pageTexts(readFileSync(file, "utf8"));
}

/** What the pages of a language still show in English, each text once, by the first page it is on. */
export function untranslatedTexts(language: SiteLanguage, site: string): { page: string; text: string }[] {
  const shared = readTexts(sharedTextsFile(language));
  const found = new Set<string>();
  return pagesIn(language).flatMap((page) => {
    const own = readTexts(textsFile(language, page));
    return builtTexts(site, page)
      .filter((text) => !own[text] && !shared[text] && !found.has(text))
      .map((text) => {
        found.add(text);
        return { page, text };
      });
  });
}
