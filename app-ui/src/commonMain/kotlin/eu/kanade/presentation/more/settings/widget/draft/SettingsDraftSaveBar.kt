package eu.kanade.presentation.more.settings.widget.draft

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.navigation.BottomActionBar
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Shown while a settings screen holds edits that are not stored yet, offering to store or drop them. */
@Composable
fun SettingsDraftSaveBar(
    visible: Boolean,
    saveEnabled: Boolean,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = KatariTheme.motion
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(motion.move()) { it } + fadeIn(motion.fade()),
        exit = slideOutVertically(motion.move()) { it } + fadeOut(motion.fade()),
        modifier = modifier,
    ) {
        BottomActionBar(
            message = stringResource(MR.strings.settings_draft_unsaved_changes),
            actions = listOf(
                ScreenAction(stringResource(MR.strings.action_discard), onDiscard, ButtonStyle.Text),
                ScreenAction(stringResource(MR.strings.action_save), onSave, enabled = saveEnabled),
            ),
        )
    }
}
