package app.katari.translation.provider.server

import dev.icerock.moko.resources.StringResource

/** How a [SecretStore] is named to the person whose keys and passwords it keeps. */
class SecretStoreTexts(
    /** On a server's setup screen: where its key is kept. */
    val serverKeyNote: StringResource,
    /** Under a sign-in the app repeats by itself each day: where the password for it is kept. */
    val passwordNote: StringResource,
    /** Why a sign-in isn't offered while the store isn't there; null where it always is. */
    val unavailableNote: StringResource?,
    /** Sync's status while its sign-in can't be read. */
    val syncSignInUnreadable: StringResource,
    val syncSignInUnreadableHelp: StringResource,
    /** Reads it again now, which may ask the person to unlock the store. */
    val readAgain: StringResource,
)
