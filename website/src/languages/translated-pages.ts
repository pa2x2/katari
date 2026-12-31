import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";
import type { AstroIntegration } from "astro";
import { pagesIn, siteLanguages } from "./site-languages.ts";

/**
 * Gives each page a language has its address there. The English page renders at both; src/middleware.ts then puts the
 * translations in.
 */
export function translatedPages(): AstroIntegration {
  return {
    name: "translated-pages",
    hooks: {
      "astro:config:setup": ({ config, injectRoute }) => {
        for (const language of siteLanguages) {
          for (const page of pagesIn(language)) {
            const file = [`${page.replace(/\/$/, "")}.astro`, `${page}index.astro`]
              .map((name) => fileURLToPath(new URL(`pages/${name}`, config.srcDir)))
              .find((candidate) => existsSync(candidate));
            if (!file) throw new Error(`src/translations/${language.tag} has ${page || "index"}, which is no page of the site`);
            injectRoute({ pattern: `/${language.path}/${page}`, entrypoint: file, prerender: true });
          }
        }
      },
    },
  };
}
