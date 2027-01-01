import { existsSync, readdirSync, readFileSync } from "node:fs";
import { resolve } from "node:path";
import { decode } from "./text-markup.ts";

/** The build runs in website/, beside the app's texts. */
const sources = resolve("../core/i18n/src");

/** Every text of the app in English, with what the app shows for it in `tag`: several where English says two things alike. */
export function appLabels(tag: string): Map<string, Set<string>> {
  const english = appTexts("base");
  const translated = appTexts(tag.replace("-", "-r"));
  const labels = new Map<string, Set<string>>();
  for (const [key, label] of english) {
    labels.set(label, (labels.get(label) ?? new Set()).add(translated.get(key) ?? label));
  }
  return labels;
}

function appTexts(folder: string): Map<string, string> {
  const files = readdirSync(sources)
    .map((source) => resolve(sources, source, "moko-resources", folder, "strings.xml"))
    .filter((file) => existsSync(file));
  return new Map(
    files.flatMap((file) =>
      [...readFileSync(file, "utf8").matchAll(/<string name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)].map(
        ([, name, text]) => [`${file.split("/").at(-4)}/${name}`, decode(text!).replace(/\\(['"])/g, "$1")] as const,
      ),
    ),
  );
}
