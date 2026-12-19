package app.katari.entry.interactions.source

import app.katari.core.common.web.webViewSafeHeaders
import eu.kanade.tachiyomi.source.entry.ChapterWebViewSource
import eu.kanade.tachiyomi.source.entry.SignInRequiredException
import eu.kanade.tachiyomi.source.entry.SiteStorageSource
import eu.kanade.tachiyomi.source.entry.WebViewSource
import tachiyomi.domain.entry.adapter.toSEntry
import tachiyomi.domain.entry.adapter.toSEntryChapter
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager

internal class DefaultEntryWebViewFeature(
    private val sourceManager: SourceManager,
) : EntryWebViewFeature {

    override fun resolveEntry(entry: Entry): EntryWebViewResolution {
        val source = sourceManager.get(entry.source)
        val provider = source as? WebViewSource
        if (source == null) return EntryWebViewResolution.Missing(entry.source)
        if (provider == null) return EntryWebViewResolution.Unsupported(entry.source)

        return runCatching {
            EntryWebViewResolution.Available(
                sourceId = source.id,
                url = provider.getContentUrl(entry.toSEntry()),
                headers = provider.getWebViewHeaders().webViewSafeHeaders(),
            )
        }.getOrElse { EntryWebViewResolution.Failed(entry.source, it) }
    }

    override fun resolveChild(owner: Entry, child: EntryChapter): EntryChildWebViewResolution {
        val source = sourceManager.get(owner.source)
        val provider = source as? ChapterWebViewSource
        if (source == null) return EntryChildWebViewResolution.Missing(owner.source)
        if (provider == null) return EntryChildWebViewResolution.Unsupported(owner.source)

        return runCatching {
            EntryChildWebViewResolution.Available(
                sourceId = owner.source,
                url = provider.getChapterUrl(child.toSEntryChapter()),
            )
        }.getOrElse { EntryChildWebViewResolution.Failed(owner.source, it) }
    }

    override fun resolveHeaders(sourceId: Long): EntryWebViewHeadersResolution {
        val source = sourceManager.get(sourceId)
        val provider = source as? WebViewSource
        if (source == null) return EntryWebViewHeadersResolution.Missing
        if (provider == null) return EntryWebViewHeadersResolution.Unsupported
        return runCatching {
            EntryWebViewHeadersResolution.Available(provider.getWebViewHeaders().webViewSafeHeaders())
        }
            .getOrElse(EntryWebViewHeadersResolution::Failed)
    }

    override fun resolveSignIn(sourceId: Long, error: Throwable): EntrySignInPage? {
        val signIn = generateSequence(error) { it.cause }.firstNotNullOfOrNull { it as? SignInRequiredException }
            ?: return null
        return EntrySignInPage(
            sourceName = sourceManager.getDisplayInfo(sourceId).name,
            page = EntryChildWebViewResolution.Available(sourceId, signIn.url),
        )
    }

    override fun siteStorageSource(sourceId: Long): SiteStorageSource? =
        sourceManager.get(sourceId) as? SiteStorageSource
}
