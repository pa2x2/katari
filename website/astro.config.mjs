import { fileURLToPath } from "node:url";
import sitemap from "@astrojs/sitemap";
import { defineConfig } from "astro/config";
import { pageRules } from "./page-rules/page-rules.ts";
import { siteLanguages } from "./src/languages/site-languages.ts";
import { translatedPages } from "./src/languages/translated-pages.ts";
import { usedFontSlices } from "./plugins/used-font-slices.mjs";
import { movedPages } from "./src/site/moved/moved-pages.ts";

const site = "https://katari.kvit.cc";

export default defineConfig({
  site,
  // Compression drops the space where a line of text wraps just before a tag, gluing "under" to a bold "Content types".
  compressHTML: false,
  i18n: {
    defaultLocale: "en",
    locales: ["en", ...siteLanguages.map(({ tag, path }) => ({ path, codes: [tag] }))],
  },
  integrations: [
    translatedPages(),
    sitemap({ filter: (page) => !page.endsWith("/404/") && !(page.slice(`${site}/`.length) in movedPages) }),
    pageRules(),
  ],
  vite: {
    plugins: [usedFontSlices(fileURLToPath(new URL("./src", import.meta.url)))],
  },
});
