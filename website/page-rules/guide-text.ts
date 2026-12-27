import type { ElementNode, Node } from "ultrahtml";
import { outermost, text } from "./html.ts";

/** An element of a guide page's article. Code and headings come whole, and the others are followed by what is in them. */
export interface TextPart {
  element: ElementNode;
  /** The id of the heading it is under, which for a heading is its own. Empty above the first one that has an id. */
  heading: string;
  /** In a table, an SDK reference or a picture, which are looked up rather than read through. */
  lookedUp: boolean;
}

export const HEADINGS = ["h1", "h2", "h3"];
export const BLOCKS = ["p", "li", "dd"];
/** Blocks and whatever else stands apart from a block's own sentences. */
const NESTED = [...BLOCKS, "ul", "ol", "dl", "table", "pre", "figure", "details"];
const LOOKED_UP = ["dl", "table", "pre", "figure"];
/** The page's frame, and lists of links made from the contents. */
const OUTSIDE_TEXT = ["nav", "footer", "script", "style"];

export function* textParts(main: ElementNode): Generator<TextPart> {
  let heading = "";
  function* visit(node: Node, lookedUp: boolean): Generator<TextPart> {
    for (const element of outermost(node, () => true)) {
      const { name } = element;
      if (OUTSIDE_TEXT.includes(name)) continue;
      const isHeading = HEADINGS.includes(name);
      if (isHeading) heading = element.attributes.id ?? heading;
      yield { element, heading, lookedUp };
      if (!isHeading && name !== "pre") yield* visit(element, lookedUp || LOOKED_UP.includes(name));
    }
  }
  yield* visit(main, false);
}

/** Whether `child` stands apart from the sentences of `block`, which it is in. */
export function standsApart(child: ElementNode, block: ElementNode): boolean {
  return child !== block && NESTED.includes(child.name);
}

/** The text of `block` without that of the blocks in it, which come as parts of their own. */
export function ownText(block: ElementNode): string {
  return text(block, (child) => standsApart(child, block));
}
