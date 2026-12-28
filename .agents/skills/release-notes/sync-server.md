# The sync server's notes

The server's audience is the people who run it: they pull its image, set its environment variables, keep its data
volume, and manage accounts on its web page. The rules in [lines.md](lines.md) hold.

## Where its changes are

`features/sync/server/` (its API, web page, storage, retention, recovery command and `Dockerfile`), and
`features/sync/protocol/` as the server serves it. The apps' sync code (`features/sync/client/` and the apps' sync
screens) belongs to the apps' changelogs.

## What its notes must also say

These changes always reach the server's notes, because missing them breaks someone's setup:

- The range of protocol versions it accepts (`SupportedProtocolVersions` in
  `features/sync/server/src/main/kotlin/app/katari/sync/server/http/ProtocolVersionCheck.kt`) moving, as the oldest and
  newest app versions it works with. Name the Android and desktop app versions, not protocol numbers.
- Environment variables added, removed, renamed, or given a new default; the port, the data directory or its layout,
  the user the image runs as, or the base image's Java version changing.
- A change to the server's database that older server versions can't open, so going back to them needs a copy of the
  data volume taken before upgrading.
