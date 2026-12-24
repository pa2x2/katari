package app.katari.entry.ui.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.PluralsResource
import tachiyomi.domain.download.model.DownloadSharing
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How one kind of file, such as downloads, is said to be lost to other profiles, by how many files are deleted.
 *
 * @property toProfile names the one profile that loses them.
 * @property toAnyProfile only states the rule, for several profiles and where a locked one keeps the rest unsaid.
 */
@Immutable
class SharedLossWording(internal val toProfile: PluralsResource, internal val toAnyProfile: PluralsResource) {
    companion object {
        val Downloads = SharedLossWording(
            toProfile = MR.plurals.downloads_shared_with_profile,
            toAnyProfile = MR.plurals.downloads_shared_with_any_profile,
        )
    }
}

/**
 * Says in a question before [count] files of [titles] titles are deleted that other profiles lose them too; null where
 * none does. Never tells whether a locked profile has a title.
 */
@Composable
fun sharedLossText(sharing: DownloadSharing, wording: SharedLossWording, count: Int, titles: Int): String? = when {
    sharing.isNone -> null
    titles > 1 -> stringResource(MR.strings.deletion_reaches_any_profile)
    else -> sharing.onlyProfile?.let { pluralStringResource(wording.toProfile, count, it) }
        ?: pluralStringResource(wording.toAnyProfile, count)
}

/**
 * Says before [titles] titles leave the library that [staying] of their downloads stay for another profile, in the
 * words of [stayForProfile]; null where none do. Never tells whether a locked profile has a title.
 */
@Composable
fun stayingDownloadsText(
    sharing: DownloadSharing,
    staying: Int,
    titles: Int,
    stayForProfile: PluralsResource,
): String? = when {
    sharing.isNone -> null
    titles > 1 -> stringResource(MR.strings.shared_downloads_stay)
    else -> sharing.onlyProfile?.let { pluralStringResource(stayForProfile, staying, staying, it) }
        ?: stringResource(MR.strings.shared_downloads_stay)
}

private val DownloadSharing.isNone get() = profiles.isEmpty() && !anyLocked

private val DownloadSharing.onlyProfile get() = profiles.singleOrNull().takeUnless { anyLocked }
