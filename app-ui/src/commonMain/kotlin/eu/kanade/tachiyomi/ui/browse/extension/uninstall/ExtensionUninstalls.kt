package eu.kanade.tachiyomi.ui.browse.extension.uninstall

import app.katari.sync.client.extension.OtherDeviceExtensions
import dev.zacsweers.metro.Inject
import eu.kanade.domain.extension.usage.libraryCountsByProfile
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.ExtensionSystemPackages
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.source.repository.SourceRepository

/**
 * Uninstalls extensions from the screen that holds this, after [question] where there is something to ask: whether to
 * uninstall them at all, as library titles come from them or nothing else asks, and whether they are to go on the
 * person's other devices too.
 */
@Inject
class ExtensionUninstalls(
    private val extensions: ExtensionManagement,
    private val sourceRepository: SourceRepository,
    private val profileProvider: ActiveProfileProvider,
    private val otherDevices: OtherDeviceExtensions,
    private val systemPackages: ExtensionSystemPackages? = null,
) {
    private val _question = MutableStateFlow<UninstallQuestion?>(null)

    /** What [ExtensionUninstallDialog] asks now. */
    val question: StateFlow<UninstallQuestion?> = _question.asStateFlow()

    /** [agreed] when the person already chose to uninstall in a dialog, so that alone isn't asked again. */
    suspend fun start(chosen: List<Extension.Installed>, agreed: Boolean = false) {
        if (chosen.isEmpty()) return
        val counts = sourceRepository.getLibraryCountsBySource().first()
        val openProfileId = profileProvider.activeProfileId
        val question = UninstallQuestion(
            extensions = chosen,
            titleCount = chosen.sumOf { it.libraryCountsByProfile(counts).values.sum() }.toInt(),
            migratableSources = (chosen.singleOrNull() as? Extension.Loaded)?.sources.orEmpty()
                .map { it.id }
                .filter { openProfileId in counts[it].orEmpty() },
            otherDevices = otherDevices.devicesWith(chosen.map { it.pkgName }),
        )
        val asksElsewhere = agreed || chosen.all { systemPackages?.asksBeforeUninstall(it) == true }
        if (question.titleCount > 0 || question.otherDevices.isNotEmpty() || !asksElsewhere) {
            _question.value = question
        } else {
            chosen.forEach(extensions::uninstall)
        }
    }

    suspend fun uninstall(question: UninstallQuestion, everywhere: Boolean) {
        dismiss()
        if (everywhere) otherDevices.removeEverywhere(question.extensions.map { it.pkgName })
        question.extensions.forEach(extensions::uninstall)
    }

    fun dismiss() {
        _question.value = null
    }
}

data class UninstallQuestion(
    val extensions: List<Extension.Installed>,
    /** How many library titles, of all profiles, come from [extensions]. */
    val titleCount: Int,
    /**
     * The sources the open profile has titles from, which it can migrate first. Only for a single extension: several
     * are chosen to be removed, not to be replaced one by one.
     */
    val migratableSources: List<Long>,
    /** The names of the other devices they can go on too. */
    val otherDevices: List<String>,
)
