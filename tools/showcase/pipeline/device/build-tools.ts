import { readdirSync } from "node:fs";
import { join } from "node:path";

/** Android's build tool [name], such as apksigner, of the newest build tools in the Android SDK. */
export function buildTool(name: string): string {
  const sdk = process.env.ANDROID_HOME ?? process.env.ANDROID_SDK_ROOT;
  if (sdk === undefined) throw new Error(`${name} needs ANDROID_HOME set to the Android SDK`);
  const newest = readdirSync(join(sdk, "build-tools"))
    .toSorted((a, b) => a.localeCompare(b, "en", { numeric: true }))
    .at(-1);
  if (newest === undefined) throw new Error(`${sdk} has no build tools, which ${name} is one of`);
  return join(sdk, "build-tools", newest, name);
}
