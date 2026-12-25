import { readdirSync, readFileSync } from "node:fs";
import { join, sep } from "node:path";
import { fileURLToPath } from "node:url";
import type { AstroIntegration } from "astro";
import { parse } from "ultrahtml";
import { addressFindings, type BuiltPage } from "./address-rules.ts";
import { elements } from "./html.ts";
import { PAGES_WRITTEN_ELSEWHERE } from "./limits.ts";
import { textFindings } from "./text-rules.ts";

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

        const text = pages
          .filter((page) => !PAGES_WRITTEN_ELSEWHERE.includes(page.path))
          .flatMap((page) => {
            const main = page.elements.find((element) => element.name === "main" && element.attributes["data-guide"] !== undefined);
            return main ? textFindings(page.path, main) : [];
          });
        const findings = [...addressFindings(pages, new Set(files.filter((file) => /\.\w+$/.test(file)))), ...text];
        if (findings.length === 0) return;
        for (const { place, problem, advice } of findings) logger.error(`${place}\n  ${problem}\n  ${advice}`);
        throw new Error(`The website breaks ${findings.length} page ${findings.length === 1 ? "rule" : "rules"}, listed above.`);
      },
    },
  };
}
