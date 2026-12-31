/**
 * Brings the files in src/translations in line with the English site in dist, so build it first. A text without a
 * translation gets an empty one to fill in, a text the site no longer has goes, and one that is on several pages moves to
 * shared.json. `npm run translations -- docs/sync/ docs/video/` starts those pages in every language, and `-- --check`
 * changes nothing, lists what isn't translated and fails when something isn't.
 */
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { parseArgs } from "node:util";
import { pagesIn, readTexts, sharedTextsFile, type SiteLanguage, siteLanguages, type Texts, textsFile } from "../src/languages/site-languages.ts";
import { builtTexts, untranslatedTexts } from "../src/languages/untranslated.ts";

const { values, positionals } = parseArgs({ options: { check: { type: "boolean", default: false } }, allowPositionals: true });

if (values.check) {
  const missing = siteLanguages.flatMap((language) => untranslatedTexts(language, "dist").map((text) => ({ language, ...text })));
  for (const { language, page, text } of missing) console.log(`${language.tag} ${page || "index"}: ${text}`);
  console.log(`Website texts without a translation: ${missing.length}`);
  process.exitCode = missing.length > 0 ? 1 : 0;
} else {
  for (const language of siteLanguages) update(language, [...new Set([...pagesIn(language), ...positionals.map((page) => (page === "index" ? "" : page))])]);
}

function update(language: SiteLanguage, pages: string[]) {
  const texts = new Map(pages.map((page) => [page, builtTexts("dist", page)]));
  const uses = new Map<string, number>();
  for (const text of [...texts.values()].flat()) uses.set(text, (uses.get(text) ?? 0) + 1);

  const before = new Map(pages.map((page) => [page, readTexts(textsFile(language, page))]));
  const shared = readTexts(sharedTextsFile(language));
  // A text that comes to another page, or to a second one, keeps the translation it has.
  const known: Texts = Object.assign({}, ...before.values(), shared);

  const write = (file: string, wanted: string[], own: Texts) => {
    mkdirSync(dirname(file), { recursive: true });
    writeFileSync(file, `${JSON.stringify(Object.fromEntries(wanted.map((text) => [text, own[text] || known[text] || ""])), null, 2)}\n`);
  };
  // A page's own translation of a shared text is for where the text means something else there.
  for (const [page, wanted] of texts) {
    const own = before.get(page)!;
    write(textsFile(language, page), wanted.filter((text) => uses.get(text) === 1 || (own[text] && shared[text] && own[text] !== shared[text])), own);
  }
  const several = [...uses].filter(([, count]) => count > 1).map(([text]) => text);
  write(sharedTextsFile(language), several, shared);

  const missing = [...uses.keys()].filter((text) => !known[text]).length;
  const gone = Object.keys(known).filter((text) => !uses.has(text)).length;
  console.log(`${language.name}: ${uses.size} texts on ${pages.length} pages, ${missing} to translate, ${gone} removed`);
}
