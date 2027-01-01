package eu.kanade.presentation.more.settings.screen.animeplayer

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.language.api.name.displayName
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.subtitlesearch.api.SubtitleSearch
import app.katari.subtitlesearch.api.account.SubtitleAccountState
import app.katari.subtitlesearch.api.account.SubtitleSignInResult
import app.katari.subtitlesearch.api.service.DailyDownloads
import app.katari.subtitlesearch.api.service.SubtitleService
import app.katari.subtitlesearch.ui.account.SubtitleSignInFields
import app.katari.subtitlesearch.ui.account.rememberSubtitleSignIn
import app.katari.subtitlesearch.ui.account.signInFilled
import app.katari.subtitlesearch.ui.language.SubtitleLanguagesDialog
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.core.common.preference.Preference as PreferenceData
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/**
 * The anime player's page for finding subtitles online: whether the player offers it, each service with what it sends
 * where and its account, the languages searched in, and whether machine-translated subtitles show.
 */
class SettingsOnlineSubtitlesScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.subtitle_search_title

    @Composable
    override fun getPreferences(): List<Preference> {
        val search = LocalAppUiGraph.current.subtitleSearch
        val preferences = search.preferences
        val findsOnline by preferences.findOnline.collectPreferenceAsState()
        val languages by search.languages.collectAsState(emptyList())
        val scope = rememberCoroutineScope()
        val uriHandler = LocalUriHandler.current
        var choosingLanguages by rememberSaveable { mutableStateOf(false) }
        var signingInTo by rememberSaveable { mutableStateOf<String?>(null) }

        if (choosingLanguages) {
            SubtitleLanguagesDialog(
                languages = languages,
                offered = search.offeredLanguages,
                onDismissRequest = { choosingLanguages = false },
                onDone = { picked ->
                    scope.launch { search.setLanguages(picked) }
                    choosingLanguages = false
                },
            )
        }
        search.services.firstOrNull { it.id.value == signingInTo }?.let { service ->
            SignInDialog(service = service, onDismissRequest = { signingInTo = null })
        }

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_subtitle_search_finding),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.findOnline,
                        title = stringResource(MR.strings.pref_subtitle_search_find_online),
                        subtitle = stringResource(MR.strings.pref_subtitle_search_find_online_summary),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_subtitle_search_services),
                visible = findsOnline,
                preferenceItems = search.services.flatMap { service ->
                    serviceRows(service, search, onSignIn = { signingInTo = service.id.value })
                },
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_subtitle_search_search),
                visible = findsOnline,
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.languages),
                        subtitle = languages.map { it.displayName() }.joinToNames(),
                        storedPreference = preferences.languages,
                        onClick = { choosingLanguages = true },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = preferences.machineTranslated,
                        title = stringResource(MR.strings.pref_subtitle_search_machine_translated),
                        subtitle = stringResource(MR.strings.pref_subtitle_search_machine_translated_summary),
                    ),
                ) + search.services.map { service ->
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.subtitle_search_credit, service.credit.name),
                        onClick = { uriHandler.openUri(service.credit.url) },
                    )
                },
            ),
        )
    }
}

/** A service's switch, with what searching sends it, and its account while it is searched with. */
@Composable
private fun serviceRows(
    service: SubtitleService,
    search: SubtitleSearch,
    onSignIn: () -> Unit,
): List<Preference.PreferenceItem<out Any, out Any>> {
    val switch = search.preferences.searchesWith(service.id)
    val searched by switch.collectPreferenceAsState()
    val account = service.account ?: return listOf(serviceSwitch(service, switch))
    val state = account.state.collectAsState().value
    val downloads = service.downloads.collectAsState().value?.let { dailyDownloads(it) }
    val scope = rememberCoroutineScope()
    val accountButton: @Composable (String, () -> Unit) -> Unit = { label, onClick ->
        Button(label = label, onClick = onClick, style = ButtonStyle.Tonal, size = ButtonSize.Small)
    }
    return listOf(
        serviceSwitch(service, switch),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.pref_subtitle_search_account, service.name),
            subtitle = when (state) {
                SubtitleAccountState.Unavailable ->
                    platformPresentation.subtitleAccountUnavailableNote?.let { stringResource(it) }
                SubtitleAccountState.SignedOut ->
                    listOfNotNull(stringResource(MR.strings.pref_subtitle_search_not_signed_in), downloads)
                        .joinToLine()
                is SubtitleAccountState.SignedIn ->
                    listOfNotNull(stringResource(MR.strings.subtitle_search_signed_in_as, state.username), downloads)
                        .joinToLine()
            },
            visible = searched,
            widget = when (state) {
                SubtitleAccountState.Unavailable -> null
                SubtitleAccountState.SignedOut -> {
                    { accountButton(stringResource(MR.strings.action_sign_in), onSignIn) }
                }
                is SubtitleAccountState.SignedIn -> {
                    {
                        accountButton(stringResource(MR.strings.action_sign_out)) {
                            scope.launch { account.signOut() }
                        }
                    }
                }
            },
        ),
    )
}

@Composable
private fun serviceSwitch(service: SubtitleService, switch: PreferenceData<Boolean>) =
    Preference.PreferenceItem.SwitchPreference(
        preference = switch,
        title = service.name,
        subtitle = stringResource(service.summary),
    )

/** How many downloads a day the account gets, and how many are left today once the service said. */
@Composable
private fun dailyDownloads(downloads: DailyDownloads): String = when (val left = downloads.left) {
    null -> pluralStringResource(MR.plurals.subtitle_search_downloads_a_day, downloads.perDay, downloads.perDay)
    else -> pluralStringResource(MR.plurals.subtitle_search_downloads_left, left, left, downloads.perDay)
}

/** Signs in to [service]'s account, closing once it does. */
@Composable
private fun SignInDialog(service: SubtitleService, onDismissRequest: () -> Unit) {
    val account = service.account ?: return
    val signIn = rememberSubtitleSignIn(account)
    val username = rememberTextFieldState()
    val password = rememberTextFieldState()
    LaunchedEffect(signIn.result) {
        if (signIn.result == SubtitleSignInResult.SignedIn) onDismissRequest()
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sign_in_to, service.name),
        confirm = DialogAction(
            label = stringResource(MR.strings.action_sign_in),
            onClick = { signIn.signIn(username.text.toString().trim(), password.text.toString()) },
            enabled = !signIn.working && signInFilled(username, password),
            loading = signIn.working,
        ),
        dismiss = DialogAction(label = stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) {
        SubtitleSignInFields(service, signIn, username, password)
    }
}

/**
 * What the row opening the page says: the services searched with and the account signed in to, such as "OpenSubtitles
 * · Signed in as frieren_fan"; Off while the player doesn't find subtitles online.
 */
@Composable
internal fun onlineSubtitlesSummary(): String {
    val search = LocalAppUiGraph.current.subtitleSearch
    val services = search.searchedServices.collectAsState(emptyList()).value
    if (services.isEmpty()) return stringResource(MR.strings.off)
    return services.map { service ->
        val signedIn = service.account?.state?.collectAsState()?.value as? SubtitleAccountState.SignedIn
        listOfNotNull(
            service.name,
            signedIn?.let { stringResource(MR.strings.subtitle_search_signed_in_as, it.username) },
        ).joinToLine()
    }.joinToLine()
}
