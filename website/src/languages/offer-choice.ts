/** LanguageOffer.astro reads the same key before the page is drawn. */
const key = "katari-language-offer";

/** The visitor has said which language they want, so pages stop offering another. */
export function closeOffer() {
  try {
    localStorage.setItem(key, "closed");
  } catch {}
}
