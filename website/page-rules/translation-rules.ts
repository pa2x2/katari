import { readdirSync } from "node:fs";
import { resolve } from "node:path";
import { appLabels } from "../src/languages/app-labels.ts";
import { readTexts, type SiteLanguage } from "../src/languages/site-languages.ts";
import { tagsOf } from "../src/languages/text-markup.ts";
import type { Finding } from "./text-rules.ts";

const PATH_SEPARATOR = " › ";

/** Translations whose tags don't fit their English text, and labels the app shows otherwise in the language. */
export function translationFindings(language: SiteLanguage): Finding[] {
  const folder = resolve("src/translations", language.tag);
  const labels = appLabels(language.tag);
  const files = readdirSync(folder, { recursive: true, encoding: "utf8" }).filter((file) => file.endsWith(".json") && file !== "offer.json");
  return files.flatMap((file) =>
    Object.entries(readTexts(resolve(folder, file))).flatMap(([english, translation]) => {
      if (!translation) return [];
      const place = `${language.tag}/${file}`;
      if (tagsOf(english) !== tagsOf(translation)) {
        return [{ place, problem: `"${translation}" has other tags than "${english}".`, advice: "Keep every tag, in any order." }];
      }
      const translated = labelsOf(translation);
      return [...labelsOf(english)].flatMap(([tag, label]) => {
        const expected = labels.get(label);
        const actual = translated.get(tag);
        if (!expected || (actual !== undefined && expected.has(actual))) return [];
        return [{
          place,
          problem: `"${english}" names ${label} as ${actual}, which the app calls ${[...expected].join(" or ")}.`,
          advice: "Name it as the app does in the language.",
        }];
      });
    }),
  );
}

/** The app's labels a text names, by the tag they are in; a path has several. */
function labelsOf(text: string): Map<string, string> {
  return new Map(
    [...text.matchAll(/<((?:strong|span)\d*)>([^<]+)<\/\1>/g)]
      .filter(([, tag, content]) => tag!.startsWith("strong") || content!.includes(PATH_SEPARATOR))
      .flatMap(([, tag, content]) => content!.split(PATH_SEPARATOR).map((label, index) => [`${tag}/${index}`, label] as const)),
  );
}
