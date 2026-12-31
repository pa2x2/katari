import { defineMiddleware } from "astro:middleware";
import { translatePage } from "./languages/page-texts.ts";
import { addressIn, englishPath, readTexts, sharedTextsFile, siteLanguages, textsFile } from "./languages/site-languages.ts";

/** Turns the English a page rendered into the language of its address. */
export const onRequest = defineMiddleware(async ({ currentLocale, url }, next) => {
  const response = await next();
  const language = siteLanguages.find(({ tag }) => tag === currentLocale);
  if (!language || !response.headers.get("content-type")?.startsWith("text/html")) return response;
  const own = readTexts(textsFile(language, englishPath(url.pathname)));
  const shared = readTexts(sharedTextsFile(language));
  const html = translatePage(
    await response.text(),
    (english) => own[english] || shared[english] || undefined,
    (address) => addressIn(language.tag, address),
  );
  return new Response(html, response);
});
