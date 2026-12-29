# SDK Changelog

## [Unreleased]

### Added

### Changed

### Improved

### Removed

### Performance

### Fixed

## [5.3.1] - 2026-12-26

### Changed

- `BookResourceLocation.LocalUri`, which is for Katari's own books, accepts `file://` addresses as well as `content://`.

## [5.3.0] - 2026-12-25

> From SDK 5.2, [Upgrade to SDK 5.3](https://katari.kvit.cc/developers/upgrade/5.3/) walks through the changes.

### Added

- `SourceSettingsRequiredException(message, preferenceKeys)`, in `eu.kanade.tachiyomi.source.entry`, lets any source call ask the user to fill in the source's own settings.

### Fixed

- `WebViewInterceptor` and `WebViewUtil` find the web view Katari for Linux has.

## [5.2.0] - 2026-12-25

> From SDK 5.1, [Upgrade to SDK 5.2](https://katari.kvit.cc/developers/upgrade/5.2/) walks through the changes.

### Added

- `SEntry.singleChapter` marks a title that is always one chapter, and `SEntry.length` says how long it is with `EntryLength`.
- `SEntry.alternativeTitles` gives a title's other names.
- `SEntry.contentRating` rates a title with `EntryContentRating`, and `highestContentRating()` returns the highest rating the user allows.
- `SEntry.readingMode` suggests how a comic is read with `EntryReadingMode`.
- `SEntry.rating` and `SEntry.counts` give a title's score, views, likes and followers with `EntryRating` and `EntryCounts`.
- `SEntryChapter.counts` gives a chapter's views and likes with `ChapterCounts`.
- `SEntry.facts` and `SEntry.links` give other details and pages about a title with `EntryFact` and `EntryLink`.
- `SEntry.language`, `SEntry.originalLanguage` and `SEntryChapter.language` say which language a title or chapter is in.
- `SEntry.DROPPED` is the status of a title the source stopped releasing.
- `SEntryChapter.access` says with `ChapterAccess` whether a chapter is open, unlocked, locked or scheduled.
- `SEntryChapter.note` is a short note shown with a chapter.
- `SEntryChapter.number` is a chapter's number as the source writes it, such as `12a`.
- `SEntryChapter.scanlators` credits each scanlator of a chapter.
- `SEntryChapter.previewAspectRatio` gives the shape of a chapter's still.
- `EntryImagePage.musicKey` and `EntryImageSource.musicRequest` play music with a chapter's pages, and `SEntryChapter.hasMusic` marks the chapter.
- `ResolvableSource.resolveUri` returns the title and chapter a link opens in one call, as a `ResolvedUri`.
- `SourceMigrators` and `SourceMigrator` move library titles when a site changes its addresses or sources become one.
- `ImageDecoder`, in `eu.kanade.tachiyomi.util`, decodes AVIF, HEIF and JPEG XL pictures on every device.

### Changed

- `EntryCatalogueSource.lang` takes any BCP 47 tag, with `mul` for several languages and `und` for an unknown one.
- `SEntryChapter.chapterNumber` is deprecated in favour of `number`.

## [5.1.1] - 2026-12-19

### Fixed

- Release builds of extensions on Android Gradle Plugin 9 no longer fail looking for `image-decoder-android`.

## [5.1.0] - 2026-12-19

> From SDK 5.0, [Upgrade to SDK 5.1](https://katari.kvit.cc/developers/upgrade/5.1/) walks through the changes.

### Added

- `EntryFeedSource`, in `eu.kanade.tachiyomi.source.entry.feed`, lets a source offer feeds of its own through `getFeeds()` and `getFeedPage(EntryFeedPageRequest)`, paged by item with `EntryFeedDirection` and `EntryFeedAnchor`.
- `EntryFeed`, `EntryFeedItem`, `EntryFeedPage` and `EntryFeedAnchorLostException` describe a source's feeds, their items and pages.
- `SignInRequiredException(url)`, in `eu.kanade.tachiyomi.source.entry`, lets any source call ask the user to sign in.

### Changed

- The default user agent names the Chrome version of Katari's web engine, at least 149.
- `WebView.setUserAgent` on Android sends the client hints a real Chrome sends.

### Fixed

- `WebView.setDefaultSettings()` turns third-party cookies on.
- The default `getImage` of `EntryImageSource` and `ResumableEntryImageSource` stops a stalled download as soon as its caller is cancelled.

## [5.0.1] - 2026-12-19

### Fixed

- Release builds of extensions on Android Gradle Plugin 9 no longer fail looking for `image-decoder-android`.

## [5.0.0] - 2026-12-02

> From SDK 4.x, [Upgrade to SDK 5.0](https://katari.kvit.cc/developers/upgrade/5.0/) walks through the changes.

### Added

- `OkHttpClient.withoutSourceHandling()`, in `eu.kanade.tachiyomi.network`, returns a copy of the client without the interceptors, cookie jar and cache it carries for sources. The copy keeps the client's DNS settings and trusted certificates.
- `Flow.debounceAfterFirst(timeout)`, in `tachiyomi.core.common.util.lang`, passes the first value straight through and debounces the values after it.

### Changed

- The SDK's value classes in `entry-source-api` and `book-api` are no longer data classes, so later SDK releases can add properties without breaking extensions built before them. They still compare by their properties and print them, but have no `copy` and no `component1()` and so on. Build a new value with the constructor, passing every property you want to keep, and read properties by name. This covers every former data class, among them `VideoStream`, `PlaybackDescriptor`, `PlaybackSelection`, `EntryMedia.Book`, `EntryFilter.Sort.Selection`, `EntryPageResult` and `BookSourceResource`.

### Removed

- The book reader's own model left `book-api`: the `app.katari.book.api.document` and `app.katari.book.api.model` packages, and `BookPublication`, `BookResource`, `BookNavigationItem`, `BookReadingDirection`, `BookLocator`, `BookTextContext`, `BookFailure`, `BookFailureReason`, `BookContentResource`, `BookContentResourceGroup`, `BookContentResourcePage`, `BookResourceCapability` and `BookResourceCacheState`. No SDK call took or returned them. A book source still hands Katari HTML or EPUB, and `BookContentDescriptor`, `BookResourceAvailability` and `BookCatalogCoverage` stay in `app.katari.book.api`.

## [4.1.0] - 2026-11-10

### ✨ Added

- `WebPageSource`, in `eu.kanade.tachiyomi.source.entry.webpage`, is for sources whose site only works with its scripts running. Katari runs the site's pages in a web view nobody sees and keeps each one between the source's calls, so the site's app loads once and the source navigates inside it. The source describes a page in `webPageSpec(name)` as a `WebPageSpec`: the address it loads, a `WebPageSize` window (`PHONE` by default, or `DESKTOP`), a user agent and request headers. It brings a new page to a working state in `prepareWebPage`, which Katari also calls for a kept page whose profile changed.
- A source reaches a page through `webPage(name) { page -> … }`, never by holding one. One caller has a page at a time and a second call for it waits. Katari closes pages that sit idle, run short of memory or lose their renderer, makes a new one for the next call, and keeps few pages per source.
- `WebPage` drives a page: `load`, `url`, `document` for the page as its scripts rendered it, `evaluate`, `click`, `swipe` with a `WebPageDirection`, `type`, `press` with a `WebPageKey`, `scrollTo`, `scrollToEnd`, `awaitSelector`, `awaitUrl` and `responseTo`. Selectors are CSS selectors as `document.querySelector` takes them.
- `evaluate` returns the value of the script's last statement as JSON. When the script is one expression whose value is a promise, it waits for what the promise resolves to. It fails with what the script threw or the promise was rejected with, and when the promise hasn't settled within the timeout.
- `click` and `swipe` act as a finger the page can't tell from a person's, and return once the page has seen the tap or the lifted finger. They fail where the finger can't land on the element, such as one covered by a banner or a carousel slide out of view. `type` returns once the page has the text.
- `responseTo` runs an action and returns the first response, as a `WebPageResponse`, that the page's own `fetch` or `XMLHttpRequest` calls receive and the matcher accepts. The watch starts before the action, so an immediate response isn't missed.
- Every call throws `WebPageException`, an `IOException` whose message Katari shows as the source's error, when no page can be made, such as without a web view, when the page is gone, or when a wait times out.

## [4.0.0] - 2026-11-08

> From SDK 3.0, [Upgrade to SDK 4.0](https://katari.kvit.cc/developers/upgrade/4.0/) walks through the changes.

### 🔄 Changed

- The book API moved from `mihon.book.api` to `app.katari.book.api`, with the same classes in it. `EntryMedia.Book.descriptor`, `BookResourceCatalog.coverage` and `BookSourceResource.availability` take their types from the new package.
- The supporting `core-common` library moved from `mihon.core.common` to `app.katari.core.common`, so `JsonObject.EMPTY` comes from `app.katari.core.common.extensions`.
- Katari loads only extensions built with SDK 4.0. It reads the SDK version from the major and minor of an extension's `versionName`, so a 4.0 build needs a `versionName` of `4.0.x`. Extensions built with SDK 3.x show as needing an update.

### 🐛 Fixed

- `cloudflareClient` solves a challenge with the user agent it then sends the request again with. When Cloudflare answers the solution with a second challenge, it waits for that one too, instead of taking a clearance the site rejects.

## [3.0.0] - 2026-10-26

> From SDK 2.x, [Upgrade to SDK 3.0](https://katari.kvit.cc/developers/upgrade/3.0/) walks through the changes.

### ✨ Added

- `UnifiedSource.refresh` fetches an entry's details, its chapters, or both in one call, and receives the stored chapters.
- `MergedEntrySource.getMergedEntries` and `SEntry.merged` let a source present several entries, such as seasons, as one merged entry whose members users can't remove.
- `SEntry.backgroundUrl` supplies wide background art, and `SEntry.UPCOMING` marks a title that is announced but not released.
- `SEntryChapter.summary`, `previewUrl` and `kind` add a synopsis, a still image and a filler marker to chapters and episodes.
- `PlaybackDescriptor.servers` and `PlaybackSelection.serverKey` add servers as a playback choice that Katari falls back through.
- `VideoStream` gains `height`, `bitrate`, `subtitles`, `audioTracks`, `markers` and `mpvOptions`.
- `VideoAudioTrack` describes an external audio track for a stream.
- `PlaybackMarker` marks intros, outros, recaps, previews and chapters on a video's timeline.
- `DeferredStreamSource.resolveStream` resolves a stream's link only when it is about to play or download.
- `SEntryChapterGroup`, `SEntryChapter.group` and `EntryRefresh.chapterGroups` put chapters into volumes, arcs or other parts of the story.
- `ChapterListPartsSource` and `EntryRefresh.rest` let a source give a long chapter list in parts, which Katari reads in the background.
- `SEntryChapter.dateText` shows a release time the site gives only as text, such as "3 days ago".
- `EntryCatalogueSource.textSearchUsesFilters` tells users that the site's text search ignores the filters.
- `ArtworkSource` loads covers and chapter stills with the source's client and headers, and `EntryHttpSource` has it.
- `SiteStorageSource` receives the site's `localStorage` and `sessionStorage` after the user browses it in WebView.
- `EntryMedia.Book.linkedResources` lets prose chapters name images by URL or `data:` URI, which Katari fetches and downloads.
- `EntryMedia.Book.styleSheets` applies one style sheet to every HTML chapter of a book.
- Prose chapters use their `@font-face` fonts and AVIF images.
- Prose chapters keep boxes, gradients, shadows, flex and grid rows and floats, read with full CSS selectors, variables and `@media`.
- Book documents gain `BookDocumentBox`, side-by-side rows, floats, justified text, letter spacing, case changes, small caps and text shadows.
- Suspend `OkHttpClient.get` and `OkHttpClient.post` wait for a successful response.
- Requests to local network hosts without the permission fail at once with `LocalNetworkAccessDeniedException`.

### 🔄 Changed

- `RelatedEntriesSource.getRelatedEntries` returns `RelatedEntryGroup`s, each with an optional title.
- `VideoStream.request` is nullable for streams a `DeferredStreamSource` resolves later.
- The new `servers` and `serverKey` parameters change the parameter order of `PlaybackDescriptor` and `PlaybackSelection`.
- `SEntry` and `SEntryChapter` have new abstract members.
- `BookDocumentStyle.flow`, `BookDocumentInlineStyle.textContext` and `BookDocumentImage.decorative` are constructor parameters.
- `InlineText` holds up to 4 Mi characters and `InlineBytes` up to 12 MiB.
- Katari reads a book resource's media type from its bytes when the source declares none.
- `JavaScriptEngine` is an abstract class that extensions get from Katari, and its scripts run Promise jobs.
- The SDK no longer depends on a JavaScript engine.
- Source preferences follow the user's profile, including in requests made on OkHttp's threads.
- Injekt is read-only for extensions and resolves only the services Katari shares with them.
- The SDK depends on `uy.kohesive.injekt:injekt-core` 1.16.1 instead of `com.github.mihonapp:injekt`.
- Katari loads `kotlin.*` classes from the app instead of the extension.
- `core-common` no longer depends on Katari's `i18n` module.

### 🗑️ Removed

- `UnifiedSource.getContentDetails`, `UnifiedSource.getChapterList` and `IncrementalChapterSource`; use `refresh`.
- `SubtitleSource`; subtitles come with each `VideoStream`.
- `BookDocumentStyle.withFlow`, `BookDocumentInlineStyle.withTextContext` and `BookDocumentImage.withAccessibility`.
- `BookDocumentStyle.backgroundArgb`, `border` and `paddingEm`; they belong to the `BookDocumentBox` around the block.
- The `stringResource`, `pluralStringResource` and `toast(StringResource)` helpers in `core-common`.
- The top-level `launchUI`, `launchIO` and `launchNow` helpers; the `CoroutineScope` versions of the first two remain.
- `EntryCatalogueSource.supportsImmersiveFeed`; the immersive view works with every source's manga and anime.

## [2.6.0] - 2026-09-06

### ✨ Added

- `EntryDateFilter` extends `EntryFilter.Text` with typed `dateValue` access, allowed precision, minimum and maximum dates, and required-field validation. `EntryPartialDate` preserves year-only, year-month, or full-date values when parsing and serializing, and rejects impossible calendar dates.
- Optional `EntryFilterMetadataProvider` and `EntryFilterMetadata` give filters stable IDs, descriptions, constraint or ordering roles, and stable option IDs. Aliases, legacy names, and historical option IDs let sources preserve saved selections across renaming, regrouping, and option reordering. Filter IDs and aliases must be unique across the source's filter tree.
- `EntryFilterValueMigration` lets sources version and migrate encoded text or paged-filter state, returning `null` for incompatible saved values.
- `EntryFilterValidator`, `validationIssues()`, and `requireValidFilters()` support field and group validation with structured issues. Identity validation detects ambiguous filter IDs, invalid option IDs, and invalid selections before presets are saved or filters are dispatched.
- `EntryFilterStateSemantics` lets sources define active-selection counts and clearing behavior for custom values. `EntryFilterGroupSummary` supplies optional text for collapsed groups independently of their selection counts.
- `BookDocumentLinkTarget.Resource` links to another document in the same publication, with an optional fragment. `BookDocumentLinkTarget.Reference` describes contextual references that can open without replacing the primary reading position.
- `BookDocumentFlowStyle` and `BookDocumentStyle.withFlow()` carry block spacing, line height, first-line indentation, text direction, and language. `BookDocumentTextContext` and `BookDocumentInlineStyle.withTextContext()` add language and direction to inline ranges without requiring visual styling.
- `BookDocumentImage.withAccessibility()` supports explicitly decorative images through the `decorative` flag. Decorative images cannot also provide alternative text.
- `BookDocumentPublicationProgress.totalProgression()` calculates progress across ordered documents weighted by their logical text length.

### 🔄 Changed

- `BookDocumentPublicationModel.DESCRIPTOR` now advertises `book.document` version `2`. The expanded style and image models retain SDK 2.5 constructor, copy, component, and serialization-constructor signatures.
- `BookDocumentInlineStyle` now allows an empty base for adding text context. `BookDocumentInlineStyleRange` rejects styles with neither visual effects nor text context.

## [2.5.0] - 2026-08-01

### ✨ Added

- Included unified source APIs for popular entries, latest updates, search, entry details, chapter lists, and media retrieval across manga, anime, and books.
- Included optional source capabilities for home-page sections, entry previews, related entries, source preferences, image requests, entry and chapter URI resolution, and subtitles.
- Included filter autocomplete and searchable options, plus paged filter groups with source-provided search, separate available and selected collections, bidirectional pagination, and navigation to source-defined destinations.
- Included BOOK content descriptors, resource catalogs, availability and access metadata, and resource locations for source chapters, HTTP requests, inline content, local content URIs, and app-owned references.
- Included shared BOOK publication and document models for structured text, styles, images, tables, links, table-of-contents navigation, and reading positions.

[Unreleased]: https://github.com/pa2x2/katari/compare/sdk-5.3.1...HEAD
[5.3.1]: https://github.com/pa2x2/katari/tree/sdk-5.3.1
[5.3.0]: https://github.com/pa2x2/katari/tree/sdk-5.3.0
[5.2.0]: https://github.com/pa2x2/katari/tree/sdk-5.2.0
[5.1.1]: https://github.com/pa2x2/katari/tree/sdk-5.1.1
[5.1.0]: https://github.com/pa2x2/katari/tree/sdk-5.1.0
[5.0.1]: https://github.com/pa2x2/katari/tree/sdk-5.0.1
[5.0.0]: https://github.com/pa2x2/katari/tree/sdk-5.0.0
[4.1.0]: https://github.com/pa2x2/katari/tree/sdk-4.1.0
[4.0.0]: https://github.com/pa2x2/katari/tree/sdk-4.0.0
[3.0.0]: https://github.com/pa2x2/katari/tree/sdk-3.0.0
[2.6.0]: https://github.com/pa2x2/katari/tree/sdk-2.6.0
[2.5.0]: https://github.com/pa2x2/katari/tree/sdk-2.5.0
