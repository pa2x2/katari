package tachiyomi.i18n.platform

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.ConnectionProblem
import tachiyomi.i18n.*

/** The words for [problem], the same wherever a request can fail. */
fun PlatformContext.connectionProblemMessage(problem: ConnectionProblem): String = when (problem) {
    ConnectionProblem.Offline -> stringResource(MR.strings.exception_offline)
    ConnectionProblem.TimedOut -> stringResource(MR.strings.exception_source_timed_out)
    is ConnectionProblem.Unreachable -> problem.host?.let { stringResource(MR.strings.exception_unknown_host, it) }
        ?: stringResource(MR.strings.exception_server_unreachable)
}
