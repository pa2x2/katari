package app.katari.data.database

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.db.SqlDriver
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ChangedRowsConnectionTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `each write tells the rows it changed, not those of the write before`() = runTest {
        lateinit var driver: SqlDriver
        driver = createSqlDriver(
            databaseFile = DatabaseFile(
                AndroidxSqliteDatabaseType.File(directory.resolve("test.db").path),
                readerCount = 1,
            ),
            databaseRepository = DatabaseRepositoryImpl(lazy { driver }),
            temporarySchema = TemporarySchema(emptyList()),
        )
        driver.use {
            it.await(null, "INSERT INTO sources(_id, lang, name) VALUES (1, '', 'a'), (2, '', 'b'), (3, '', 'c')", 0)
                .shouldBe(3)
            it.await(null, "UPDATE sources SET name = 'x' WHERE _id = 1", 0) shouldBe 1
            it.await(null, "UPDATE sources SET name = 'y' WHERE _id = 0", 0) shouldBe 0
            it.await(null, "DELETE FROM sources WHERE _id > 1", 0) shouldBe 2
        }
    }
}
