import { ELEMENT_NODE, type ElementNode, type Node, TEXT_NODE } from "ultrahtml";

export function isElement(node: Node): node is ElementNode {
  return node.type === ELEMENT_NODE;
}

/** The elements under `node` that pass, in page order, without looking inside one that passes. */
export function outermost(node: Node, passes: (element: ElementNode) => boolean): ElementNode[] {
  const children: Node[] = "children" in node ? node.children : [];
  return children.filter(isElement).flatMap((child) => (passes(child) ? [child] : outermost(child, passes)));
}

/** Every element under `node`, in page order. An inline drawing counts as one: its ids only tie its own parts together. */
export function* elements(node: Node): Generator<ElementNode> {
  for (const child of ("children" in node ? node.children : []) as Node[]) {
    if (!isElement(child)) continue;
    yield child;
    if (child.name !== "svg") yield* elements(child);
  }
}

export function hasClass(element: ElementNode, name: string): boolean {
  return (element.attributes.class ?? "").split(/\s+/).includes(name);
}

/** The text of `node`, leaving out the elements `skip` names. */
export function text(node: Node, skip: (element: ElementNode) => boolean = () => false): string {
  if (node.type === TEXT_NODE) return node.value;
  if (isElement(node) && skip(node)) return " ";
  return "children" in node ? (node.children as Node[]).map((child) => text(child, skip)).join("") : "";
}

export function words(content: string): number {
  return content.match(/[\p{L}\p{N}][^\s]*/gu)?.length ?? 0;
}
