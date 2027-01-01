/**
 * What the site's texts and the app's have in common. It needs no package, so that the names in the translations can be
 * checked in a checkout where `npm ci` never ran.
 */

/** The bare tags of a text in alphabetical order, which its translation has to have too. */
export function tagsOf(text: string): string {
  return (text.match(/<\/?\w+\/?>/g) ?? []).sort().join(" ");
}

const REFERENCES: Record<string, string> = { amp: "&", lt: "<", gt: ">", quot: '"', apos: "'", nbsp: "\u00a0" };

export function decode(text: string): string {
  return text.replace(/&(?:#(\d+)|#x([\da-f]+)|(\w+));/gi, (reference, decimal, hexadecimal, name) => {
    if (decimal) return String.fromCodePoint(Number(decimal));
    if (hexadecimal) return String.fromCodePoint(parseInt(hexadecimal, 16));
    return REFERENCES[name] ?? reference;
  });
}
