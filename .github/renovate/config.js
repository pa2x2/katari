// The settings Renovate takes only from whoever runs it, here .github/workflows/renovate.yml.
const fs = require('node:fs');

const tokenFile = process.env.RENOVATE_TOKEN_FILE;
const token = fs.readFileSync(tokenFile, 'utf8');
fs.rmSync(tokenFile);

module.exports = {
  platform: 'github',
  token,
  repositories: [process.env.GITHUB_REPOSITORY],
  onboarding: false,
  // The workflow passes upcoming's .github/renovate.json5; reading main's copy as well would repeat every list in it.
  requireConfig: 'ignored',
  // Commits made through the API are signed by GitHub as the app's.
  platformCommit: 'enabled',
  // Exactly the postUpgradeTasks commands in .github/renovate.json5. They run code from the packages being updated, so
  // they see only the basic environment Renovate passes on and the two variables below. The token reaches Renovate
  // through a file deleted above, before any of them runs.
  allowedCommands: [
    '^npm ci --ignore-scripts$',
    '^npm run build$',
    '^\\./gradlew --console=plain wrapper --gradle-version \\d[\\w.-]*$',
    '^\\./gradlew --console=plain :desktop:updateChromiumLicences :sources:web-view:jcef:updateJcefApi$',
    '^bash \\.github/renovate/pin-checksums\\.sh [a-z-]+$',
    '^python3 \\.github/renovate/release-checksums\\.py [\\w.-]+:[\\w.-]+ [\\w.-]+$',
    '^python3 \\.github/renovate/follow-pom\\.py [\\w-]+ [\\w.-]+:[\\w.-]+:[\\w.-]+ [\\w.-]+(:[\\w.-]+)?$',
  ],
  customEnvVariables: {
    JAVA_HOME: process.env.JAVA_HOME,
    ANDROID_HOME: process.env.ANDROID_HOME,
  },
};
