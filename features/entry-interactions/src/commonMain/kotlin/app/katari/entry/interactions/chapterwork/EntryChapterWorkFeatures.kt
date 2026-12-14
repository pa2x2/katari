package app.katari.entry.interactions.chapterwork

/** Each registered kind's queue feature. */
internal class EntryChapterWorkFeatures(val all: List<DefaultEntryChapterWorkFeature>) {
    private val byKind = all.associateBy { it.kind }

    fun of(kind: EntryChapterWorkKind): DefaultEntryChapterWorkFeature =
        byKind[kind] ?: error("No chapter work handler is registered for ${kind.id}")
}
