package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import tachiyomi.core.common.util.lang.withIOContext
import java.io.File

/**
 * mpv on Android kept the shader programs it compiled in its config folder, which the system never clears; they now
 * go to the cache folder. The config folder goes with them: mpv's fonts file in it is written again when mpv next
 * starts. The desktop never had this folder.
 */
class MpvShaderCacheMigration : Migration {
    override val version: Float = 126f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withIOContext {
        File(migrationContext.appPrivateDirectories.noBackupFiles, "mpv").deleteRecursively()
    }
}
