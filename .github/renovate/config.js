// The settings Renovate takes only from whoever runs it, here .github/workflows/renovate.yml.
module.exports = {
  platform: 'github',
  repositories: [process.env.GITHUB_REPOSITORY],
  onboarding: false,
  // The workflow passes .github/renovate.json5 itself; reading it from the repository as well would repeat every list in it.
  requireConfig: 'ignored',
  // Commits made through the API are signed by GitHub as the app's.
  platformCommit: 'enabled',
  // Exactly the postUpgradeTasks commands in .github/renovate.json5. They run code from the packages being updated, so
  // each runs through renovate-task (.github/renovate/renovate-task.sh), out of reach of the app's token, which Renovate
  // gives to the git remote of its clone and to the commands' environment.
  allowedCommands: [
    '^renovate-task tools/\\*/SHA256SUMS sources/source-compat/src/commonMain/resources/eu/kanade/tachiyomi/source/lnreader/libs/\\*\\* sources/script-runtime/src/commonMain/resources/app/katari/script/runtime/web/url\\.js app/licences/\\*\\* -- bash \\.github/renovate/rebuild-bundle\\.sh tools/[\\w-]+$',
    '^renovate-task gradle/wrapper/\\*\\* gradlew gradlew\\.bat -- bash \\.github/renovate/gradle-wrapper\\.sh \\d[\\w.-]*$',
    '^renovate-task gradle/libs\\.versions\\.toml gradle/verification-metadata\\.xml desktop/licences/\\*\\* -- \\./gradlew --console=plain :desktop:updateChromiumLicences :sources:web-view:jcef:updateJcefApi$',
    '^renovate-task gradle/katari\\.versions\\.toml( app/licences/\\*\\*)?( desktop/licences/\\*\\*)? -- bash \\.github/renovate/pin-checksums\\.sh [a-z0-9-]+$',
    '^renovate-task gradle/verification-metadata\\.xml -- python3 \\.github/renovate/release-checksums\\.py [\\w.-]+:[\\w.-]+ [\\w.-]+$',
    '^renovate-task gradle/libs\\.versions\\.toml -- python3 \\.github/renovate/follow-pom\\.py [\\w-]+ [\\w.-]+:[\\w.-]+:[\\w.-]+ [\\w.-]+(:[\\w.-]+)?$',
  ],
};
