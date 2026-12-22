package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.entry.UnmeteredSource
import eu.kanade.tachiyomi.source.online.HttpSource

internal class LegacyMangaUnmeteredSourceAdapter(
    source: Source,
) : LegacyMangaSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredRelatedSourceAdapter(
    source: Source,
) : LegacyMangaRelatedSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredWebViewSourceAdapter(
    source: HttpSource,
) : LegacyMangaWebViewSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredRelatedWebViewSourceAdapter(
    source: HttpSource,
) : LegacyMangaRelatedWebViewSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredConfigurableSourceAdapter(
    source: Source,
) : LegacyMangaConfigurableSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredRelatedConfigurableSourceAdapter(
    source: Source,
) : LegacyMangaRelatedConfigurableSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredWebViewConfigurableSourceAdapter(
    source: HttpSource,
) : LegacyMangaWebViewConfigurableSourceAdapter(source), UnmeteredSource

internal class LegacyMangaUnmeteredRelatedWebViewConfigurableSourceAdapter(
    source: HttpSource,
) : LegacyMangaRelatedWebViewConfigurableSourceAdapter(source), UnmeteredSource
