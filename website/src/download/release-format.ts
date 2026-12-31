/** How the site writes a release's files and date, the same for both apps. `language` is the page's. */

/** One file of a release, as GitHub lists it. */
export interface ReleaseFile {
  url: string;
  bytes: number;
}

// Sized the way the GitHub release page the buttons link to sizes it: binary megabytes to three significant digits,
// so 81,700,586 bytes read 77.9 MB in both places rather than 82 MB here.
export function megabytes(file: ReleaseFile, language = "en"): string {
  const format = new Intl.NumberFormat(language, { style: "unit", unit: "megabyte", maximumSignificantDigits: 3 });
  return format.format(file.bytes / 1024 ** 2);
}

export function releaseDate(date: Date, language = "en"): string {
  return date.toLocaleDateString(language, { month: "short", day: "numeric", year: "numeric", timeZone: "UTC" });
}
