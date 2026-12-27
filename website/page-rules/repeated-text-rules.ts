import type { ElementNode } from "ultrahtml";
import { BLOCKS, ownText, textParts } from "./guide-text.ts";
import { SHARED_WORDS } from "./limits.ts";
import type { Finding } from "./text-rules.ts";

interface Passage {
  page: string;
  place: string;
  words: string[];
  /** Where in `words` the run begins. */
  start: number;
}

/**
 * Sentences two guide pages have in common. The same sentence in two places means that one change in the app takes two
 * edits, and the second is the one that gets forgotten.
 */
export function repeatedTextFindings(guides: { path: string; main: ElementNode }[]): Finding[] {
  const findings: Finding[] = [];
  const runs = new Map<string, Passage>();
  for (const { path, main } of guides) {
    const own: Passage[] = [];
    for (const { element, heading } of textParts(main)) {
      if (![...BLOCKS, "td"].includes(element.name)) continue;
      const words = plainWords(ownText(element));
      const place = heading ? `${path}#${heading}` : path;
      for (let start = 0; start + SHARED_WORDS <= words.length; start++) {
        own.push({ page: path, place, words, start });
      }
    }
    let reported: Passage | undefined;
    for (const passage of own) {
      const earlier = runs.get(run(passage));
      if (!earlier) continue;
      const continues = reported?.words === passage.words && passage.start < reported.start;
      if (continues) continue;
      const length = sharedLength(earlier, passage);
      reported = { ...passage, start: passage.start + length };
      const shared = passage.words.slice(passage.start, passage.start + length).join(" ");
      findings.push({
        place: passage.place,
        problem: `${length} words in a row are also in ${earlier.place}: "${shared}".`,
        advice: "Keep them where a reader looks first. The other page links there, or says only what is different on it.",
      });
    }
    for (const passage of own) {
      if (!runs.has(run(passage))) runs.set(run(passage), passage);
    }
  }
  return findings;
}

function run({ words, start }: Passage): string {
  return words.slice(start, start + SHARED_WORDS).join(" ");
}

function sharedLength(one: Passage, other: Passage): number {
  let length = SHARED_WORDS;
  while (one.words[one.start + length] !== undefined && one.words[one.start + length] === other.words[other.start + length]) length++;
  return length;
}

function plainWords(content: string): string[] {
  const letters = content.replace(/&#39;|’/g, "'").replace(/&#?\w+;/g, " ").toLowerCase();
  return letters.match(/[\p{L}\p{N}]+(?:['.][\p{L}\p{N}]+)*/gu) ?? [];
}
