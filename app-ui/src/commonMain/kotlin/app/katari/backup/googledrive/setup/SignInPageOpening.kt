package app.katari.backup.googledrive.setup

import androidx.compose.runtime.Composable

/** Where the page a sign-in code is entered on can be opened. */
internal enum class SignInPageOpening {
    Here,

    /** Here, or on a phone that scans a QR code. */
    HereOrPhone,

    /** On a phone only: a TV has no browser. */
    Phone,
}

@Composable
internal expect fun signInPageOpening(): SignInPageOpening
