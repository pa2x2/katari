> [!IMPORTANT]
> This is an independent, preference-driven project.
> Built for my personal use and my needs. Do not expect me to add features or make changes on your request. I may consider it but no guarantees here.

<div align="center">

<img src="./.github/assets/readme-spacer.svg" alt="" width="97" />
<img src="./.github/assets/katari.svg" alt="Katari logo" width="104" />
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./assets/mascot/full/hello-dark.svg" />
  <img src="./assets/mascot/full/hello-light.svg" alt="Pon, the Katari tanuki, waving" width="97" />
</picture>

# Katari

### Every kind of story. One library.

Comics, books, and video in one app, for Android 12+ and Linux.

[![Download for Android](https://img.shields.io/github/v/release/pa2x2/katari?display_name=tag&sort=semver&filter=v*&label=Android&style=for-the-badge&logo=android&logoColor=white&color=1f6feb)](https://katari.kvit.cc/download/#android)
[![Download for Linux](https://img.shields.io/github/v/release/pa2x2/katari?display_name=tag&sort=date&filter=desktop-v*&label=Linux&style=for-the-badge&logo=linux&logoColor=white&color=1f6feb)](https://katari.kvit.cc/download/#linux)
[![Run a sync server](https://img.shields.io/github/v/release/pa2x2/katari?display_name=tag&sort=date&filter=sync-server-v*&label=Server&style=for-the-badge&logo=docker&logoColor=white&color=1f6feb)](https://katari.kvit.cc/download/#sync-server)
[![Website](https://img.shields.io/badge/Website-katari.kvit.cc-1f6feb?style=for-the-badge&logo=data:image/svg%2bxml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAyNCAyNCIgZmlsbD0id2hpdGUiPjxwYXRoIGQ9Ik0xMS45OSAyQzYuNDcgMiAyIDYuNDggMiAxMnM0LjQ3IDEwIDkuOTkgMTBDMTcuNTIgMjIgMjIgMTcuNTIgMjIgMTJTMTcuNTIgMiAxMS45OSAyem02LjkzIDZoLTIuOTVhMTUuNjUgMTUuNjUgMCAwIDAtMS4zOC0zLjU2QTguMDMgOC4wMyAwIDAgMSAxOC45MiA4ek0xMiA0LjA0Yy44MyAxLjIgMS40OCAyLjUzIDEuOTEgMy45NmgtMy44MmMuNDMtMS40MyAxLjA4LTIuNzYgMS45MS0zLjk2ek00LjI2IDE0QzQuMSAxMy4zNiA0IDEyLjY5IDQgMTJzLjEtMS4zNi4yNi0yaDMuMzhjLS4wOC42Ni0uMTQgMS4zMi0uMTQgMnMuMDYgMS4zNC4xNCAySDQuMjZ6bS44MiAyaDIuOTVjLjMyIDEuMjUuNzggMi40NSAxLjM4IDMuNTZBNy45OSA3Ljk5IDAgMCAxIDUuMDggMTZ6bTIuOTUtOEg1LjA4YTcuOTkgNy45OSAwIDAgMSA0LjMzLTMuNTZBMTUuNjUgMTUuNjUgMCAwIDAgOC4wMyA4ek0xMiAxOS45NmMtLjgzLTEuMi0xLjQ4LTIuNTMtMS45MS0zLjk2aDMuODJjLS40MyAxLjQzLTEuMDggMi43Ni0xLjkxIDMuOTZ6TTE0LjM0IDE0SDkuNjZjLS4wOS0uNjYtLjE2LTEuMzItLjE2LTJzLjA3LTEuMzUuMTYtMmg0LjY4Yy4wOS42NS4xNiAxLjMyLjE2IDJzLS4wNyAxLjM0LS4xNiAyem0uMjUgNS41NmMuNi0xLjExIDEuMDYtMi4zMSAxLjM4LTMuNTZoMi45NWE4LjAzIDguMDMgMCAwIDEtNC4zMyAzLjU2ek0xNi4zNiAxNGMuMDgtLjY2LjE0LTEuMzIuMTQtMnMtLjA2LTEuMzQtLjE0LTJoMy4zOGMuMTYuNjQuMjYgMS4zMS4yNiAycy0uMSAxLjM2LS4yNiAyaC0zLjM4eiIvPjwvc3ZnPg==)](https://katari.kvit.cc/)

<!-- Drawn from the newest screenshots by website/src/social/readme-panels.ts. -->
<a href="https://katari.kvit.cc/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://katari.kvit.cc/readme-dark.png" />
    <img src="https://katari.kvit.cc/readme-light.png" alt="Katari's library on Linux, a comic page, a book, and a film in the player" width="838" />
  </picture>
</a>

</div>

## Extensions

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./assets/mascot/bust/empty-dark.svg" />
  <img src="./assets/mascot/bust/empty-light.svg" alt="Pon holding up a blank book" width="110" align="right" />
</picture>

Katari doesn't come with any extensions. It loads extensions built with these libraries:

<!-- extension-compatibility:start -->
<!-- Generated from app/extension-compatibility.json by ./gradlew spotlessApply; edit that file instead. -->

| Extensions | Built with | Versions |
| --- | --- | --- |
| Katari extensions | Entry SDK | 5.0–5.3 |
| Mihon and Tachiyomi extensions | extensions-lib | 1.6, 1.7 (pre-release) |
| Animiru and Aniyomi extensions | extensions-lib | 14, 16–17, 18-rc1 |
| LNReader plugins | lnreader-plugins | 3.0 |

<!-- extension-compatibility:end -->

Extensions built with any other version aren't loaded. [Extension compatibility](https://katari.kvit.cc/docs/extension-compatibility/) says what to do about them.

## Sync

Katari can keep your library, reading progress, history and settings the same on all your devices, through a sync server you run yourself. [Sync](https://katari.kvit.cc/docs/sync/) explains how to use it, and [Running a sync server](https://katari.kvit.cc/docs/sync-server/) how to set one up with Docker.

## Privacy

Katari keeps your library on your device. The [privacy policy](https://katari.kvit.cc/privacy/) lists what it sends, where it goes, and how to turn it off.

## Disclaimer

The developer(s) of this application does not have any affiliation with the content providers available, and this application hosts zero content.

## License

Katari contains code from [Tachiyomi](https://github.com/tachiyomiorg) and [Mihon](https://github.com/mihonapp/mihon), used under the Apache License 2.0.

```text
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project
Copyright © 2026 Kiryl Kvit

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

Pon, Katari's mascot, is the exception: its drawings in [assets/mascot](assets/mascot) are shared under [Creative Commons Attribution 4.0](assets/mascot/LICENSE). Use them anywhere, crediting "Pon, Katari's mascot" with a link to this repository.

<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./assets/mascot/full/asleep-dark.svg" />
  <img src="./assets/mascot/full/asleep-light.svg" alt="Pon asleep over a book" width="160" />
</picture>

</div>
