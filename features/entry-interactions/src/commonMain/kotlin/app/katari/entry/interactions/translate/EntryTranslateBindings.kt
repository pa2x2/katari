package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeatures
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.runtime.EntryInteractions
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.translation.api.host.TranslationHostActions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@ContributesTo(AppScope::class)
@BindingContainer
object EntryTranslateBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun handler(
        interactions: EntryInteractions,
        languages: EntryTranslationLanguagesFeature,
        preferences: EntryTranslatePreferences,
        hostActions: () -> TranslationHostActions,
    ): EntryTranslateWorkHandler = EntryTranslateWorkHandler(
        translate = interactions.translate,
        languages = languages,
        preferences = preferences,
        usesNetwork = { hostActions().usesNetwork(it) },
    )

    @Provides
    @IntoSet
    internal fun workHandler(handler: EntryTranslateWorkHandler): EntryChapterWorkHandler = handler

    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(
        features: EntryChapterWorkFeatures,
        handler: EntryTranslateWorkHandler,
    ): EntryTranslateFeature =
        DefaultEntryTranslateFeature(features.of(EntryTranslateFeature.KIND), handler)
}
