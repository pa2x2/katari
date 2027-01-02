package app.katari.platform.presentation

import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Public
import tachiyomi.i18n.*

internal val UnmeteredWording = NetworkWording(
    unmeteredIcon = MaterialSymbols.Rounded.Public,
    downloadOnlyOnUnmeteredLabel = MR.strings.network_not_metered,
    downloadOnlyOnUnmeteredSummary = MR.strings.pref_download_only_unmetered_summary,
    downloadsWaitForUnmeteredNote = MR.strings.downloads_only_unmetered_note,
    downloadOnMeteredAction = MR.strings.action_use_this_network,
    chapterWorkOnlyOnUnmeteredLabel = MR.strings.network_not_metered,
    waitsForUnmeteredLabel = MR.strings.waiting_for_unmetered,
    loadAheadOnlyOnUnmeteredLabel = MR.strings.pref_load_ahead_only_unmetered,
    syncFilesOnMeteredLabel = MR.strings.sync_use_metered,
    syncFilesOnMeteredSummary = MR.strings.sync_use_metered_summary,
    syncChangesOnMeteredLabel = MR.strings.sync_changes_on_metered,
    syncChangesOnMeteredSummary = MR.strings.sync_changes_on_metered_summary,
    syncFirstDownloadWaitsLabel = MR.strings.sync_status_first_download_unmetered,
    syncChangesWaitLabel = MR.strings.sync_status_changes_unmetered,
    syncUnsentWaitingNote = MR.strings.sync_unsent_waiting_for_unmetered,
    syncFilesWaitingPlural = MR.plurals.sync_files_waiting_for_unmetered,
    syncDisconnectWaitingNote = MR.strings.sync_disconnect_unsent_waiting_for_unmetered,
)
