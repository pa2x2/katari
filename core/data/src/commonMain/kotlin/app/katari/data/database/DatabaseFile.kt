package app.katari.data.database

import app.katari.core.common.platform.PlatformFacility
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType

/**
 * The app's database file, where the platform keeps it, and how many connections read it at once: each keeps its own
 * page cache, so [readerCount] trades memory for concurrent reads.
 */
@PlatformFacility
class DatabaseFile(val type: AndroidxSqliteDatabaseType, val readerCount: Int)
