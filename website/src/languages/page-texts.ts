/**
 * The texts of a built page: what a translator is given, and how what they write goes back into the page. A page is
 * written once, in English. A text is a whole paragraph, heading, list item or label, since a sentence can't be
 * translated in pieces; the elements inside it stand as bare tags, such as `Select <strong>Restore</strong>.`, so a
 * changed link or style leaves the translation valid. A tag that repeats is numbered: `<a>one</a>, <a2>two</a2>`.
 *
 * A translation is found by its English text. Once that changes there is none, and the page shows the English, marked as
 * such for screen readers.
 */
import { COMMENT_NODE, DOCTYPE_NODE, ELEMENT_NODE, type ElementNode, type Node, parse, TEXT_NODE } from "ultrahtml";

export type Translate = (english: string) => string | undefined;

/** Elements that are part of a sentence. */
const INLINE = new Set("a abbr b br code em i img kbd small span strong sub sup svg time".split(" "));
/** Elements without anything to translate in them. */
const WITHOUT_TEXT = new Set("code pre script style svg".split(" "));
const ATTRIBUTES = new Set(["alt", "aria-label", "data-caption", "data-label", "data-section", "placeholder", "title"]);
/** Marks an attribute that holds a text for the page's script, where a name in braces is filled in, such as `{query}`. */
const SCRIPT_TEXT = "data-text";
/** The parts of a page's title, which are texts of their own. */
const TITLE_SEPARATOR = " · ";
/** The same in every language. */
const NAMES = new Set(["Android", "GitHub", "Katari", "Katari FOSS", "Linux", "Pon"]);

/** The texts of a page in page order, each once. */
export function pageTexts(html: string): string[] {
  const texts = new Set<string>();
  translatePage(html, (english) => {
    texts.add(english);
    return undefined;
  });
  return [...texts];
}

/** `html` with its texts translated, and otherwise as it was. `addressOf` gives a link within the site its address. */
export function translatePage(html: string, translate: Translate, addressOf = (address: string) => address): string {
  const tryTranslate: Translate = (english) => (isText(english) ? translate(english) : undefined);

  const openingTag = (element: ElementNode): string => {
    const tag = html.slice(element.loc[0].start, element.loc[0].end);
    if (staysEnglish(element)) return tag;
    const replace = (name: string, change: (value: string) => string | undefined) => {
      const value = element.attributes[name];
      const changed = value && change(decode(value));
      return (current: string) => (changed ? current.replace(`${name}="${value}"`, () => `${name}="${encodeAttribute(changed)}"`) : current);
    };
    const names = Object.keys(element.attributes).filter((name) => ATTRIBUTES.has(name) || name.startsWith(SCRIPT_TEXT));
    const edits = names.map((name) => replace(name, (value) => tryTranslate(collapse(value))));
    if (isSummary(element)) edits.push(replace("content", (value) => translateTitle(value)));
    if (element.name === "a" && element.attributes.hreflang === undefined) {
      edits.push(replace("href", (value) => (/^\/(?!\/)/.test(value) ? addressOf(value) : undefined)));
    }
    return edits.reduce((current, edit) => edit(current), tag);
  };

  const translateTitle = (title: string): string =>
    title
      .split(TITLE_SEPARATOR)
      .map((part) => tryTranslate(part) ?? part)
      .join(TITLE_SEPARATOR);

  /** In a sentence, whose elements are translated with it, only their attributes are left to translate. */
  const render = (node: Node, inSentence = false): string => {
    if (node.type === TEXT_NODE) return node.value;
    if (node.type === COMMENT_NODE) return `<!--${node.value}-->`;
    if (node.type === DOCTYPE_NODE) return `<!${node.value}>`;
    if (node.type !== ELEMENT_NODE) return "";
    const [opening, closing] = node.loc;
    if (closing === opening) return openingTag(node);
    if (staysEnglish(node) || WITHOUT_TEXT.has(node.name)) {
      return openingTag(node) + html.slice(opening.end, closing.end);
    }
    const end = html.slice(closing.start, closing.end);
    const children = node.children as Node[];
    const renderAll = (nodes: Node[], inSentence: boolean) => nodes.map((child) => render(child, inSentence)).join("");
    if (node.name === "title") return openingTag(node) + encode(translateTitle(decode(renderAll(children, true)))) + end;
    if (inSentence) return openingTag(node) + renderAll(children, true) + end;
    const runs = runsOf(children);
    const [only] = runs;
    if (runs.length === 1 && isSentence(only!)) {
      const translated = renderSentence(only!);
      return translated === undefined
        ? openingTag(node).replace(/^<\w+/, '$& lang="en"') + renderAll(children, true) + end
        : openingTag(node) + translated + end;
    }
    const renderRun = (run: Node[]) =>
      isSentence(run) ? (renderSentence(run) ?? `<span lang="en">${renderAll(run, true)}</span>`) : renderAll(run, false);
    return openingTag(node) + runs.map(renderRun).join("") + end;
  };

  /** Undefined for a text without a translation. What isn't a text, such as a lone letter, stays as it is. */
  const renderSentence = (nodes: Node[]): string | undefined => {
    const renderAll = (nodes: Node[]) => nodes.map((node) => render(node, true)).join("");
    const { english, parts, before, after } = sentence(nodes);
    if (!isText(english)) return renderAll(nodes);
    const translation = translate(english);
    return translation === undefined ? undefined : renderAll(before) + fill(translation, parts) + renderAll(after);
  };

  /** Puts the page's own elements in the place of a translation's bare tags. */
  const fill = (translation: string, parts: Map<string, ElementNode>): string =>
    translation
      .split(TAG)
      .map((piece, index) => {
        if (index % 2 === 0) return encode(decode(piece));
        const [, end, name, whole] = /^<(\/?)(\w+)(\/?)>$/.exec(piece)!;
        const element = parts.get(name!);
        if (!element) throw new Error(`"${translation}" has ${piece}, which its English text hasn't`);
        if (whole) return render(element, true);
        const [, closing] = element.loc;
        return end ? html.slice(closing.start, closing.end) : openingTag(element);
      })
      .join("");

  return (parse(html).children as Node[]).map((node) => render(node)).join("");
}

