import { readdirSync, readFileSync } from "node:fs";
import { resolve } from "node:path";
import type { Finding } from "./text-rules.ts";

const STYLE = /<style[^>]*>[\s\S]*?<\/style>/g;
const DECLARATION = /(?<=[\s;{])([a-z-]+):\s*([^;{}]+);/g;
const SIDE = /^(left|right|(margin|padding|border|scroll-margin|scroll-padding)-(left|right)(-\w+)?)$/;
const FOUR_SIDES = /^(margin|padding|inset|border-width|border-style|border-color)$/;
/** One value of a list, with the spaces in its brackets, two deep at most. */
const VALUE = /(?:[\w-]*\((?:[^()]|\([^()]*\))*\)|[^\s()]+)+/g;

/**
 * Styles that place something by left and right. They look right in every language but those written from right to left,
 * where the page turns around and they stay, which nobody sees who doesn't look at it in Arabic.
 */
export function directionFindings(): Finding[] {
  const sources = resolve("src");
  return (readdirSync(sources, { recursive: true, encoding: "utf8" }) as string[])
    .filter((file) => /\.(astro|css)$/.test(file))
    .flatMap((file) => {
      const source = readFileSync(resolve(sources, file), "utf8");
      const styles = file.endsWith(".css") ? [source] : [...source.matchAll(STYLE)].map(([style]) => style);
      return styles
        .flatMap((style) => [...style.replace(/\/\*[\s\S]*?\*\//g, "").matchAll(DECLARATION)])
        .filter(([, property, value]) => namesASide(property!, value!))
        .map(([declaration]) => ({
          place: `src/${file}`,
          problem: `"${declaration}" places by left and right.`,
          advice: "Place by start and end, such as margin-inline-start, inset-inline-end, padding-inline or text-align: start.",
        }));
    });
}

function namesASide(property: string, value: string): boolean {
  if (SIDE.test(property)) return true;
  if (property === "text-align" || property === "float" || property === "clear") return /^(left|right)$/.test(value.trim());
  const sides = FOUR_SIDES.test(property) ? (value.match(VALUE) ?? []) : [];
  return sides.length === 4 && sides[1] !== sides[3];
}
