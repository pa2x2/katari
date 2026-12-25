/**
 * Where a guide page stops being readable at a glance. They are set well above what a good page needs, so passing one
 * means the text has the wrong shape, not that it is a few words too long.
 */

/** In one paragraph, list item, option or member. */
export const BLOCK_WORDS = 60;

/** Names of the app's buttons, settings and screens in one paragraph, list item, option or member. */
export const BLOCK_LABELS = 4;

/** Of running text and lists under one heading. Tables, options, members and code don't count: they are looked up, not read through. */
export const HEADING_WORDS = 250;

/** What fits the text column at its widest without scrolling sideways. */
export const CODE_LINE_CHARACTERS = 84;

/** Commands keep their line breaks where the shell needs them, and are copied rather than read. */
export const UNLIMITED_CODE = ["shell", "json", "plaintext"];

/** Pages whose text is rendered from a file with rules of its own. */
export const PAGES_WRITTEN_ELSEWHERE = ["developers/sdk-changelog/"];
