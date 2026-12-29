/**
 * The 1200×630 picture chat apps and social sites show for a link to the site: the tagline beside the home page's
 * shots, with Pon greeting beside the name, drawn by satori from plain element objects and rasterized by resvg.
 */
import { existsSync } from "node:fs";
import { offeredPlatforms } from "../download/desktop-release.ts";
import pon from "../../../assets/mascot/head/hello.svg?raw";
import logo from "../site/katari.svg?raw";
import { capture, capturePath, drawPng, element } from "./drawing.ts";

const WIDTH = 1200;
const HEIGHT = 630;
/** The site's dark theme: the app icon's indigo field as the ground, its cream kana as the ink that frames each shot. */
const FIELD = "#18253f";
const INK = "#f4f1e8";
const INK_WIDTH = 4;

const svgSource = (svg: string) => `data:image/svg+xml;base64,${Buffer.from(svg).toString("base64")}`;

const phone = (src: string, width: number, style: Record<string, unknown>) =>
  element(
    "div",
    { display: "flex", position: "absolute", background: "#05080f", border: `${INK_WIDTH}px solid ${INK}`, ...style },
    element("img", { width, height: (width * 2424) / 1080 }, undefined, { src }),
  );

// The window controls Shot.astro draws in a desktop window's title bar.
const controls = svgSource(
  '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 54 12" fill="none" stroke="#f4f1e8" stroke-width="1.4"><path d="M1 6.5h9M22.5 2.5h7v7h-7zM43 2.5l7 7m0-7-7 7"/></svg>',
);

const desktopWindow = (src: string, width: number, style: Record<string, unknown>) =>
  element(
    "div",
    {
      display: "flex",
      flexDirection: "column",
      position: "absolute",
      background: FIELD,
      border: `${INK_WIDTH}px solid ${INK}`,
      ...style,
    },
    [
      element("div", { display: "flex", position: "relative", alignItems: "center", justifyContent: "center", height: 30, borderBottom: `${INK_WIDTH}px solid ${INK}`, fontSize: 15 }, [
        "Katari",
        element("img", { position: "absolute", right: 12, width: 45, height: 10 }, undefined, { src: controls }),
      ]),
      element("img", { width, height: (width * 10) / 16 }, undefined, { src }),
    ],
  );

/**
 * The hero's shots: the Linux window behind the comic and book phones once its capture exists, and until then the
 * library on a phone between them, so the card never shows a frame still waiting for its capture.
 */
const shots = () =>
  existsSync(capturePath("sync-desktop.png"))
    ? [
        desktopWindow(capture("sync-desktop.png"), 470, { left: 695, top: 60 }),
        phone(capture("translation-after.png"), 165, { left: 712, top: 232, transform: "rotate(-8deg)" }),
        phone(capture("book-paper.png"), 165, { left: 1000, top: 232, transform: "rotate(8deg)" }),
      ]
    : [
        phone(capture("translation-after.png"), 200, { left: 700, top: 150, transform: "rotate(-8deg)" }),
        phone(capture("book-paper.png"), 200, { left: 975, top: 150, transform: "rotate(8deg)" }),
        phone(capture("library.png"), 230, { left: 825, top: 80 }),
      ];

export async function renderPreviewCard(): Promise<Uint8Array<ArrayBuffer>> {
  const platforms = new Intl.ListFormat("en", { type: "conjunction" }).format(await offeredPlatforms());
  const card = element(
    "div",
    {
      display: "flex",
      width: WIDTH,
      height: HEIGHT,
      background: FIELD,
      color: INK,
      position: "relative",
      overflow: "hidden",
    },
    [
      element("div", { display: "flex", flexDirection: "column", justifyContent: "center", padding: "0 0 0 64px", width: 640 }, [
        element("div", { display: "flex", alignItems: "center", marginBottom: 44, fontSize: 40 }, [
          element("img", { width: 76, height: 76, marginRight: 22 }, undefined, { src: svgSource(logo) }),
          "Katari",
          // The head's viewBox is 164 by 152.
          element("img", { width: 108, height: 100, marginLeft: 18 }, undefined, { src: svgSource(pon) }),
        ]),
        element("div", { fontSize: 54, lineHeight: 1.1 }, "Every kind of story."),
        element("div", { fontSize: 54, lineHeight: 1.1 }, "One library."),
        element("div", { fontSize: 20, marginTop: 30, color: "#d8895f" }, `Comics, books, and video for ${platforms}`),
      ]),
      ...shots(),
    ],
  );
  return drawPng(card, { width: WIDTH, height: HEIGHT });
}
