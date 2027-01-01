/**
 * Fails when a translation in src/translations calls something in the app otherwise than the app does, or has other tags
 * than its English. The build finds the same, but takes minutes; Gradle's `checkWebsiteTranslations` runs this for whoever
 * rewords the app. It imports nothing that needs `npm ci`.
 */
import { translationFindings } from "../page-rules/translation-rules.ts";
import { siteLanguages } from "../src/languages/site-languages.ts";

const findings = siteLanguages.flatMap(translationFindings);
for (const { place, problem, advice } of findings) console.error(`website/src/translations/${place}\n  ${problem}\n  ${advice}`);
process.exitCode = findings.length > 0 ? 1 : 0;
