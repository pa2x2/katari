package app.katari.data.di

import app.cash.sqldelight.db.SqlDriver
import app.katari.data.database.DatabaseFile
import app.katari.data.database.DatabaseRepositoryImpl
import app.katari.data.database.TemporarySchema
import app.katari.data.database.TemporarySchemaPart
import app.katari.data.database.createSqlDriver
import app.katari.domain.database.repository.DatabaseRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import tachiyomi.data.AndroidDatabaseHandler
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.createDatabase

/**
 * The database every platform opens the same way, from the [DatabaseFile] its graph adds.
 */
@BindingContainer
interface DatabaseBindings {
    @Binds
    val DatabaseRepositoryImpl.databaseRepository: DatabaseRepository

    @Binds
    val AndroidDatabaseHandler.databaseHandler: DatabaseHandler

    @Multibinds(allowEmpty = true)
    fun temporarySchemaParts(): Set<TemporarySchemaPart>

    companion object {
        // The driver reports its migration state to the repository, which reads the driver back lazily.
        @Provides
        @SingleIn(AppScope::class)
        fun databaseRepositoryImpl(driver: Lazy<SqlDriver>): DatabaseRepositoryImpl = DatabaseRepositoryImpl(driver)

        @Provides
        @SingleIn(AppScope::class)
        fun temporarySchema(parts: Set<TemporarySchemaPart>): TemporarySchema =
            TemporarySchema(parts.flatMap(TemporarySchemaPart::statements))

        @Provides
        @SingleIn(AppScope::class)
        fun sqlDriver(
            databaseFile: DatabaseFile,
            databaseRepository: DatabaseRepositoryImpl,
            temporarySchema: TemporarySchema,
        ): SqlDriver = createSqlDriver(databaseFile, databaseRepository, temporarySchema)

        @Provides
        @SingleIn(AppScope::class)
        fun database(driver: SqlDriver): Database = createDatabase(driver)

        @Provides
        @SingleIn(AppScope::class)
        fun databaseHandler(database: Database, driver: SqlDriver): AndroidDatabaseHandler =
            AndroidDatabaseHandler(database, driver)
    }
}