const TAG = /(<\/?\w+\/?>)/;

/** The bare tags of a text in alphabetical order, which its translation has to have too. */
export function tagsOf(text: string): string {
  return (text.match(/<\/?\w+\/?>/g) ?? []).sort().join(" ");
}

function isText(english: string): boolean {
  return /\p{L}{2}/u.test(english.replace(/<[^>]+>/g, " ")) && !NAMES.has(english);
}

/** Text in another language, and what isn't language at all, such as a version, which `translate="no"` marks. */
function staysEnglish(element: ElementNode): boolean {
  return element.attributes.translate === "no" || (element.name !== "html" && element.attributes.lang !== undefined);
}

/** What a link to the page shows of it elsewhere, such as in a search engine. */
function isSummary({ name, attributes }: ElementNode): boolean {
  return name === "meta" && ["description", "og:title", "og:description"].includes(attributes.name ?? attributes.property ?? "");
}

/** The nodes that follow each other in one line of text, and the blocks between them, such as a snippet in a step. */
function runsOf(nodes: Node[]): Node[][] {
  const runs: Node[][] = [];
  let inline = false;
  for (const node of nodes) {
    const isInline = node.type !== ELEMENT_NODE || INLINE.has(node.name);
    if (isInline && inline) runs.at(-1)!.push(node);
    else runs.push([node]);
    inline = isInline;
  }
  return runs;
}

/** Whether there are words beside the elements, all of which belong to the same sentence. */
function isSentence(run: Node[]): boolean {
  return run.some((node) => node.type === TEXT_NODE && /\p{L}/u.test(decode(node.value)));
}

interface Sentence {
  english: string;
  /** The elements in it, by their bare tags. */
  parts: Map<string, ElementNode>;
  /** The spaces and icons around it. */
  before: Node[];
  after: Node[];
}

function sentence(nodes: Node[]): Sentence {
  const children = nodes.flatMap(apartFromSpaces);
  const first = children.findIndex(saysSomething);
  const end = children.findLastIndex(saysSomething) + 1;
  const parts = new Map<string, ElementNode>();
  const name = (part: ElementNode): string => {
    for (let count = 1; ; count++) {
      const candidate = count === 1 ? part.name : `${part.name}${count}`;
      if (parts.has(candidate)) continue;
      parts.set(candidate, part);
      return candidate;
    }
  };
  const write = (node: Node): string => {
    if (node.type === TEXT_NODE) return encode(decode(node.value));
    if (node.type !== ELEMENT_NODE) return "";
    const tag = name(node);
    const inside = staysEnglish(node) || node.name === "svg" ? "" : (node.children as Node[]).map(write).join("");
    return inside ? `<${tag}>${inside}</${tag}>` : `<${tag}/>`;
  };
  const english = collapse(children.slice(first, end).map(write).join(""));
  return { english, parts, before: children.slice(0, first), after: children.slice(end) };
}

/** A text with the spaces at its ends as nodes of their own, so that they stay in the page. */
function apartFromSpaces(node: Node): Node[] {
  if (node.type !== TEXT_NODE) return [node];
  const [, before, words, after] = /^(\s*)([\s\S]*?)(\s*)$/.exec(node.value)!;
  return [before!, words!, after!].filter(Boolean).map((value) => ({ ...node, value }));
}

function saysSomething(node: Node): boolean {
  if (node.type === TEXT_NODE) return node.value.trim() !== "";
  if (node.type !== ELEMENT_NODE) return false;
  return staysEnglish(node) || (node.name !== "svg" && (node.children as Node[]).some(saysSomething));
}

/** Spaces and line ends as a browser shows them; a no-break space stays. */
function collapse(text: string): string {
  return text.replace(/[ \t\r\n]+/g, " ").trim();
}

const REFERENCES: Record<string, string> = { amp: "&", lt: "<", gt: ">", quot: '"', apos: "'", nbsp: "\u00a0" };

export function decode(text: string): string {
  return text.replace(/&(?:#(\d+)|#x([\da-f]+)|(\w+));/gi, (reference, decimal, hexadecimal, name) => {
    if (decimal) return String.fromCodePoint(Number(decimal));
    if (hexadecimal) return String.fromCodePoint(parseInt(hexadecimal, 16));
    return REFERENCES[name] ?? reference;
  });
}

/** Only what HTML would read as a tag or a reference, so that a translator sees "Read & watch" as it is. */
function encode(text: string): string {
  return text.replace(/&(?=#?\w+;)/g, "&amp;").replace(/</g, "&lt;");
}

function encodeAttribute(text: string): string {
  return text.replace(/&/g, "&amp;").replace(/"/g, "&quot;");
}
