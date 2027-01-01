package eu.kanade.presentation.more.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.control.StepperKind
import app.katari.profiles.core.ProfileStore
import eu.kanade.presentation.more.settings.widget.ListTypedEntry
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.core.common.preference.Preference as PreferenceData

sealed class Preference {
    abstract val title: String
    abstract val visible: Boolean

    /**
     * The preference it stores its value in: a row's own, or the one every row of a group sets together, such as the
     * types library updates check. Its store tells whether the value is the profile's.
     */
    open val storedPreference: PreferenceData<*>? = null

    sealed class PreferenceItem<T, R> : Preference() {
        abstract val subtitle: String?
        abstract val icon: ImageVector?

        /** Marks the row as the active profile's where [storedPreference] can't tell, such as a row a screen builds. */
        open val isProfileSpecific: Boolean = false

        abstract val onValueChanged: suspend (value: T) -> R

        /**
         * A basic [PreferenceItem] that only displays texts.
         */
        data class TextPreference(
            override val title: String,
            override val subtitle: String? = null,
            override val visible: Boolean = true,
            override val isProfileSpecific: Boolean = false,
            /** The preference the screen this row opens stores its value in, such as a sheet's. */
            override val storedPreference: PreferenceData<*>? = null,
            val widget: @Composable (() -> Unit)? = null,
            /** Whether [onClick] opens a page of its own, which the row's arrow then says. */
            val opensPage: Boolean = false,
            val onClick: (() -> Unit)? = null,
        ) : PreferenceItem<String, Unit>() {
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (value: String) -> Unit = {}
        }

        /**
         * A [PreferenceItem] that provides a two-state toggleable option.
         */
        data class SwitchPreference(
            val preference: PreferenceData<Boolean>,
            override val title: String,
            override val subtitle: String? = null,
            override val visible: Boolean = true,
            /** Whether the visible switch can change its value. */
            val isInteractive: Boolean = true,
            val onDisabledClick: (() -> Unit)? = null,
            /** Shows what the setting makes beside the switch, such as the colour a filter mixes. */
            val preview: (@Composable () -> Unit)? = null,
            override val onValueChanged: suspend (value: Boolean) -> Boolean = { true },
        ) : PreferenceItem<Boolean, Boolean>() {
            override val icon: ImageVector? = null
            override val storedPreference: PreferenceData<*> = preference
        }

        /**
         * A [PreferenceItem] that provides a slider to select an integer number.
         */
        data class SliderPreference(
            val preference: PreferenceData<Int>,
            override val title: String,
            override val subtitle: String? = null,
            val valueText: @Composable (Int) -> String = { it.toString() },
            val valueRange: IntProgression = 0..1,
            /** Not negative. */
            val steps: Int = with(valueRange) {
                ((last - first) / step - 1).coerceAtLeast(0)
            },
            override val visible: Boolean = true,
            /** Whether the row is the active profile's; null tells it from [preference]'s store. */
            val profileSpecific: Boolean? = null,
            override val onValueChanged: suspend (value: Int) -> Boolean = { true },
        ) : PreferenceItem<Int, Boolean>() {
            override val icon: ImageVector? = null
            override val isProfileSpecific: Boolean = profileSpecific == true
            override val storedPreference: PreferenceData<*>? = preference.takeIf { profileSpecific == null }
        }

        /**
         * An integer preference adjusted through discrete decrement and increment actions.
         */
        data class StepperPreference(
            val preference: PreferenceData<Int>,
            val valueRange: IntRange,
            val step: Int,
            val kind: StepperKind,
            val valueFormatter: (Int) -> String = Int::toString,
            val inputSuffix: String = "",
            val decreaseContentDescription: String,
            val increaseContentDescription: String,
            val editContentDescription: String,
            /** Lets the setting follow the pointer over the stepper itself. */
            val stepperModifier: Modifier = Modifier,
            override val title: String,
            override val subtitle: String? = null,
            override val visible: Boolean = true,
            override val onValueChanged: suspend (value: Int) -> Boolean = { true },
        ) : PreferenceItem<Int, Boolean>() {
            init {
                require(step > 0) { "Stepper preference step must be positive" }
            }

            override val icon: ImageVector? = null
            override val storedPreference: PreferenceData<*> = preference
        }

        /**
         * A [PreferenceItem] that displays a list of entries as a dialog.
         */
        @Suppress("UNCHECKED_CAST")
        data class ListPreference<T>(
            val preference: PreferenceData<T>,
            val entries: Map<T, String>,
            override val title: String,
            override val subtitle: String? = "%s",
            val subtitleProvider: @Composable (value: T, entries: Map<T, String>) -> String? =
                { v, e -> subtitle?.format(e[v]) },
            val entryEnabledProvider: (value: T) -> Boolean = { true },
            override val icon: ImageVector? = null,
            override val visible: Boolean = true,
            val typedEntry: ListTypedEntry<T>? = null,
            override val onValueChanged: suspend (value: T) -> Boolean = { true },
        ) : PreferenceItem<T, Boolean>() {
            override val storedPreference: PreferenceData<*> = preference

            internal val internalTypedEntry: ListTypedEntry<Any?>?
                get() = typedEntry?.let { entry ->
                    ListTypedEntry(
                        label = entry.label,
                        suffix = entry.suffix,
                        text = { entry.text(it as T) },
                        parse = entry.parse,
                        invalid = entry.invalid,
                    )
                }

            internal fun internalSet(value: Any) = preference.set(value as T)
            internal suspend fun internalOnValueChanged(value: Any) = onValueChanged(value as T)
            internal fun internalEntryEnabled(value: Any) = entryEnabledProvider(value as T)

            @Composable
            internal fun internalSubtitleProvider(value: Any?, entries: Map<out Any?, String>) =
                subtitleProvider(value as T, entries as Map<T, String>)
        }

