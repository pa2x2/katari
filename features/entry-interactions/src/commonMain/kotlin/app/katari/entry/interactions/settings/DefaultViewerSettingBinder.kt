package app.katari.entry.interactions.settings

import app.katari.entry.viewer.settings.ResolvedViewerSetting
import app.katari.entry.viewer.settings.SourceSuggestions
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.ViewerSettingEntryBinder
import app.katari.entry.viewer.settings.ViewerSettingId
import app.katari.entry.viewer.settings.ViewerSettingOverride
import app.katari.entry.viewer.settings.ViewerSettingOverrideRepository
import app.katari.entry.viewer.settings.ViewerSettingScope
import app.katari.entry.viewer.settings.ViewerSettingSource
import app.katari.entry.viewer.settings.ViewerSourceSuggestions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * [shownAs] is the title an entry shows as, whose values its series' settings are kept for and whose [sourceSuggestions]
 * they follow.
 */
internal class DefaultViewerSettingBinder(
    private val overrideRepository: ViewerSettingOverrideRepository,
    private val scope: CoroutineScope,
    private val shownAs: suspend (entryId: Long) -> Long,
    private val sourceSuggestions: ViewerSourceSuggestions,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewerSettingBinder {
    override fun <T> bind(definition: ViewerSettingDefinition<T>): ViewerSettingBinding<T> =
        DefaultViewerSettingBinding(
            definition = definition,
            entryId = null,
            initialOverride = null,
            initialSuggestions = NO_SUGGESTIONS,
            overrideRepository = overrideRepository,
            sourceSuggestions = sourceSuggestions,
            scope = scope,
            now = now,
        )

    override suspend fun initializeEntry(entryId: Long): ViewerSettingEntryBinder {
        val series = shownAs(entryId)
        return DefaultViewerSettingEntryBinder(
            entryId = series,
            initialOverrides = overrideRepository.getByEntryId(series).associateBy(ViewerSettingOverride::settingId),
            initialSuggestions = sourceSuggestions.observe(series).first(),
            overrideRepository = overrideRepository,
            sourceSuggestions = sourceSuggestions,
            scope = scope,
            now = now,
        )
    }

    override suspend fun <T> resolve(
        definition: ViewerSettingDefinition<T>,
        entryId: Long?,
    ): ResolvedViewerSetting<T> {
        val override = getOverride(definition, entryId)
        val suggestions = if (definition.followsSuggestions && entryId != null) {
            sourceSuggestions.observe(shownAs(entryId)).first()
        } else {
            NO_SUGGESTIONS
        }
        return resolve(
            definition = definition,
            profileValue = definition.profilePreference.get().takeIf { definition.profilePreference.isSet() },
            override = override,
            suggestions = suggestions,
        )
    }

    private suspend fun <T> getOverride(
        definition: ViewerSettingDefinition<T>,
        entryId: Long?,
    ): ViewerSettingOverride? {
        return when {
            definition.scope != ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE -> null
            entryId == null -> null
            else -> overrideRepository.get(shownAs(entryId), definition.id)
        }
    }
}

private class DefaultViewerSettingEntryBinder(
    override val entryId: Long,
    private val initialOverrides: Map<ViewerSettingId, ViewerSettingOverride>,
    private val initialSuggestions: SourceSuggestions,
    private val overrideRepository: ViewerSettingOverrideRepository,
    private val sourceSuggestions: ViewerSourceSuggestions,
    private val scope: CoroutineScope,
    private val now: () -> Long,
) : ViewerSettingEntryBinder {
    override fun <T> bind(definition: ViewerSettingDefinition<T>): ViewerSettingBinding<T> {
        return DefaultViewerSettingBinding(
            definition = definition,
            entryId = entryId,
            initialOverride = initialOverrides[definition.id]
                .takeIf { definition.scope == ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE },
            initialSuggestions = initialSuggestions,
            overrideRepository = overrideRepository,
            sourceSuggestions = sourceSuggestions,
            scope = scope,
            now = now,
        )
    }
}

private class DefaultViewerSettingBinding<T>(
    override val definition: ViewerSettingDefinition<T>,
    override val entryId: Long?,
    initialOverride: ViewerSettingOverride?,
    initialSuggestions: SourceSuggestions,
    private val overrideRepository: ViewerSettingOverrideRepository,
    sourceSuggestions: ViewerSourceSuggestions,
    scope: CoroutineScope,
    private val now: () -> Long,
) : ViewerSettingBinding<T> {
    private val profileValues = definition.profilePreference.changes()
        .onStart { emit(definition.profilePreference.get()) }
        .map { value -> ProfileLayer(value.takeIf { definition.profilePreference.isSet() }) }

    private val overrides = when {
        definition.scope != ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE -> flowOf(null)
        entryId == null -> flowOf(null)
        else -> overrideRepository.observe(entryId, definition.id)
    }

    private val suggestions = if (definition.followsSuggestions && entryId != null) {
        sourceSuggestions.observe(entryId)
    } else {
        flowOf(NO_SUGGESTIONS)
    }

    override val state = combine(profileValues, overrides, suggestions) { profile, override, suggestions ->
        resolve(definition, profile.value, override, suggestions)
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = resolve(
            definition = definition,
            profileValue = definition.profilePreference.get().takeIf { definition.profilePreference.isSet() },
            override = initialOverride,
            suggestions = initialSuggestions.takeIf { definition.followsSuggestions } ?: NO_SUGGESTIONS,
        ),
    )

    override fun resolveProfile(): ResolvedViewerSetting<T> {
        return resolve(
            definition = definition,
            profileValue = definition.profilePreference.get().takeIf { definition.profilePreference.isSet() },
            override = null,
            suggestions = NO_SUGGESTIONS,
        )
    }

    override fun setProfileValue(value: T) {
        require(definition.validate(value)) { "Invalid profile value for ${definition.id}" }
        definition.profilePreference.set(value)
    }

    override fun resetProfileValue() {
        definition.profilePreference.delete()
    }

    override suspend fun setEntryOverride(value: T) {
        val targetEntryId = requireOverrideEntryId()
        require(definition.validate(value)) { "Invalid entry override for ${definition.id}" }
        overrideRepository.upsert(
            ViewerSettingOverride(
                entryId = targetEntryId,
                settingId = definition.id,
                encodedValue = definition.codec.encode(value),
                updatedAt = now(),
            ),
        )
    }

    override suspend fun clearEntryOverride() {
        overrideRepository.delete(requireOverrideEntryId(), definition.id)
    }

    private fun requireOverrideEntryId(): Long {
        check(definition.scope == ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE) {
            "${definition.id} does not support entry overrides"
        }
        return checkNotNull(entryId) { "An entry ID is required to update ${definition.id}" }
    }
}

private data class ProfileLayer<T>(val value: T?)

private val NO_SUGGESTIONS = SourceSuggestions()

// Only a setting kept per series can follow its source's suggestion
private val ViewerSettingDefinition<*>.followsSuggestions: Boolean
    get() = suggest != null && scope == ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE

private fun <T> resolve(
    definition: ViewerSettingDefinition<T>,
    profileValue: T?,
    override: ViewerSettingOverride?,
    suggestions: SourceSuggestions,
): ResolvedViewerSetting<T> {
    val validProfile = profileValue?.takeIf(definition.validate)
    val decodedOverride = override?.encodedValue?.let(definition.codec::decode)
    val validOverride = decodedOverride?.takeIf(definition.validate)
    val suggested = definition.suggest
        ?.invoke(suggestions, validProfile ?: definition.processorDefault)
        ?.takeIf(definition.validate)

    return when {
        validOverride != null -> ResolvedViewerSetting(
            effectiveValue = validOverride,
            source = ViewerSettingSource.ENTRY,
            processorDefault = definition.processorDefault,
            profileValue = validProfile,
            entryOverride = validOverride,
            invalidProfileValue = profileValue != null && validProfile == null,
            suggestedValue = suggested,
        )
        suggested != null -> ResolvedViewerSetting(
            effectiveValue = suggested,
            source = ViewerSettingSource.SUGGESTION,
            processorDefault = definition.processorDefault,
            profileValue = validProfile,
            entryOverride = null,
            invalidProfileValue = profileValue != null && validProfile == null,
            invalidEntryOverride = override != null,
            suggestedValue = suggested,
        )
        validProfile != null -> ResolvedViewerSetting(
            effectiveValue = validProfile,
            source = ViewerSettingSource.PROFILE,
            processorDefault = definition.processorDefault,
            profileValue = validProfile,
            entryOverride = null,
            invalidEntryOverride = override != null,
        )
        else -> ResolvedViewerSetting(
            effectiveValue = definition.processorDefault,
            source = ViewerSettingSource.PROCESSOR_DEFAULT,
            processorDefault = definition.processorDefault,
            profileValue = null,
            entryOverride = null,
            invalidProfileValue = profileValue != null,
            invalidEntryOverride = override != null,
        )
    }
}
