package app.katari.platform.presentation

import app.katari.icons.platformsymbols.PlatformSymbols
import app.katari.icons.platformsymbols.rounded.Wifi
import tachiyomi.i18n.*

internal val WifiWording = NetworkWording(
    unmeteredIcon = PlatformSymbols.Rounded.Wifi,
    downloadOnlyOnUnmeteredLabel = MR.strings.connected_to_wifi,
    downloadOnlyOnUnmeteredSummary = null,
    downloadsWaitForUnmeteredNote = MR.strings.downloads_only_over_wifi_note,
    downloadOnMeteredAction = MR.strings.action_use_mobile_data,
    chapterWorkOnlyOnUnmeteredLabel = MR.strings.pref_chapter_work_only_over_wifi,
    waitsForUnmeteredLabel = MR.strings.waiting_for_wifi,
    loadAheadOnlyOnUnmeteredLabel = MR.strings.pref_load_ahead_only_over_wifi,
    syncFilesOnMeteredLabel = MR.strings.sync_use_mobile_data,
    syncFilesOnMeteredSummary = null,
    syncChangesOnMeteredLabel = MR.strings.sync_changes_on_mobile_data,
    syncChangesOnMeteredSummary = MR.strings.sync_changes_on_mobile_data_summary,
    syncFirstDownloadWaitsLabel = MR.strings.sync_status_first_download_wifi,
    syncChangesWaitLabel = MR.strings.sync_status_changes_wifi,
    syncUnsentWaitingNote = MR.strings.sync_unsent_waiting_for_wifi,
    syncFilesWaitingPlural = MR.plurals.sync_files_waiting_for_wifi,
    syncDisconnectWaitingNote = MR.strings.sync_disconnect_unsent_waiting_for_wifi,
)
