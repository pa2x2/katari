// The settings Renovate takes only from whoever runs it, here .github/workflows/renovate.yml.
module.exports = {
  platform: 'github',
  repositories: [process.env.GITHUB_REPOSITORY],
  onboarding: false,
  // The workflow passes upcoming's .github/renovate.json5; reading main's copy as well would repeat every list in it.
  requireConfig: 'ignored',
  // Commits made through the API are signed by GitHub as the app's.
  platformCommit: 'enabled',
  // Exactly the postUpgradeTasks commands in .github/renovate.json5. They run code from the packages being updated, so
  // each runs through renovate-task (.github/renovate/renovate-task.sh), out of reach of the app's token, which Renovate
  // gives to the git remote of its clone and to the commands' environment.
  allowedCommands: [
    '^renovate-task npm ci --ignore-scripts$',
    '^renovate-task npm run build$',
    '^renovate-task bash \\.github/renovate/gradle-wrapper\\.sh \\d[\\w.-]*$',
    '^renovate-task \\./gradlew --console=plain :desktop:updateChromiumLicences :sources:web-view:jcef:updateJcefApi$',
    '^renovate-task bash \\.github/renovate/pin-checksums\\.sh [a-z-]+$',
    '^renovate-task python3 \\.github/renovate/release-checksums\\.py [\\w.-]+:[\\w.-]+ [\\w.-]+$',
    '^renovate-task python3 \\.github/renovate/follow-pom\\.py [\\w-]+ [\\w.-]+:[\\w.-]+:[\\w.-]+ [\\w.-]+(:[\\w.-]+)?$',
  ],
  customEnvVariables: {
    JAVA_HOME: process.env.JAVA_HOME,
    ANDROID_HOME: process.env.ANDROID_HOME,
  },
};
