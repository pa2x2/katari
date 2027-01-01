package app.katari.sync.ui.arrival.change.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.settings.label
import app.katari.entry.interactions.settings.subtitleBackgroundOpacityPercent
import app.katari.entry.interactions.settings.subtitleTextSizePercent
import app.katari.sync.ui.arrival.change.ChangePart
import app.katari.sync.ui.arrival.change.KeyChange
import app.katari.sync.ui.arrival.change.named.namedSetting
import app.katari.sync.ui.arrival.change.named.valueSetting
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

/**
 * The default subtitle look's page, by the titles and values of its rows: "Background opacity: 72% → 0%". Saving the
 * look writes every part of it, so only the parts that read differently are told.
 */
@Composable
internal fun defaultSubtitleLookChanges(changes: List<KeyChange>): List<ChangePart> = changes.flatMap { change ->
    lookParts.first { it.matches(change.key) }.changes(change).orEmpty()
}

private val lookParts = listOf(
    valueSetting(MR.strings.anime_playback_subtitle_position, { AnimePlayerPreferences(it).defaultSubtitlePosition }) {
        stringResource(it.label)
    },
    valueSetting(MR.strings.anime_playback_subtitle_size, { AnimePlayerPreferences(it).defaultSubtitleTextSize }) {
        percentText(subtitleTextSizePercent(it))
    },
    colorSetting(MR.strings.anime_playback_subtitle_text_color) { AnimePlayerPreferences(it).defaultSubtitleTextColor },
    colorSetting(MR.strings.background_color) {
        AnimePlayerPreferences(it).defaultSubtitleBackgroundColor
    },
    valueSetting(
        MR.strings.anime_playback_subtitle_background_opacity,
        { AnimePlayerPreferences(it).defaultSubtitleBackgroundOpacity },
    ) { percentText(subtitleBackgroundOpacityPercent(it)) },
    valueSetting(MR.strings.anime_playback_subtitle_text_edge, { AnimePlayerPreferences(it).defaultSubtitleTextEdge }) {
        stringResource(it.label)
    },
)

/** A colour picked from swatches without names, so a change is told as one: "Text color: Changed". */
private fun colorSetting(name: StringResource, preference: (PreferenceStore) -> Preference<Int>) =
    namedSetting(name, preference) { text, value, _ ->
        val changed = stringResource(MR.strings.sync_arrived_changed)
        listOfNotNull(ChangePart(text, changed, changed, readsAlone = false).takeIf { value.before != value.after })
    }

@Composable
private fun percentText(percent: Int): String {
    val format = remember { NumberFormat.getPercentInstance(formatLocale()) }
    return format.format(percent / 100f)
}
