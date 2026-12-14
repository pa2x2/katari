package eu.kanade.tachiyomi.ui.entry.translation

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translate.EntryTranslatePreferences
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.platform.presentation.platformPresentation
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.entry.translation.entryTranslateStatusText
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkQueueing
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Background translation as the app shows it. */
@Inject
@ContributesIntoSet(AppScope::class)
class TranslateChapterWorkPresentation(
    override val feature: EntryTranslateFeature,
    private val preferences: EntryTranslatePreferences,
    private val languages: EntryTranslationLanguagesFeature,
    private val setupHost: EntryTranslateSetupHost,
) : ChapterWorkPresentation {
    override val order = 0

    override val icon: ImageVector = MaterialSymbols.Rounded.Translate

    override val queueTitle = MR.strings.label_translations_tab

    override val emptyQueue = MR.strings.information_no_translations

    override val pausedStatus = MR.strings.chapter_translation_paused

    override val progressTitle = MR.strings.translate_notifier_title

    override val pausedTitle = MR.strings.translate_notifier_paused

    override fun actionLabel(action: ChapterWorkAction): StringResource = when (action) {
        ChapterWorkAction.START -> MR.strings.action_translate
        ChapterWorkAction.START_AGAIN -> MR.strings.action_translate_again
        ChapterWorkAction.DOWNLOAD_AND_START -> MR.strings.action_download_and_translate
        ChapterWorkAction.START_NOW -> MR.strings.action_start_translating_now
        ChapterWorkAction.CANCEL -> MR.strings.action_cancel_translation
        ChapterWorkAction.RETRY -> MR.strings.action_retry_translation
        ChapterWorkAction.DELETE_RESULTS -> MR.strings.action_delete_translation
    }

    override fun waitingLabel(waiting: EntryChapterWorkWaiting): StringResource = when (waiting) {
        EntryChapterWorkWaiting.Charger -> MR.strings.translate_waiting_for_charger
        EntryChapterWorkWaiting.Wifi -> platformPresentation.translateWaitsForUnmeteredLabel
    }

    @Composable
    override fun statusText(status: EntryChapterWorkStatus): String = entryTranslateStatusText(status)

    override fun queueing(host: ChapterWorkHost): ChapterWorkQueueing =
        ChapterTranslationModel(host, feature, languages, setupHost)

    @Composable
    override fun downloadSettings(downloadNewItems: Boolean): Preference.PreferenceGroup = Preference.PreferenceGroup(
        title = stringResource(MR.strings.pref_category_auto_translate),
        preferenceItems = listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.newChapters,
                title = stringResource(MR.strings.pref_translate_new),
                subtitle = stringResource(MR.strings.pref_translate_new_summary),
                visible = downloadNewItems,
            ),
            Preference.PreferenceItem.ListPreference(
                preference = preferences.aheadWhileReading,
                entries = listOf(0, 2, 3, 5, 10)
                    .associateWith {
                        if (it == 0) {
                            stringResource(MR.strings.disabled)
                        } else {
                            pluralStringResource(MR.plurals.next_unread_chapters, count = it, it)
                        }
                    },
                title = stringResource(MR.strings.pref_translate_ahead),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.onlyWhileCharging,
                title = stringResource(MR.strings.pref_translate_only_while_charging),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.onlyOverWifi,
                title = stringResource(platformPresentation.translateOnlyOnUnmeteredLabel),
                subtitle = stringResource(MR.strings.pref_translate_only_over_wifi_summary),
            ),
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.pref_translate_info)),
        ),
    )
}
