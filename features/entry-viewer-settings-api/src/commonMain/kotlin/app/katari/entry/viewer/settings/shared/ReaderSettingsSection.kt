package app.katari.entry.viewer.settings.shared

/**
 * The tabs of a reader's settings, in the order every reader shows the ones it has settings for, so a setting is in
 * the same place whichever reader it is changed in. A shared setting names the one it belongs in.
 */
enum class ReaderSettingsSection { Reading, Appearance, Text, Translation, Controls, Screen }
