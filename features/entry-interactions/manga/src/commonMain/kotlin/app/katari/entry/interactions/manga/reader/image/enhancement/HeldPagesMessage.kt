package app.katari.entry.interactions.manga.reader.image.enhancement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.enhancement.ui.status.ImageEnhancementDisclosureDialog
import app.katari.enhancement.ui.status.ImageEnhancementHold
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.feedback.ScreenMessages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before the first page goes to a server, and tells, with a way to retry, when the server didn't answer and pages
 * show as they are.
 */
@Composable
internal fun HeldPagesMessage(enhancement: ReaderPageEnhancement, messages: ScreenMessages) {
    val holds = enhancement.holds
    ImageEnhancementDisclosureDialog(holds)
    val hold by holds.hold.collectAsState()
    val unreachable = hold as? ImageEnhancementHold.Unreachable ?: return
    val message =
        stringResource(MR.strings.image_enhancement_server_unreachable, stringResource(unreachable.provider.name))
    val retry = stringResource(MR.strings.action_retry)
    LaunchedEffect(unreachable) {
        messages.show(message, long = true, action = MessageAction(retry) { holds.retry() })
    }
}
