package eu.kanade.tachiyomi.ui.entry.translation

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translate.EntryTranslatePreferences
import app.katari.entry.translation.ui.newchapters.NewChapterTranslationSetup
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.ui.downloads.DownloadResultWording
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.platform.presentation.platformPresentation
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkQueueing
import eu.kanade.tachiyomi.ui.entry.chapterwork.NewChapterWorkSetup
import kotlinx.coroutines.CoroutineScope
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Background translation as the app shows it. */
@Inject
@ContributesIntoSet(AppScope::class)
class TranslateChapterWorkPresentation(
    override val feature: EntryTranslateFeature,
    private val preferences: EntryTranslatePreferences,
    private val setups: EntryTranslateSetupController.Factory,
    private val newChapterSetups: NewChapterTranslationSetup.Factory,
) : ChapterWorkPresentation {
    override val order = 0

    override val icon: ImageVector = MaterialSymbols.Rounded.Translate

    override val queueTitle = MR.strings.label_translations_tab

    override val emptyQueue = MR.strings.information_no_translations

    override val pausedStatus = MR.strings.chapter_work_paused

    override val progressTitle = MR.strings.translate_notifier_title

    override val pausedTitle = MR.strings.translate_notifier_paused

    override val newChaptersTitle = MR.strings.translate_new_chapters

    override val downloadSetForNewChapters = MR.strings.entry_download_set_for_translate

    override val turnedOffForEntry: StringResource? = null

    override val turnedOffForEntries: StringResource? = null

    override val doneStatus = MR.strings.chapter_translation_translated

    override val queuedStatus = MR.strings.chapter_translation_queued

    override val workingStatus = MR.strings.chapter_translation_translating

    override val failedReason = MR.strings.chapter_translation_failed

    override val failedCount = MR.plurals.translations_failed

    override val resultWording = DownloadResultWording.Translations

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
        EntryChapterWorkWaiting.Charger -> MR.strings.chapter_work_waiting_for_charger
        EntryChapterWorkWaiting.Wifi -> platformPresentation.network.waitsForUnmeteredLabel
        EntryChapterWorkWaiting.Network -> MR.strings.waiting_for_network
    }

    override fun queueing(host: ChapterWorkHost): ChapterWorkQueueing =
        ChapterTranslationModel(host, feature, setups.create(host.scope))

    override fun newChaptersSetup(scope: CoroutineScope): NewChapterWorkSetup =
        NewChapterTranslationWorkSetup(newChapterSetups.create(scope))

    @Composable
    override fun downloadSettings(
        ownChoices: Preference.PreferenceItem.TextPreference,
    ): Preference.PreferenceGroup = Preference.PreferenceGroup(
        title = stringResource(MR.strings.pref_category_auto_translate),
        preferenceItems = listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.newChapters,
                title = stringResource(MR.strings.pref_translate_new),
                subtitle = stringResource(MR.strings.pref_new_chapters_default_summary),
            ),
            ownChoices,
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
                subtitleProvider = { value, entries ->
                    if (value == 0) {
                        entries[value]
                    } else {
                        stringResource(MR.strings.pref_translate_ahead_summary, entries[value].orEmpty())
                    }
                },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.onlyWhileCharging,
                title = stringResource(MR.strings.pref_chapter_work_only_while_charging),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.onlyOverWifi,
                title = stringResource(platformPresentation.network.chapterWorkOnlyOnUnmeteredLabel),
                subtitle = stringResource(MR.strings.pref_translate_only_over_wifi_summary),
            ),
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.pref_translate_info)),
        ),
    )
}
