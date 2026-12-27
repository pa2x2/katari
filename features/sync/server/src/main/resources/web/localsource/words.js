// What the page calls things. A book's file is a whole book of its own, as volumes are.
const WORDS = {
  MANGA: {
    chapter: "chapter",
    single: "A single title, such as a one-shot",
    sorted: "Sorted into chapters and volumes",
    none: "None of these files is a chapter Katari can open.",
  },
  BOOK: {
    chapter: "book",
    single: "A single title, in one file",
    sorted: "Sorted into books and volumes",
    none: "None of these files is a book Katari can open.",
  },
  ANIME: {
    chapter: "episode",
    single: "A single title, such as a film",
    sorted: "Sorted into episodes, seasons, subtitles and audio",
    none: "None of these files is an episode Katari can play.",
  },
};
const ANY = { ...WORDS.MANGA, sorted: "Sorted into chapters or episodes, with their parts" };

export const wordsFor = (type) => WORDS[type] ?? ANY;

export const capitalized = (text) => text.charAt(0).toUpperCase() + text.slice(1);

export const plural = (count, unit) => `${count} ${unit}${count === 1 ? "" : "s"}`;

const SIZE_UNITS = ["B", "kB", "MB", "GB", "TB"];

/** A size as the server's pages write it. */
export function sizeText(bytes) {
  let value = bytes;
  let unit = 0;
  while (value >= 1000 && unit < SIZE_UNITS.length - 1) {
    value /= 1000;
    unit++;
  }
  return `${unit > 0 && value < 10 ? value.toFixed(1) : Math.floor(value)} ${SIZE_UNITS[unit]}`;
}

/** "255 of 412 MB", or with both units where they differ. */
export function sizeOfText(part, whole) {
  const all = sizeText(whole);
  const [amount, unit] = sizeText(part).split(" ");
  return `${all.endsWith(` ${unit}`) ? amount : `${amount} ${unit}`} of ${all}`;
}

const DAY = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric" });

/** The day a chapter came out: the one it names, or else when its file was last changed. */
export function dateText(chapter, file) {
  if (chapter.date) return DAY.format(new Date(`${chapter.date}T00:00`));
  return file?.modifiedAt ? DAY.format(new Date(file.modifiedAt)) : "";
}

/** "2 subtitles", "1 audio": the tracks of an episode, each kind that it has any of. */
export function trackTexts(chapter) {
  const { subtitles = [], audio = [] } = chapter;
  return [subtitles.length > 0 && plural(subtitles.length, "subtitle"), audio.length > 0 && `${audio.length} audio`]
    .filter(Boolean);
}
