package app.katari.entry.interactions.image

import coil3.ComponentRegistry

/** The entry types' decoders and fetchers, such as for a reader's pages, which the app's image loader installs. */
fun interface EntryImageComponents {
    fun installInto(components: ComponentRegistry.Builder)
}
