package app.katari.sync.ui.arrival.change.menu

import androidx.compose.runtime.Composable
import app.katari.core.platform.currentPlatformContext
import app.katari.sync.ui.arrival.change.ChangeLookups
import app.katari.sync.ui.arrival.change.ChangePart
import app.katari.sync.ui.arrival.change.KeyChange
import app.katari.sync.ui.arrival.change.named.namedSetting
import app.katari.sync.ui.arrival.change.setChanges
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.serialization.json.Json
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Browse's source languages and the sources pinned or hidden, by the names Browse shows. */
@Composable
internal fun sourcesChanges(changes: List<KeyChange>): List<ChangePart> = changes.flatMap { change ->
    sourcesMenu.first { it.matches(change.key) }.changes(change).orEmpty()
}

private val sourcesMenu = listOf(
    namedSetting(MR.strings.sync_arrived_source_languages, { SourcePreferences(it, Json).enabledLanguages }) {
            name,
            value,
            _,
        ->
        val context = currentPlatformContext()
        // A language stored under another spelling of itself has not changed.
        setChanges(name, SourceLanguages(value.before).keys, SourceLanguages(value.after).keys, { language ->
            LocaleHelper.getSourceDisplayName(language, context)
        })
    },
    namedSetting(MR.strings.sync_arrived_hidden_sources, { SourcePreferences(it, Json).disabledSources }) {
            name,
            value,
            _,
        ->
        val names = sourceNames(value.before + value.after, LocalAppUiGraph.current.changeLookups)
        setChanges(
            name = name,
            before = value.before,
            after = value.after,
            label = { source -> names.getValue(source) },
            added = MR.strings.sync_arrived_hid,
            removed = MR.strings.sync_arrived_unhid,
            readsAlone = true,
        )
    },
    namedSetting(MR.strings.sync_arrived_pinned_sources, { SourcePreferences(it, Json).pinnedSources }) {
            name,
            value,
            _,
        ->
        val names = sourceNames(value.before + value.after, LocalAppUiGraph.current.changeLookups)
        setChanges(
            name = name,
            before = value.before,
            after = value.after,
            label = { source -> names.getValue(source) },
            added = MR.strings.sync_arrived_pinned,
            removed = MR.strings.sync_arrived_unpinned,
            readsAlone = true,
        )
    },
)

/**
 * The names of [sources], stored by their keys as text, with the language after a name two of them share, as Browse
 * tells such sources apart by the language it lists them under.
 */
@Composable
private fun sourceNames(sources: Set<String>, lookups: ChangeLookups): Map<String, String> {
    val context = currentPlatformContext()
    val names = sources.associateWith { source -> source.toLongOrNull()?.let(lookups::sourceName) ?: source }
    val shared = names.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    return names.mapValues { (source, name) ->
        val language = source.toLongOrNull()?.let(lookups::sourceLanguage)
        if (name in shared && language != null) {
            stringResource(
                MR.strings.sync_arrived_source_language,
                name,
                LocaleHelper.getSourceDisplayName(language, context),
            )
        } else {
            name
        }
    }
}
