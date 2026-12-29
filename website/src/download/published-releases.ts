/**
 * Katari's published releases, each page of GitHub's list read at most once while the site builds. The apps and the sync
 * server release from pa2x2/katari: the Android app tagged v<version>, the desktop app desktop-v<version>, the server
 * sync-server-v<version>, so each picks its own from this one list rather than from GitHub's single "latest" release.
 */
import { fetchFromGitHub, type GitHubRelease } from "./github.ts";

const RELEASES = "https://api.github.com/repos/pa2x2/katari/releases?per_page=100";

const pages = new Map<number, Promise<GitHubRelease[]>>();

/** Most recently published first; empty past the end of the list. */
function publishedReleases(page: number): Promise<GitHubRelease[]> {
  const read = pages.get(page) ?? fetchFromGitHub(`${RELEASES}&page=${page}`).then((body) =>
    (JSON.parse(body) as GitHubRelease[])
      .filter((release) => !release.draft)
      // GitHub lists releases by when they were created, and a draft can be published after one created later.
      .sort((a, b) => Date.parse(b.published_at) - Date.parse(a.published_at)),
  );
  pages.set(page, read);
  return read;
}

/**
 * The release the site offers among those tagged [prefix] and a version: the newest stable one. A nightly has a suffix,
 * as in v3.18.0-nightly.20100, and is left out whatever GitHub's pre-release flag says, since the flag can be forgotten
 * or changed after publishing. Rejects when GitHub can't be reached; each caller decides what its page shows then.
 */
export async function offeredRelease(prefix: string): Promise<GitHubRelease | undefined> {
  const stable = new RegExp(`^${prefix}\\d+\\.\\d+\\.\\d+$`);
  for (let page = 1; ; page++) {
    const releases = await publishedReleases(page);
    const offered = releases.find((candidate) => !candidate.prerelease && stable.test(candidate.tag_name));
    if (offered || releases.length === 0) return offered;
  }
}
