package eu.kanade.presentation.crash

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.InfoScreen
import app.katari.presentation.kit.feedback.PageArt
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.screen.debug.logDumpLabel
import eu.kanade.presentation.more.settings.screen.debug.rememberLogDump
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun CrashScreen(
    exception: Throwable?,
    onRestartClick: () -> Unit,
) {
    val dumpLogs = rememberLogDump(exception)

    InfoScreen(
        art = PageArt.Mascot(PonPose.Error),
        headingText = stringResource(MR.strings.crash_screen_title),
        subtitleText = stringResource(MR.strings.crash_screen_report_description, stringResource(MR.strings.app_name)),
        acceptText = stringResource(LocalAppUiGraph.current.deviceDiagnostics.logDumpLabel),
        onAcceptClick = dumpLogs,
        rejectText = stringResource(MR.strings.crash_screen_restart_application),
        onRejectClick = onRestartClick,
    ) {
        RowGroup(
            rows = listOf {
                ControlRow {
                    Text(text = exception.toString(), role = TextRole.Code, tone = ContentTone.Secondary)
                }
            },
        )
    }
}
