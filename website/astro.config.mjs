import { fileURLToPath } from "node:url";
import sitemap from "@astrojs/sitemap";
import { defineConfig } from "astro/config";
import { usedFontSlices } from "./plugins/used-font-slices.mjs";
import { movedPages } from "./src/site/moved/moved-pages.ts";

const site = "https://pa2x2.github.io";
const base = "/katari";

export default defineConfig({
  site,
  base,
  // Compression drops the space where a line of text wraps just before a tag, gluing "under" to a bold "Content types".
  compressHTML: false,
  integrations: [sitemap({ filter: (page) => !(page.slice(`${site}${base}/`.length) in movedPages) })],
  vite: {
    plugins: [usedFontSlices(fileURLToPath(new URL("./src", import.meta.url)))],
  },
});
