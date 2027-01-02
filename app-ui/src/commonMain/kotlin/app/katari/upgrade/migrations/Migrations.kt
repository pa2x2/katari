package app.katari.upgrade.migrations

import app.katari.upgrade.Migration

/** In the order they run. */
val migrations: List<Migration>
    get() = listOf(
        SetupBackupCreateMigration(),
        BackupDestinationsMigration(),
        SetupLibraryUpdateMigration(),
        SetupStatisticsRecapMigration(),
        InstallationIdMigration(),
        TrustExtensionRepositoryMigration(),
        CategoryPreferencesCleanupMigration(),
        ChapterTransitionMigration(),
        MangaReaderSystemBarsMigration(),
        LibraryUpdateRulesMigration(),
        SourceUpdatePausesMigration(),
        ContentWarningMigration(),
        CoverSizeMigration(),
        VerticalNavigatorMigration(),
        MigrationOptionsMigration(),
        TrackerDataCleanupMigration(),
        CoverLayoutMigration(),
        LibraryRandomOrdersMigration(),
        YearRecapOpenedMigration(),
        FeedStatesMigration(),
        PageTurnMigration(),
        EInkScreenMigration(),
        OpenModelsMigration(),
        FeedsDestinationMigration(),
        MpvShaderCacheMigration(),
        MergeRepairMigration(),
        SyncMenuChoicesMigration(),
        SwitchedProfilesMigration(),
        MergedCategoriesMigration(),
        ProfileMovesMigration(),
        MergedCategoryRowsMigration(),
    )
