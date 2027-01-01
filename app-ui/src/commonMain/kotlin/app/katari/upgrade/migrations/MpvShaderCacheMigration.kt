package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext
import java.io.File

/**
 * mpv on Android kept the shader programs it compiled in its config folder, which the system never clears; they now
 * go to the cache folder. The config folder goes with them: mpv's fonts file in it is written again when mpv next
 * starts. The desktop never had this folder.
 */
class MpvShaderCacheMigration : Migration {
    override val name = "mpv_shader_cache"
    override val version = 126

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val _ = File(graph.appPrivateDirectories.noBackupFiles.toFile(), "mpv").deleteRecursively()
    }
}
