package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.model.LibraryItem

/** The title read last, which faces out on the library's shelf; null while none has been read. */
internal fun List<LibraryItem>.lastRead(): LibraryItem? =
    filter { (it.lastRead ?: 0L) > 0L }.maxByOrNull { it.lastRead ?: 0L }

/** A page's titles as its shelf shows them: [lastRead] comes first, among the pinned ones if it is one of them. */
internal fun List<LibraryItem>.inShelfOrder(): List<LibraryItem> {
    val facing = lastRead() ?: return this
    val (pinned, others) = partition(LibraryItem::isPinned)
    return if (facing.isPinned) listOf(facing) + (pinned - facing) + others else pinned + facing + (others - facing)
}
