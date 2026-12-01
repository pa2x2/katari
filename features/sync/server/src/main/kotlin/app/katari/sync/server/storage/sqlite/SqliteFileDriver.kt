package app.katari.sync.server.storage.sqlite

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.JdbcCursor
import app.cash.sqldelight.driver.jdbc.JdbcDriver
import app.cash.sqldelight.driver.jdbc.JdbcPreparedStatement
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * A driver over one SQLite file that many request threads write at once and that the recovery command's process may
 * open beside the server.
 *
 * SQLDelight's JdbcSqliteDriver opens a connection for every statement and begins deferred transactions. Two deferred
 * transactions that both read and then write cannot both upgrade to the write lock, and SQLite fails the loser with
 * SQLITE_BUSY at once instead of letting it wait, which two devices pushing together would hit. Here every transaction
 * begins IMMEDIATE (taking the write lock up front, so a second one waits on busy_timeout), and idle connections are
 * kept for reuse.
 *
 * Work that only reads runs in [reading]: its transactions begin DEFERRED on connections that refuse writes, so they
 * read a snapshot without taking the write lock, neither waiting for a push nor holding one up.
 *
 * JdbcDriver also prepares every statement anew and closes it after one run, which costs more than running the small
 * statements of a push. Here each connection keeps its statements prepared, by SQLDelight's query identifier; queries
 * without one (those whose SQL varies, such as IN lists) are prepared each time as before. Their number is bounded by
 * the queries in the schema, so nothing is evicted.
 */
internal class SqliteFileDriver(file: Path) : JdbcDriver() {
    private val url = "jdbc:sqlite:$file"
    private val idleWriters = ConcurrentLinkedQueue<Connection>()
    private val idleReaders = ConcurrentLinkedQueue<Connection>()
    private val readers: MutableSet<Connection> = ConcurrentHashMap.newKeySet()
    private val isReading = ThreadLocal.withInitial { false }

    // A connection is used by one thread at a time, and handing it over through the idle queues publishes its
    // statements.
    private val prepared = ConcurrentHashMap<Connection, MutableMap<Int, PreparedStatement>>()

    /**
     * Runs [block] with the transactions it begins only reading. One begun within a transaction already open joins
     * that one instead.
     */
    fun <T> reading(block: () -> T): T {
        val enclosing = isReading.get()
        isReading.set(true)
        try {
            return block()
        } finally {
            isReading.set(enclosing)
        }
    }

    /**
     * Rewrites the database without its free pages, on a connection of its own: SQLite refuses to on a connection
     * with statements in progress, which the pooled ones' kept statements can be. The rewrite passes through the
     * write-ahead log, which is emptied after it rather than left the size of the whole database.
     */
    fun vacuum() {
        open(transactionMode = "IMMEDIATE").use { connection ->
            connection.createStatement().use {
                it.execute("VACUUM")
                it.execute("PRAGMA wal_checkpoint(TRUNCATE)")
            }
        }
    }

    /** The value of a pragma that answers with one number. */
    fun pragma(name: String): Long = executeQuery(
        identifier = null,
        sql = "PRAGMA $name",
        mapper = { cursor ->
            cursor.next()
            QueryResult.Value(checkNotNull(cursor.getLong(0)))
        },
        parameters = 0,
    ).value

    override fun getConnection(): Connection = if (isReading.get()) {
        idleReaders.poll() ?: openReader()
    } else {
        idleWriters.poll() ?: open(transactionMode = "IMMEDIATE")
    }

    override fun closeConnection(connection: Connection) {
        (if (connection in readers) idleReaders else idleWriters).offer(connection)
    }

    override fun close() {
        (generateSequence { idleWriters.poll() } + generateSequence { idleReaders.poll() }).forEach(Connection::close)
        readers.clear()
        prepared.clear()
    }

    private fun openReader(): Connection = open(transactionMode = "DEFERRED").also { connection ->
        connection.createStatement().use { it.execute("PRAGMA query_only = 1") }
        readers += connection
    }

    private fun open(transactionMode: String): Connection = DriverManager.getConnection(
        url,
        Properties().apply {
            setProperty("journal_mode", "WAL")
            setProperty("foreign_keys", "true")
            setProperty("transaction_mode", transactionMode)
            setProperty("busy_timeout", BUSY_TIMEOUT_MILLIS.toString())
            setProperty("wal_autocheckpoint", CHECKPOINT_PAGES.toString())
            setProperty("journal_size_limit", WAL_KEPT_BYTES.toString())
        },
    )

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        if (identifier == null) return super.execute(identifier, sql, parameters, binders)
        return withPrepared(identifier, sql) { statement ->
            QueryResult.Value(JdbcPreparedStatement(statement).apply { binders?.invoke(this) }.execute())
        }
    }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> {
        if (identifier == null) return super.executeQuery(identifier, sql, mapper, parameters, binders)
        return withPrepared(identifier, sql) { statement ->
            JdbcPreparedStatement(statement).apply { binders?.invoke(this) }
            statement.executeQuery().use { mapper(JdbcCursor(it)) }
        }
    }

    // The JDBC driver resets a statement before each run. One that failed is dropped instead of kept.
    private inline fun <T> withPrepared(identifier: Int, sql: String, run: (PreparedStatement) -> T): T {
        val (connection, onClose) = connectionAndClose()
        try {
            val statements = prepared.getOrPut(connection) { HashMap() }
            val statement = statements.getOrPut(identifier) { connection.prepareStatement(sql) }
            try {
                return run(statement)
            } catch (e: Throwable) {
                statements.remove(identifier)
                statement.close()
                throw e
            }
        } finally {
            onClose()
        }
    }

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) = Unit

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) = Unit

    override fun notifyListeners(vararg queryKeys: String) = Unit

    private companion object {
        // Long enough to outlast any one transaction, which never waits on the network.
        const val BUSY_TIMEOUT_MILLIS = 30_000

        // A push of a thousand records or more rewrites more pages than SQLite's default of 1,000, which checkpointed
        // after every push and wrote a page changed by consecutive pushes back to the database each time. Checkpointing
        // after this many cut what 150 pushes of a thousand records into a large library wrote from 4.0 GB to 2.2 GB.
        const val CHECKPOINT_PAGES = 10_000

        // What the write-ahead log is cut back to after a checkpoint, so one burst, or compacting the database, doesn't
        // leave it at its largest for good. Above what CHECKPOINT_PAGES fills, so it isn't cut back every time.
        const val WAL_KEPT_BYTES = 64L * 1024 * 1024
    }
}
