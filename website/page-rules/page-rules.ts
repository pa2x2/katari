import { readdirSync, readFileSync } from "node:fs";
import { join, sep } from "node:path";
import { fileURLToPath } from "node:url";
import type { AstroIntegration } from "astro";
import { parse } from "ultrahtml";
import { englishPath, siteLanguages } from "../src/languages/site-languages.ts";
import { untranslatedTexts } from "../src/languages/untranslated.ts";
import { addressFindings, type BuiltPage } from "./address-rules.ts";
import { directionFindings } from "./direction-rules.ts";
import { elements } from "./html.ts";
import { PAGES_OF_ONE_VERSION, PAGES_WRITTEN_ELSEWHERE } from "./limits.ts";
import { repeatedTextFindings } from "./repeated-text-rules.ts";
import { textFindings } from "./text-rules.ts";
import { translationFindings } from "./translation-rules.ts";

/**
 * Fails the build on what can be counted about a readable, unbroken page. It reads the built HTML, so text from a
 * component, a loop or a file is checked like text written into the page. The website-pages skill holds the rules that
 * take judgement.
 */
export function pageRules(): AstroIntegration {
  return {
    name: "page-rules",
    hooks: {
      "astro:build:done": ({ dir, logger }) => {
        const root = fileURLToPath(dir);
        const files = readdirSync(root, { recursive: true, encoding: "utf8" }).map((file) => file.split(sep).join("/"));
        const pages: BuiltPage[] = files
          .filter((file) => file.endsWith(".html"))
          .map((file) => ({
            path: file.replace(/(^|\/)index\.html$/, "$1"),
            elements: [...elements(parse(readFileSync(join(root, file), "utf8")))],
          }));

        // The limits are set for English, and a translation has the shape of the page it follows.
        const guides = pages.filter(({ path }) => englishPath(path) === path).flatMap(({ path, elements }) => {
          const main = elements.find((element) => element.name === "main" && element.attributes["data-guide"] !== undefined);
          return main && !PAGES_WRITTEN_ELSEWHERE.includes(path) ? [{ path, main }] : [];
        });
        const findings = [
          ...addressFindings(pages, new Set(files.filter((file) => /\.\w+$/.test(file)))),
          ...guides.flatMap(({ path, main }) => textFindings(path, main)),
          ...siteLanguages.flatMap(translationFindings),
          ...directionFindings(),
          ...repeatedTextFindings(guides.filter(({ path }) => !path.startsWith(PAGES_OF_ONE_VERSION))),
        ];
        for (const language of siteLanguages) {
          const missing = untranslatedTexts(language, root).length;
          if (missing > 0) logger.warn(`${language.name} pages: texts still in English: ${missing}. "npm run translations" puts them in src/translations.`);
        }
        if (findings.length === 0) return;
        for (const { place, problem, advice } of findings) logger.error(`${place}\n  ${problem}\n  ${advice}`);
        throw new Error(`The website breaks ${findings.length} page ${findings.length === 1 ? "rule" : "rules"}, listed above.`);
      },
    },
  };
}
