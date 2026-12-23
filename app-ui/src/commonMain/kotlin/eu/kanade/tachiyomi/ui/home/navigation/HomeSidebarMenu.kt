package eu.kanade.tachiyomi.ui.home.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.icons.materialsymbols.rounded.CheckCircle
import app.katari.icons.materialsymbols.rounded.CloudSync
import app.katari.icons.materialsymbols.rounded.DownloadDone
import app.katari.icons.materialsymbols.rounded.Eyeglasses2
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Keyboard
import app.katari.icons.materialsymbols.rounded.Person
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.menu.CheckMenuItem
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.navigation.SidebarScope
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.theme.ContentTone
import app.katari.profiles.ui.components.ProfileAvatar
import app.katari.profiles.ui.switcher.ProfileSwitcher
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * The menu of the sidebar's foot, holding what More holds on a phone besides its pages: the profiles to switch to, the
 * active one ticked and locked ones marked, and their management; the downloaded-only and incognito switches; then
 * Sync, the keyboard shortcuts, help and About.
 */
@Composable
internal fun SidebarScope.HomeSidebarMenu(
    switcher: ProfileSwitcher,
    navigator: Navigator,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
) {
    val graph = LocalAppUiGraph.current
    val downloadedOnlyPreference = graph.libraryPreferences.downloadedOnly
    val incognitoPreference = graph.incognitoPreferences.incognitoMode
    val downloadedOnly by downloadedOnlyPreference.collectAsState()
    val incognito by incognitoPreference.collectAsState()
    val uriHandler = LocalUriHandler.current
    val showShortcuts = LocalKeyboardShortcuts.current?.let { it::showList }
    // Wide, as its switches carry a box beside their names
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, wide = true) {
        switcher.profiles.forEach { profile ->
            val active = profile.id == switcher.activeProfile.id
            val locked = !active && switcher.isLocked(profile)
            DropdownMenuItem(
                label = profile.name,
                onClick = {
                    if (!active) endSelection()
                    switcher.select(profile)
                },
                supportingLabel = when {
                    active -> stringResource(MR.strings.profiles_active)
                    locked -> stringResource(MR.strings.profiles_locked)
                    else -> null
                },
                leading = { ProfileAvatar(colorSeed = profile.colorSeed, size = AvatarSize.Icon, isLocked = locked) },
                trailing = if (active) {
                    { Icon(MaterialSymbols.Rounded.CheckCircle, contentDescription = null, tone = ContentTone.Primary) }
                } else {
                    null
                },
                selected = active,
            )
        }
        DropdownMenuItem(
            label = stringResource(MR.strings.profiles_manage),
            onClick = {
                endSelection()
                switcher.manage()
            },
            icon = MaterialSymbols.Rounded.Person,
        )
        DropdownMenuDivider()
        CheckMenuItem(
            label = stringResource(MR.strings.label_downloaded_only),
            checked = downloadedOnly,
            onCheckedChange = downloadedOnlyPreference::set,
            icon = MaterialSymbols.Rounded.DownloadDone,
        )
        CheckMenuItem(
            label = stringResource(MR.strings.pref_incognito_mode),
            checked = incognito,
            onCheckedChange = incognitoPreference::set,
            icon = MaterialSymbols.Rounded.Eyeglasses2,
            supportingLabel = stringResource(MR.strings.pref_incognito_mode_summary),
        )
        DropdownMenuDivider()
        DropdownMenuItem(
            label = stringResource(MR.strings.sync_title),
            onClick = {
                endSelection()
                openSyncFromRoot(navigator)
            },
            icon = MaterialSymbols.Rounded.CloudSync,
        )
        if (showShortcuts != null) {
            DropdownMenuItem(
                label = stringResource(MR.strings.keyboard_shortcuts),
                onClick = showShortcuts,
                icon = MaterialSymbols.Rounded.Keyboard,
            )
        }
        DropdownMenuItem(
            label = stringResource(MR.strings.label_help),
            onClick = { uriHandler.openUri(Constants.URL_HELP) },
            icon = MaterialSymbols.AutoMirroredRounded.Help,
        )
        DropdownMenuItem(
            label = stringResource(MR.strings.pref_category_about),
            onClick = {
                endSelection()
                openFromRoot(
                    navigator = navigator,
                    page = { SettingsScreen(SettingsScreen.Destination.About) },
                    isOpen = { (it as? SettingsScreen)?.opensAt(SettingsScreen.Destination.About) == true },
                )
            },
            icon = MaterialSymbols.Rounded.Info,
        )
    }
}
