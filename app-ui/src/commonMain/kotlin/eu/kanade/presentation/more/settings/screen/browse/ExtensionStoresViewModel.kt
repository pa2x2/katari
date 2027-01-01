package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.ConnectionProblem
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.connectionProblem
import app.katari.core.platform.network.repeatedCauses
import app.katari.domain.extension.interactor.AddExtensionStore
import app.katari.domain.extension.interactor.GetExtensionStores
import app.katari.domain.extension.interactor.RemoveExtensionStore
import app.katari.domain.extension.interactor.UpdateExtensionStores
import app.katari.domain.extension.model.ExtensionStore
import app.katari.missingextensions.otherdevices.libraryCountsByProfile
import app.katari.sync.client.extension.OtherDeviceExtensions
import app.katari.sync.client.kind.extension.RemovedStore
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.store.isServedBy
import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.source.repository.SourceRepository
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.connectionProblemMessage
import tachiyomi.i18n.platform.stringResource
import javax.net.ssl.SSLException
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ExtensionStoresViewModel(
    private val getExtensionStores: GetExtensionStores,
    private val addExtensionStore: AddExtensionStore,
    private val removeExtensionStore: RemoveExtensionStore,
    private val updateExtensionStores: UpdateExtensionStores,
    private val network: NetworkConnectivity,
    private val context: PlatformContext,
    private val extensions: ExtensionManagement,
    private val otherDevices: OtherDeviceExtensions,
    private val sourceRepository: SourceRepository,
) : ViewModel() {

    private val dialog = MutableStateFlow<ExtensionStoreDialog?>(null)

    val state: StateFlow<ExtensionStoreScreenState> = combine(
        getExtensionStores.subscribe(),
        dialog,
    ) { stores, dialog ->
        ExtensionStoreScreenState.Success(stores = stores, dialog = dialog)
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), ExtensionStoreScreenState.Loading)

    /**
     * Reads the store at [indexUrl] and adds it, or asks first when it doesn't sign its extensions.
     */
    fun createRepo(indexUrl: String) {
        val address = extensionStoreAddress(indexUrl)
        viewModelScope.launch {
            dialog.update {
                when (it) {
                    is ExtensionStoreDialog.Create -> it.copy(processing = true)
                    is ExtensionStoreDialog.Confirm -> it.copy(processing = true)
                    else -> it
                }
            }
            addExtensionStore.fetch(address)
                .onSuccess { store ->
                    if (store.signingKey == null) {
                        dialog.update { ExtensionStoreDialog.ConfirmUnsigned(store) }
                    } else {
                        add(store)
                    }
                }
                .onFailure { error ->
                    val message = storeProblemMessage(address, error)
                    dialog.update {
                        when (it) {
                            is ExtensionStoreDialog.Create -> it.copy(processing = false, errorMessage = message)
                            is ExtensionStoreDialog.Confirm -> it.copy(processing = false, errorMessage = message)
                            else -> it
                        }
                    }
                }
        }
    }

    /** Anything that answered and couldn't be read is no store. */
    private fun storeProblemMessage(address: String, error: Throwable): String {
        val host = address.toHttpUrlOrNull()?.host
        val connection = network.connectionProblem(error, requestedHost = host)
        return when {
            connection != null -> context.connectionProblemMessage(connection)
            // Also a site without https, which an address typed without it is tried with
            error.repeatedCauses().any { it is SSLException } ->
                context.connectionProblemMessage(ConnectionProblem.Unreachable(host))
            error is HttpException -> context.stringResource(MR.strings.extensionStoresScreen_addStore_nothingThere)
            else -> context.stringResource(MR.strings.extensionStoresScreen_addStore_notAStore)
        }
    }

    fun addUnsigned(store: ExtensionStore) {
        viewModelScope.launch { add(store) }
    }

    private suspend fun add(store: ExtensionStore) {
        addExtensionStore.add(store)
        dismissDialog()
    }

    /**
     * Refreshes information for each repository.
     */
    fun refreshRepos() {
        viewModelScope.launchIO {
            updateExtensionStores()
        }
    }

    /** Asks before deleting [store], saying what happens to the extensions only it vouches for. */
    fun askToDelete(store: ExtensionStore) {
        viewModelScope.launchIO {
            val otherStores = getExtensionStores.get().filter { it.indexUrl != store.indexUrl }
            val served = extensions.installed()
                .filter { extension -> extension.isServedBy(store) && otherStores.none(extension::isServedBy) }
            val counts = sourceRepository.getLibraryCountsBySource().first()
            showDialog(
                ExtensionStoreDialog.Delete(
                    store = store,
                    extensions = served,
                    titleCount = served.sumOf { it.libraryCountsByProfile(counts).values.sum() },
                    everywhere = otherDevices.removesStoresEverywhere(),
                ),
            )
        }
    }

    fun delete(request: ExtensionStoreDialog.Delete, uninstallExtensions: Boolean) {
        viewModelScope.launchIO {
            if (uninstallExtensions && request.everywhere) {
                otherDevices.removeEverywhere(
                    pkgNames = request.extensions.map { it.pkgName },
                    store = RemovedStore(request.store.indexUrl, request.store.name, request.store.signingKey),
                )
            }
            removeExtensionStore(request.store.indexUrl)
            if (uninstallExtensions) request.extensions.forEach(extensions::uninstall)
        }
    }

    fun addFromDeeplink(storeIndexUrl: String) {
        viewModelScope.launchIO {
            val alreadyExists = getExtensionStores.get().any { it.indexUrl == storeIndexUrl }
            dialog.update { ExtensionStoreDialog.Confirm(url = storeIndexUrl, alreadyExists = alreadyExists) }
        }
    }

    fun showDialog(dialog: ExtensionStoreDialog) {
        this.dialog.update { dialog }
    }

    fun dismissDialog() {
        dialog.update { null }
    }
}

sealed class ExtensionStoreDialog {
    data class Create(val processing: Boolean = false, val errorMessage: String? = null) : ExtensionStoreDialog()

    /** [extensions] are the installed ones that lose their updates with [store]. */
    data class Delete(
        val store: ExtensionStore,
        val extensions: List<Extension.Installed>,
        /** How many library titles, of all profiles, come from [extensions]. */
        val titleCount: Long,
        /** Whether the store goes on the person's other devices too, and uninstalling its extensions with it. */
        val everywhere: Boolean,
    ) : ExtensionStoreDialog()

    /** The store was read and doesn't sign its extensions, so adding it is the user's agreement to run them. */
    data class ConfirmUnsigned(val store: ExtensionStore) : ExtensionStoreDialog()
    data class Confirm(
        val url: String,
        val alreadyExists: Boolean = false,
        val processing: Boolean = false,
        val errorMessage: String? = null,
    ) : ExtensionStoreDialog()
}

sealed class ExtensionStoreScreenState {

    @Immutable
    data object Loading : ExtensionStoreScreenState()

    @Immutable
    data class Success(
        val stores: List<ExtensionStore>,
        val dialog: ExtensionStoreDialog? = null,
    ) : ExtensionStoreScreenState() {

        val isEmpty: Boolean
            get() = stores.isEmpty()
    }
}
