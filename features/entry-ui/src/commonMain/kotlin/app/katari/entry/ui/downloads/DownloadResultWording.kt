package app.katari.entry.ui.downloads

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/**
 * How questions word deleting one kind of result kept with downloaded chapters. The plurals count the chapters.
 *
 * @property deleteOf asks about the results of one chapter, which it names.
 * @property consequence says that the downloads stay and what making the results again costs.
 * @property ofOneDeletedToo says that a download takes its results along, and [deletedToo] that several do.
 */
@Immutable
class DownloadResultWording(
    internal val deleteOf: StringResource,
    internal val deleteSeveral: PluralsResource,
    internal val consequence: PluralsResource,
    internal val sharedLoss: SharedLossWording,
    val ofOneDeletedToo: StringResource,
    val deletedToo: PluralsResource,
) {
    companion object {
        val Translations = DownloadResultWording(
            deleteOf = MR.strings.delete_translation_of,
            deleteSeveral = MR.plurals.delete_translations_question,
            consequence = MR.plurals.deleting_translations_keeps_downloads,
            sharedLoss = SharedLossWording(
                toProfile = MR.plurals.translations_shared_with_profile,
                toAnyProfile = MR.plurals.translations_shared_with_any_profile,
            ),
            ofOneDeletedToo = MR.strings.translation_is_deleted_too,
            deletedToo = MR.plurals.translations_are_deleted_too,
        )

        val EnhancedPages = DownloadResultWording(
            deleteOf = MR.strings.delete_enhanced_pages_of,
            deleteSeveral = MR.plurals.delete_enhanced_pages_question,
            consequence = MR.plurals.deleting_enhanced_pages_keeps_downloads,
            sharedLoss = SharedLossWording(
                toProfile = MR.plurals.enhanced_pages_shared_with_profile,
                toAnyProfile = MR.plurals.enhanced_pages_shared_with_any_profile,
            ),
            ofOneDeletedToo = MR.strings.enhanced_pages_of_one_are_deleted_too,
            deletedToo = MR.plurals.enhanced_pages_are_deleted_too,
        )
    }
}
