package app.katari.data.database

import android.app.ActivityManager
import android.content.Context
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import com.eygraber.sqldelight.androidx.driver.FileProvider

/** Low-RAM devices get one reader instead of four. */
fun androidDatabaseFile(context: Context): DatabaseFile {
    val isLowRam = context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
    return DatabaseFile(
        type = AndroidxSqliteDatabaseType.FileProvider(context, "tachiyomi.db"),
        readerCount = if (isLowRam) 1 else 4,
    )
}
