/**
 * The picture the image enhancement scenes compare before and after upscaling: two witches from a page of
 * Pepper&Carrot's episode 6, which the showcase credits with the rest of the comic. The panel is taken at the page's
 * own size, small enough that the phone shows it enlarged, where upscaling shows.
 */
import { join } from "node:path";
import sharp from "sharp";

export const COMPARE_PICTURE_NAME = "pepper-carrot-witches.png";

const PAGE = "files/pepper-carrot-en/6/004.jpg";
const PANEL = { left: 40, top: 0, width: 560, height: 724 };

/** Writes the picture to [file], from the content server's folder [served]. */
export async function writeComparePicture(served: string, file: string): Promise<void> {
  await sharp(join(served, PAGE)).extract(PANEL).png().toFile(file);
}
