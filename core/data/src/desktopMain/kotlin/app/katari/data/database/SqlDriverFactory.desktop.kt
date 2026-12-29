package app.katari.data.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import androidx.sqlite.execSQL
import app.cash.sqldelight.db.SqlDriver
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import tachiyomi.data.Database
import java.io.File

fun createSqlDriver(
    databaseFile: File,
    databaseRepository: DatabaseRepositoryImpl,
    temporarySchema: TemporarySchema,
): SqlDriver {
    return configuredSqlDriver(
        databaseType = AndroidxSqliteDatabaseType.File(databaseFile.path),
        readerCount = 4,
        databaseRepository = databaseRepository,
        temporarySchema = temporarySchema,
    )
}

/**
 * Whether a newer version of the app has migrated the database in [databaseFile], which the driver would open as if it
 * were this version's. SQLite reads it, since the version may still be in the write-ahead log.
 */
fun isFromNewerVersion(databaseFile: File): Boolean {
    if (!databaseFile.exists()) return false
    return BundledSQLiteDriver().open(databaseFile.path, SQLITE_OPEN_READONLY).use { connection ->
        connection.execSQL("PRAGMA busy_timeout = 3000")
        connection.prepare("PRAGMA user_version").use { version ->
            version.step()
            version.getLong(0) > Database.Schema.version
        }
    }
}
