/**
 * The extension store that lists the showcase extension, which the extension list's scene adds. The app marks an
 * installed extension no store lists as getting no updates, which none of the extensions people have should show.
 */
import { readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import type { Catalog } from "../../content/catalog.ts";
import { CONTENT_SERVER } from "../../content/content-server.ts";
import { sourceId } from "../../seed/source-id.ts";
import { run } from "../run-command.ts";
import { buildTool } from "./build-tools.ts";

// The scene that adds the store names both (tools/showcase/capture, BrowseScenes).
const INDEX = "extension-store.json";
const NAME = "Showcase extensions";

/**
 * Writes the store's index into the content server's folder [served]. It gives the key [extensionApk] is signed with,
 * by which the app matches an extension to its store, and which differs between the machines that build it.
 */
export function writeExtensionStore(served: string, extensionApk: string): void {
  const catalog: Catalog = JSON.parse(readFileSync(join(served, "catalog.json"), "utf8"));
  const certificates = run(buildTool("apksigner"), ["verify", "--print-certs", extensionApk]);
  const signingKey = certificates.match(/certificate SHA-256 digest: ([0-9a-f]{64})/)?.[1];
  const badging = run(buildTool("aapt2"), ["dump", "badging", extensionApk]);
  const [, packageName, versionCode, versionName] =
    badging.match(/^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'/) ?? [];
  if (signingKey === undefined || versionName === undefined) throw new Error(`${extensionApk} is not a signed APK`);
  const index = {
    name: NAME,
    badgeLabel: NAME,
    signingKey,
    contact: { website: CONTENT_SERVER, discord: null },
    iconUrl: null,
    extensionList: {
      extensions: [
        {
          name: "Showcase",
          packageName,
          // Read only to install the extension, which the pipeline does itself.
          resources: { apkUrl: `${CONTENT_SERVER}/extension.apk`, iconUrl: `${CONTENT_SERVER}/extension.png` },
          extensionLib: versionName.split(".").slice(0, 2).join("."),
          versionCode: Number(versionCode),
          versionName,
          contentWarning: "SAFE",
          sources: catalog.sources.map((source) => ({
            // As text, since the ids are past what a JavaScript number holds exactly.
            id: String(sourceId(source.name, source.language)),
            name: source.name,
            language: source.language,
          })),
        },
      ],
    },
    extensionListUrl: null,
  };
  writeFileSync(join(served, INDEX), `${JSON.stringify(index, null, 2)}\n`);
}
