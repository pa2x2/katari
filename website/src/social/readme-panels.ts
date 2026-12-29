/**
 * The picture at the top of the repository's README: the library and one panel for each kind of story, framed like the
 * home page's spread. Everything between the panels is transparent, so it sits on GitHub's own page, and the README
 * picks the version for the reader's theme.
 */
import { capture, drawPng, element } from "./drawing.ts";

/** The width GitHub gives a README on a wide window, drawn twice as fine for sharp screens. */
const WIDTH = 838;
const HEIGHT = 636;
const SCALE = 2;
const GAP = 9;
const FRAME = 3;

/** --line, --bg and --text-strong of the site's two themes. */
const themes = {
  light: { line: "#000", paper: "#f5f5f2", ink: "#000" },
  dark: { line: "#63759b", paper: "#18253f", ink: "#f6f8fb" },
};

export type ReadmeTheme = keyof typeof themes;
export const readmeThemes = Object.keys(themes) as ReadmeTheme[];

interface Panel {
  caption: string;
  side: "left" | "right";
  file: string;
  /** The capture's own width and height. */
  size: [width: number, height: number];
  /** The rows of the capture the panel shows, in its own pixels. Below the last one the panel stays `ground`. */
  rows: [from: number, to: number];
  ground: string;
  box: { left: number; top: number; width: number; height: number };
}

const TOP = 356;
const BOTTOM = HEIGHT - TOP - GAP;
const COMIC = 262;
const BOOK = 227;

const panels: Panel[] = [
  {
    caption: "One library",
    side: "right",
    file: "sync-desktop.png",
    size: [1920, 1200],
    rows: [0, 1200],
    ground: "#05080f",
    box: { left: 0, top: 0, width: WIDTH - GAP - COMIC, height: TOP },
  },
  {
    caption: "Comics",
    side: "left",
    file: "comic-reader.png",
    size: [1080, 2424],
    // The page without the reader's black bars.
    rows: [470, 1959],
    ground: "#fff",
    box: { left: WIDTH - COMIC, top: 0, width: COMIC, height: TOP },
  },
  {
    caption: "Books",
    side: "left",
    file: "book-paper.png",
    size: [1080, 2424],
    // Whole lines only, ending early enough that the caption stands on bare paper.
    rows: [490, 1505],
    ground: "#f5eedc",
    box: { left: 0, top: TOP + GAP, width: BOOK, height: BOTTOM },
  },
  {
    caption: "Video",
    side: "right",
    file: "player.png",
    size: [2424, 1080],
    rows: [0, 1080],
    ground: "#05080f",
    box: { left: BOOK + GAP, top: TOP + GAP, width: WIDTH - BOOK - GAP, height: BOTTOM },
  },
];

function panel({ caption, side, file, size: [captureWidth, captureHeight], rows: [from, to], ground, box }: Panel, theme: ReadmeTheme) {
  const { line, paper, ink } = themes[theme];
  const width = box.width - 2 * FRAME;
  const zoom = width / captureWidth;
  return element("div", { display: "flex", position: "absolute", boxSizing: "border-box", overflow: "hidden", background: ground, border: `${FRAME}px solid ${line}`, ...box }, [
    element(
      "div",
      { display: "flex", position: "absolute", left: 0, top: 0, overflow: "hidden", width, height: (to - from) * zoom },
      element("img", { position: "absolute", left: 0, top: -from * zoom, width, height: captureHeight * zoom }, undefined, { src: capture(file) }),
    ),
    element(
      "div",
      { position: "absolute", bottom: 8, [side]: 8, padding: "5px 9px 6px", background: paper, border: `2px solid ${line}`, color: ink, fontSize: 15, lineHeight: 1.1 },
      caption,
    ),
  ]);
}

export function renderReadmePanels(theme: ReadmeTheme): Promise<Uint8Array<ArrayBuffer>> {
  const spread = element(
    "div",
    { display: "flex", position: "relative", width: WIDTH, height: HEIGHT },
    panels.map((each) => panel(each, theme)),
  );
  return drawPng(spread, { width: WIDTH, height: HEIGHT, scale: SCALE });
}
