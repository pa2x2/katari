package app.katari.entry.interactions.enhance

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeatures
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.runtime.EntryInteractions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@ContributesTo(AppScope::class)
@BindingContainer
object EntryEnhanceBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun handler(
        interactions: EntryInteractions,
        preferences: EntryEnhancePreferences,
        catalog: () -> EnhancementCatalog,
    ): EntryEnhanceWorkHandler = EntryEnhanceWorkHandler(interactions.enhance, preferences, catalog)

    @Provides
    @IntoSet
    internal fun workHandler(handler: EntryEnhanceWorkHandler): EntryChapterWorkHandler = handler

    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(features: EntryChapterWorkFeatures, interactions: EntryInteractions): EntryEnhanceFeature =
        DefaultEntryEnhanceFeature(features.of(EntryEnhanceFeature.KIND), interactions.enhance)
}
