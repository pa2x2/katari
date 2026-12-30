# Contributing to Katari

## Before you start

- **A bug fix or a small improvement:** open a pull request right away.
- **A feature, or a change to how something looks or works:** [open an issue](https://github.com/pa2x2/katari/issues/new/choose) first and wait for an answer, so you don't build something that won't be merged.
- **A security problem:** [report it privately](https://github.com/pa2x2/katari/security/advisories/new), not in an issue or a pull request, which everyone can read.

## Building

You need JDK 25 and the Android SDK. On Linux:

```shell
./gradlew :app:assembleDebug   # the Android app
./gradlew :desktop:run         # the desktop app
```

## Making the change

- Start your branch from `upcoming`, where all work goes first. `main` is what releases are made from.
- Keep a pull request to one change.
- Fix the cause of a bug rather than its symptom, and say in the pull request what the cause was.
- [AGENTS.md](AGENTS.md) has the rules for code, strings, the interface and stored data. They apply whether or not you use an agent.
- If people using Katari will notice the change, add a line to the changelog, as [Changelog lines](.agents/skills/release-notes/lines.md) explains.

Before you push, format the code and run the tests:

```shell
./gradlew spotlessApply
./gradlew verifyTests
```

## Opening the pull request

- **Choose `upcoming` as the base branch.** GitHub suggests `main`.
- Say what changes for the people using Katari and how you tested it. For a change to the interface, add screenshots from before and after.
- A merged change reaches the *Nightly* update channel first and everyone else with the next stable release.

By contributing, you agree that your work is shared under the project's [Apache License 2.0](LICENSE).
