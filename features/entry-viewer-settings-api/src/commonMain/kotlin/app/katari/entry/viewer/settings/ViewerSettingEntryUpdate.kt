package app.katari.entry.viewer.settings

/**
 * Applies [value] from inside a viewer. A setting the entry can keep its own value for takes it as this entry's
 * override, which is cleared when the value is what the entry takes without one (the source's suggestion, else the
 * profile default) so an unchanged selection never pins a redundant per-entry override; any other setting changes for
 * the whole profile.
 */
suspend fun <T> ViewerSettingBinding<T>.updateEntry(value: T) {
    when (definition.scope) {
        ViewerSettingScope.PROFILE_ONLY -> setProfileValue(value)
        ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE -> if (value == state.value.entryDefault) {
            clearEntryOverride()
        } else {
            setEntryOverride(value)
        }
    }
}
