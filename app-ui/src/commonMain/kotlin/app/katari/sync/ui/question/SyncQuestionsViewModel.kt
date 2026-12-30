package app.katari.sync.ui.question

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.account.AccountCall
import app.katari.sync.client.account.SyncAccount
import app.katari.sync.client.kind.question.ProfileDeletionAnswer
import app.katari.sync.client.question.Question
import app.katari.sync.client.question.Questions
import app.katari.sync.protocol.device.DeviceId
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.data.ActiveProfileProvider

/**
 * Needs your answer (D018, D029): every open question with what it names resolved, and the answers, each a change
 * like any edit that settles the question on every device once synced. Devices are named from the account's list,
 * read once as the screen opens; without the server they are named generically.
 *
 * Letting a profile or titles go waits out an undo window first: the question is hidden meanwhile, and nothing is
 * written, so nothing reaches the server, until the window passes.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class SyncQuestionsViewModel(
    private val questions: Questions,
    private val names: QuestionNames,
    private val account: SyncAccount,
    activeProfile: ActiveProfileProvider,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    private val devices = MutableStateFlow<Map<DeviceId, String>>(emptyMap())

    /** The subjects of the questions whose removal waits out its undo window. */
    private val removing = MutableStateFlow<Set<Any>>(emptySet())

    private val finished = Channel<Unit>(Channel.CONFLATED)

    /** Null until first read. */
    val open: StateFlow<List<NamedQuestion>?> = combine(
        questions.open(),
        devices,
        activeProfile.activeProfileIdFlow,
        removing,
    ) { open, devices, activeProfileId, removing ->
        val shown = open.filterNot { it.subject in removing }
        names.name(shown, devices, account.thisDevice(), activeProfileId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), null)

    /** Hears once an answer settled the last open question, so the screen goes back to where it came from. */
    val allAnswered: Flow<Unit> = finished.receiveAsFlow()

    init {
        viewModelScope.launchIO {
            (account.devices() as? AccountCall.Done)?.let { listed ->
                devices.value = listed.value.associate { it.id to it.device.description.name }
            }
        }
    }

    fun keepMigration(question: NamedQuestion.Migration, target: String) {
        viewModelScope.launchIO {
            questions.keepMigration(question.question.from, target)
            answered()
        }
    }

    fun keepNotes(question: NamedQuestion.Notes, notes: String) {
        viewModelScope.launchIO {
            questions.keepNotes(question.question.entryKey, notes)
            answered()
        }
    }

    fun keepProfile(question: NamedQuestion.ProfileDeletion) {
        viewModelScope.launchIO {
            questions.answerProfileDeletion(question.question.profileUuid, ProfileDeletionAnswer.KEEP)
            answered()
        }
    }

    fun keepRemoved(question: NamedQuestion.LargeRemoval) {
        viewModelScope.launchIO {
            questions.answerRemoval(question.question, keep = true)
            answered()
        }
    }

    /** Hides [question] while its removal can be undone; [undoRemoval] or [remove] then settles it. */
    fun startRemoval(question: NamedQuestion) {
        removing.update { it + question.question.subject }
    }

    fun undoRemoval(question: NamedQuestion) {
        removing.update { it - question.question.subject }
    }

    /**
     * Removes what [question] asks about once its undo window passed, also when the screen closes first: leaving
     * without undoing accepts it, so the answer is written beyond this screen's life.
     */
    fun remove(question: NamedQuestion) {
        appScope.launchIO {
            when (val asked = question.question) {
                is Question.ProfileDeletion ->
                    questions.answerProfileDeletion(asked.profileUuid, ProfileDeletionAnswer.DELETE)
                is Question.LargeRemoval -> questions.answerRemoval(asked, keep = false)
                is Question.Migration, is Question.Notes -> Unit
            }
            // Hidden until answered, so the card doesn't show again meanwhile
            removing.update { it - question.question.subject }
            answered()
        }
    }

    private suspend fun answered() {
        if (questions.open().first().isEmpty()) finished.send(Unit)
    }

    private companion object {
        const val STOP_AFTER_MILLIS = 5_000L
    }
}
