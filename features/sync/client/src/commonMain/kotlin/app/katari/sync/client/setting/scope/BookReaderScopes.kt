package app.katari.sync.client.setting.scope

/**
 * The book reader: `BookDocumentReaderPreferences`, its remembered processors and remote-resource consents. Text,
 * theme and paging sync; page layout, text size and weight, margins, bars and keys stay with the screen they suit
 * unless the person syncs them.
 */
internal val BookReaderScopes = PreferenceScopeTable(SettingsArea.READERS) {
    person(
        "book_document_reader_reading_mode",
        "book_document_reader_tap_zones",
        "book_document_reader_tap_inversion",
        "book_document_reader_page_turn",
        "book_document_reader_theme_mode",
        "book_document_reader_saved_colors",
        "book_document_reader_tool_layout",
        "book_document_reader_text_rules",
        "book_document_reader_publisher_styles",
        "book_document_reader_font",
        "book_document_reader_line_spacing",
        "book_document_reader_paragraph_spacing",
        "book_document_reader_first_line_indent",
        "book_document_reader_letter_spacing",
        "book_document_reader_word_spacing",
        "book_document_reader_text_alignment",
        "book_document_reader_hyphenation",
        "book_document_reader_readings",
        "book_document_reader_writing",
        "book_document_reader_show_text_selection_menu",
        "book_document_reader_show_reading_progress",
        "book_document_reader_reading_progress_style",
        "book_document_reader_chapter_transition",
    )
    deviceByDefault(
        "book_document_reader_page_layout",
        "book_document_reader_text_size_percent",
        "book_document_reader_text_weight",
        "book_document_reader_margins",
        "book_document_reader_volume_keys",
        "book_document_reader_invert_volume_keys",
        "book_document_reader_keep_screen_alive",
        "book_document_reader_show_status_bar",
        "book_document_reader_show_time_and_battery",
        "book_document_reader_show_navigation_bar",
    )
    device(DeviceBound.APP, "book_document_reader_input_guide_shown")

    // Keys of earlier versions, read only by the migrations that converted them
    device(DeviceBound.APP, "book_document_reader_animate_pages")

    // Which processor opens each kind of publication depends on the processors this device has; consents are keyed
    // by a hash of the publication's ID, which can be a path on this device.
    devicePrefix(DeviceBound.INSTALLED, "book_processor_")
    devicePrefix(DeviceBound.APP, "entry_interactions_book_remote_resource_consent_")
}