        /**
         * [ListPreference] but with no connection to a [PreferenceData]
         */
        data class BasicListPreference(
            val value: String,
            val entries: Map<String, String>,
            override val title: String,
            override val subtitle: String? = "%s",
            val subtitleProvider: @Composable (value: String, entries: Map<String, String>) -> String? =
                { v, e -> subtitle?.format(e[v]) },
            val entryEnabledProvider: (value: String) -> Boolean = { true },
            override val icon: ImageVector? = null,
            override val visible: Boolean = true,
            override val isProfileSpecific: Boolean = false,
            override val onValueChanged: suspend (value: String) -> Unit = {},
        ) : PreferenceItem<String, Unit>()

        /**
         * A [PreferenceItem] that displays a list of entries as a dialog.
         * Multiple entries can be selected at the same time.
         */
        @Suppress("UNCHECKED_CAST")
        data class MultiSelectListPreference<T>(
            val preference: PreferenceData<Set<T>>,
            val entries: Map<T, String>,
            override val title: String,
            override val subtitle: String? = "%s",
            val subtitleProvider: @Composable (value: Set<T>, entries: Map<T, String>) -> String? =
                { v, e ->
                    val combined = remember(v, e) {
                        v.mapNotNull { e[it] }
                            .joinToNames()
                            .takeUnless { it.isBlank() }
                    }
                        ?: stringResource(MR.strings.none)
                    subtitle?.format(combined)
                },
            override val icon: ImageVector? = null,
            override val visible: Boolean = true,
            override val onValueChanged: suspend (value: Set<T>) -> Boolean = { true },
        ) : PreferenceItem<Set<T>, Boolean>() {
            override val storedPreference: PreferenceData<*> = preference

            internal fun internalSet(value: Set<Any?>) = preference.set(value as Set<T>)
            internal suspend fun internalOnValueChanged(value: Set<Any?>) = onValueChanged(value as Set<T>)

            @Composable
            internal fun internalSubtitleProvider(value: Set<Any?>, entries: Map<out Any?, String>) =
                subtitleProvider(value as Set<T>, entries as Map<T, String>)
        }

        /**
         * A [PreferenceItem] that shows a EditText in the dialog.
         */
        data class EditTextPreference(
            val preference: PreferenceData<String>,
            override val title: String,
            override val subtitle: String? = "%s",
            override val visible: Boolean = true,
            override val onValueChanged: suspend (value: String) -> Boolean = { true },
        ) : PreferenceItem<String, Boolean>() {
            override val icon: ImageVector? = null
            override val storedPreference: PreferenceData<*> = preference
        }

        data class InfoPreference(
            override val title: String,
            val showIcon: Boolean = true,
        ) : PreferenceItem<String, Unit>() {
            override val visible: Boolean = true
            override val subtitle: String? = null
            override val icon: ImageVector? = null
            override val isProfileSpecific: Boolean = false
            override val onValueChanged: suspend (value: String) -> Unit = {}
        }

        /**
         * [framed] sets [content] in its group's card; without it the content stands on its own, such as a summary
         * that is a card itself.
         */
        data class CustomPreference(
            override val title: String,
            override val visible: Boolean = true,
            override val isProfileSpecific: Boolean = false,
            /** The preference [content] sets, whose mark it shows after a title of its own. */
            override val storedPreference: PreferenceData<*>? = null,
            val framed: Boolean = true,
            val content: @Composable () -> Unit,
        ) : PreferenceItem<Unit, Unit>() {
            override val subtitle: String? = null
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (value: Unit) -> Unit = {}
        }
    }

    data class PreferenceGroup(
        override val title: String,
        override val visible: Boolean = true,
        override val storedPreference: PreferenceData<*>? = null,
        /** What follows the title of a group whose rows store no setting, such as the sync mark of upscaling models. */
        val titleSuffix: (@Composable () -> Unit)? = null,
        /** Whether the rows can be used; they show dimmed while something they need is missing. */
        val enabled: Boolean = true,
        val preferenceItems: List<PreferenceItem<out Any, out Any>>,
    ) : Preference()
}

/** Whether the row, or the setting of the group or every row of it but its notes, belongs to the active profile. */
fun Preference.belongsToProfile(profileStore: ProfileStore): Boolean =
    storedPreference?.let(profileStore::isProfilePreference) == true ||
        when (this) {
            is Preference.PreferenceGroup -> preferenceItems.isNotEmpty() &&
                preferenceItems.all {
                    it is Preference.PreferenceItem.InfoPreference || it.belongsToProfile(profileStore)
                }
            is Preference.PreferenceItem<*, *> -> isProfileSpecific
        }
