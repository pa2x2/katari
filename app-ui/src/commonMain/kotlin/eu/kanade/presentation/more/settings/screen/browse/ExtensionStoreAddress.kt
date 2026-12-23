package eu.kanade.presentation.more.settings.screen.browse

/** The address meant by [typed], which people often leave the `https://` off. */
internal fun extensionStoreAddress(typed: String): String {
    val address = typed.trim()
    return if ("://" in address) address else "https://$address"
}
