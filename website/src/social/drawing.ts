/**
 * Draws the pictures other sites show of Katari: satori lays out plain element objects and resvg rasterizes them.
 */
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { Resvg } from "@resvg/resvg-js";
import satori from "satori";
import decompress from "woff2-encoder/decompress";
import display from "@fontsource/murecho/files/murecho-latin-800-normal.woff2?inline";

export interface Element {
  type: string;
  props: Record<string, unknown> & { style?: Record<string, unknown> };
}

export const element = (type: string, style: Record<string, unknown>, children?: unknown, extra: object = {}): Element => ({
  type,
  props: { style, children, ...extra },
});

/**
 * A capture as a data URL. Read from disk rather than imported: importing a capture marks its full-size original as
 * used, and the build would then ship it beside the resized copies the pages show. The build runs from the site's root.
 */
export const capturePath = (name: string) => resolve("src/captures", name);
export const capture = (name: string) => `data:image/png;base64,${readFileSync(capturePath(name)).toString("base64")}`;

export async function drawPng(
  picture: Element,
  { width, height, scale = 1 }: { width: number; height: number; /** Pixels drawn for each unit of the layout. */ scale?: number },
): Promise<Uint8Array<ArrayBuffer>> {
  // satori can't read WOFF2, the only format Fontsource ships.
  const font = await decompress(Buffer.from(display.split(",")[1]!, "base64"));
  const svg = await satori(picture as unknown as Parameters<typeof satori>[0], {
    width,
    height,
    fonts: [{ name: "Murecho", data: Buffer.from(font), weight: 800, style: "normal" }],
  });
  return new Uint8Array(new Resvg(svg, { fitTo: { mode: "zoom", value: scale } }).render().asPng());
}
