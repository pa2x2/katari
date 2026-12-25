import type { ElementNode, Node } from "ultrahtml";
import { elements, hasClass, outermost, text, words } from "./html.ts";
import { BLOCK_LABELS, BLOCK_WORDS, CODE_LINE_CHARACTERS, HEADING_WORDS, UNLIMITED_CODE } from "./limits.ts";

export interface Finding {
  /** The page, with the nearest heading's id when there is one. */
  place: string;
  problem: string;
  /** What to do about it. */
  advice: string;
}

const HEADINGS = ["h1", "h2", "h3"];
const BLOCKS = ["p", "li", "dd"];
/** Blocks and whatever else stands apart from a block's own sentences. */
const NESTED = [...BLOCKS, "ul", "ol", "dl", "table", "pre", "figure", "details"];
/** Looked up rather than read through, so their words don't make a section long. */
const LOOKED_UP = ["dl", "table", "pre", "figure"];

const isLabel = (element: ElementNode) => element.name === "strong" || hasClass(element, "path");

/** What the text of one guide page breaks. */
export function textFindings(path: string, main: ElementNode): Finding[] {
  const findings: Finding[] = [];
  let heading = "";
  let underHeading = 0;
  const add = (problem: string, advice: string) => findings.push({ place: heading ? `${path}#${heading}` : path, problem, advice });

  const closeHeading = () => {
    if (underHeading > HEADING_WORDS) {
      add(
        `${underHeading} words of text under one heading. The limit is ${HEADING_WORDS}.`,
        "Give each question in it a Topic, move what few readers need to a page of its own, or cut.",
      );
    }
    underHeading = 0;
  };

  const visit = (node: Node, lookedUp: boolean) => {
    for (const element of outermost(node, () => true)) {
      const { name } = element;
      if (name === "nav" || name === "footer" || name === "script" || name === "style") continue;
      if (HEADINGS.includes(name)) {
        closeHeading();
        heading = element.attributes.id ?? heading;
        continue;
      }
      if (name === "pre") {
        codeLines(element, add);
        continue;
      }
      if ((name === "td" || name === "dd") && !text(element).trim() && !hasPicture(element)) {
        add(`An empty ${name === "td" ? "table cell" : "description"}.`, "Say what it is, or leave the row out.");
      }
      if (BLOCKS.includes(name)) {
        const own = (child: ElementNode) => child !== element && NESTED.includes(child.name);
        const count = words(text(element, own));
        const labels = outermost(element, (child) => isLabel(child) || own(child)).filter(isLabel).length;
        if (!lookedUp) underHeading += count;
        const opening = `"${text(element, own).trim().split(/\s+/).slice(0, 6).join(" ")}…"`;
        if (count > BLOCK_WORDS) {
          add(
            `${opening} has ${count} words. The limit is ${BLOCK_WORDS}.`,
            "Keep one point in it. What's left is steps, rows, or a Topic for the exception.",
          );
        }
        if (labels > BLOCK_LABELS) {
          add(
            `${opening} names ${labels} of the app's labels. The limit is ${BLOCK_LABELS}.`,
            "Several settings are Options, several actions are steps.",
          );
        }
      }
      visit(element, lookedUp || LOOKED_UP.includes(name));
    }
  };
  visit(main, false);
  closeHeading();
  return findings;
}

function codeLines(pre: ElementNode, add: (problem: string, advice: string) => void) {
  if (UNLIMITED_CODE.includes(pre.attributes["data-language"] ?? "plaintext")) return;
  const long = [...elements(pre)]
    .filter((element) => hasClass(element, "line"))
    .map((line) => decoded(text(line)))
    .filter((line) => line.length > CODE_LINE_CHARACTERS);
  for (const line of long) {
    add(`A line of code has ${line.length} characters: ${line.trim().slice(0, 40)}…`, `Wrap it at ${CODE_LINE_CHARACTERS}, or it scrolls sideways.`);
  }
}

/** A character written as a reference, such as &#39;, takes one column. */
function decoded(line: string): string {
  return line.replace(/&#?\w+;/g, "x");
}

function hasPicture(element: ElementNode): boolean {
  return [...elements(element)].some((child) => ["img", "svg", "video"].includes(child.name));
}
