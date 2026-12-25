import type { ElementNode } from "ultrahtml";
import { movedSections } from "../src/site/moved/moved-sections.ts";
import type { Finding } from "./text-rules.ts";

/** A built page: its path on the site, such as `docs/profiles/`, and its elements, without what is inside a drawing. */
export interface BuiltPage {
  path: string;
  elements: ElementNode[];
}

/** Links within the site that lead nowhere, ids used twice, and pictures without a description. */
export function addressFindings(pages: BuiltPage[], files: Set<string>): Finding[] {
  const ids = new Map(pages.map((page) => [page.path, page.elements.map((element) => element.attributes.id).filter(Boolean)]));
  const target = (address: string, from: string): string | undefined => {
    const [, page, id] = /^\/?([^?#]*)(?:\?[^#]*)?(?:#(.*))?$/.exec(address)!;
    const path = address.startsWith("#") ? from : page!;
    if (files.has(path)) return undefined;
    if (!ids.has(path)) return "leads to no page";
    if (id && movedSections[path]?.[id]) return `leads to a section that moved to /${movedSections[path][id]}`;
    if (id && !ids.get(path)!.includes(decodeURIComponent(id))) return "leads to no section of its page";
    return undefined;
  };

  const findings = pages.flatMap((page) => {
    const own = ids.get(page.path)!;
    const repeated = [...new Set(own.filter((id, index) => own.indexOf(id) !== index))];
    const links = new Set(
      page.elements
        .filter((element) => element.name === "a")
        .map((element) => element.attributes.href ?? "")
        .filter((href) => /^(\/(?!\/)|#.)/.test(href)),
    );
    return [
      ...repeated.map((id) => ({
        place: page.path,
        problem: `Two elements have the id "${id}".`,
        advice: "A link to it opens the first one. Rename the one no published link uses.",
      })),
      ...[...links].flatMap((href) => {
        const problem = target(href, page.path);
        return problem ? [{ place: page.path, problem: `The link ${href} ${problem}.`, advice: "Point it at where the answer is now." }] : [];
      }),
      ...page.elements
        .filter((element) => element.name === "img" && element.attributes.alt === undefined)
        .map((element) => ({
          place: page.path,
          problem: `The picture ${element.attributes.src} has no alt text.`,
          advice: "Say what it shows, or give it an empty alt if it only decorates.",
        })),
    ];
  });

  const moved = Object.entries(movedSections).flatMap(([path, sections]) =>
    Object.entries(sections).flatMap(([id, to]) => {
      const problem = ids.get(path)?.includes(id) ? "is still on its old page" : target(to, "");
      return problem
        ? [{ place: `${path}#${id}`, problem: `The moved section's new address, ${to}, ${problem}.`, advice: "Correct src/site/moved/moved-sections.ts." }]
        : [];
    }),
  );
  return [...findings, ...moved];
}
