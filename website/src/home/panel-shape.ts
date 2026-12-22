import type { ImageMetadata } from "astro";
import { aspectOf } from "../media/aspect.ts";
import type { CaptureImage } from "../media/planned-captures.ts";
import type { Shot } from "./chapters.ts";

/**
 * A window's width over its height with the title bar the site draws above it, a little narrower than it comes out, so
 * that the panel trims the window's sides rather than its first or last row.
 */
const TITLED_WINDOW = 1.42;

export const deviceOf = (shot: Shot) => (shot.kind === "still" ? (shot.device ?? "phone") : "phone");

export const pictureOf = (shot: Shot): CaptureImage | ImageMetadata =>
  shot.kind === "still" ? shot.image : shot.kind === "compare" ? shot.after : shot.poster;

/** The share of the capture's height above the part its panel keeps, and the share that part takes. */
export function keptPart(shot: Shot): { above: number; height: number } {
  const [from, to] = shot.keep ?? [0, 100];
  return { above: from / 100, height: (to - from) / 100 };
}

/** A panel's width over its height, which follows from the part of the capture it keeps. */
export function panelAspect(shot: Shot): number {
  const device = deviceOf(shot);
  return device === "window" ? TITLED_WINDOW : aspectOf(pictureOf(shot), device) / keptPart(shot).height;
}
