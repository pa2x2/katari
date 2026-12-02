package eu.kanade.presentation.more.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CheckCircle
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.Dns
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.feedback.GuidePageHeading
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SettingsRow
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.guide.SyncGuideAction
import app.katari.sync.ui.link.linkCodeEntryIcon
import app.katari.sync.ui.link.linkCodeEntryLabel
import app.katari.sync.ui.link.linkCodeEntryScreen
import app.katari.sync.ui.signin.SyncSignInScreen
import app.katari.sync.ui.status.SyncStatusState
import app.katari.sync.ui.status.icon
import app.katari.sync.ui.status.rememberSyncHeadline
import app.katari.sync.ui.status.rememberSyncStatus
import app.katari.sync.ui.status.syncHeadlineText
import app.katari.sync.ui.status.tone
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The guide's sync page, after permissions: what syncs and what stays, then the two ways in, which open the sign-in or
 * code screens and come back here. For someone who already uses Katari on another device ([linksAnotherDevice]) it asks
 * to link this one, without explaining sync again. Skip goes on without linking; once linked, the page shows the
 * account and the first download's progress, and the guide goes on while it runs.
 */
internal class SyncStep(statusState: SyncStatusState, private val linksAnotherDevice: Boolean) : OnboardingStep {

    private var linked by mutableStateOf(statusState.status.value?.link as? SyncStatus.Link.Linked)

    @Composable
    override fun heading(): GuidePageHeading {
        val link = linked
        return if (link == null && linksAnotherDevice) {
            GuidePageHeading(
                icon = MaterialSymbols.Rounded.Devices,
                heading = stringResource(MR.strings.onboarding_sync_link_heading),
                subtitle = stringResource(MR.strings.onboarding_sync_link_subtitle),
            )
        } else if (link == null) {
            GuidePageHeading(
                icon = MaterialSymbols.Rounded.Devices,
                heading = stringResource(MR.strings.onboarding_sync_heading, stringResource(MR.strings.app_name)),
                subtitle = stringResource(MR.strings.onboarding_sync_subtitle),
            )
        } else {
            GuidePageHeading(
                icon = MaterialSymbols.Rounded.CheckCircle,
                heading = stringResource(MR.strings.onboarding_sync_linked_heading),
                subtitle = link.accountName
                    ?.let { stringResource(MR.strings.onboarding_sync_linked_account, it, link.server.host) }
                    ?: link.server.host,
            )
        }
    }

    override val isComplete: Boolean
        get() = linked != null

    override val canSkip: Boolean
        get() = linked == null

    @Composable
    override fun Content() {
        val link = rememberSyncStatus()?.link
        LaunchedEffect(link) { linked = link as? SyncStatus.Link.Linked }

        if (link is SyncStatus.Link.Linked) LinkedStatus() else WaysIn()
    }

    @Composable
    private fun LinkedStatus() {
        val headline = rememberSyncHeadline() ?: return
        RowGroup {
            row {
                SettingsRow(
                    title = stringResource(MR.strings.sync_title),
                    subtitle = syncHeadlineText(headline),
                    subtitleTone = headline.tone(),
                    showsProgress = true,
                    icon = headline.icon(),
                )
            }
        }
    }

    @Composable
    private fun WaysIn() {
        val navigator = LocalNavigator.currentOrThrow
        Column {
            if (!linksAnotherDevice) {
                RowGroup {
                    row {
                        SettingsRow(
                            title = stringResource(MR.strings.sync_what_syncs_title),
                            subtitle = stringResource(MR.strings.sync_what_syncs),
                            icon = MaterialSymbols.Rounded.CheckCircle,
                        )
                    }
                    row {
                        SettingsRow(
                            title = stringResource(MR.strings.sync_what_stays_title),
                            subtitle = stringResource(MR.strings.sync_what_stays),
                            icon = platformPresentation.thisDeviceIcon,
                        )
                    }
                }
                RowGroupGap()
            }
            RowGroup {
                row {
                    SettingsRow(
                        title = stringResource(linkCodeEntryLabel),
                        subtitle = stringResource(MR.strings.onboarding_sync_code_summary),
                        icon = linkCodeEntryIcon,
                        opensPage = true,
                        onClick = { navigator.push(linkCodeEntryScreen()) },
                    )
                }
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.sync_action_sign_in_with_address),
                        subtitle = stringResource(
                            if (linksAnotherDevice) {
                                MR.strings.onboarding_sync_sign_in_account_summary
                            } else {
                                MR.strings.onboarding_sync_sign_in_summary
                            },
                        ),
                        icon = MaterialSymbols.Rounded.Dns,
                        opensPage = true,
                        onClick = { navigator.push(SyncSignInScreen()) },
                    )
                }
            }
            SyncGuideAction(stringResource(MR.strings.onboarding_sync_no_server), SyncGuide.SERVER)
        }
    }
}
