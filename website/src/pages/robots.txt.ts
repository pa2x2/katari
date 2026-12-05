import type { APIContext } from "astro";
import { sitePath } from "../site/links.ts";

export function GET({ site }: APIContext): Response {
  const sitemap = new URL(sitePath("sitemap-index.xml"), site);
  return new Response(`User-agent: *\nAllow: /\n\nSitemap: ${sitemap}\n`, { headers: { "content-type": "text/plain" } });
}
