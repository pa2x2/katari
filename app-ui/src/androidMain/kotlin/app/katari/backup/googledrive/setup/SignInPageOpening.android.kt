package app.katari.backup.googledrive.setup

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.focus.workedByRemote

@Composable
internal actual fun signInPageOpening(): SignInPageOpening =
    if (workedByRemote()) SignInPageOpening.Phone else SignInPageOpening.Here
