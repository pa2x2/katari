package app.katari.data.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement

/**
 * A connection that compiles the driver's [CHANGED_ROWS] query once and reuses it. The driver runs that query after
 * every write to tell how many rows changed, and compiles it anew each time: a library's first sync did so about eight
 * times for each record it applied, a tenth of its time.
 */
internal class ChangedRowsConnection(private val connection: SQLiteConnection) : SQLiteConnection by connection {
    // Only used by whoever holds the connection, which the driver's pool hands to one caller at a time.
    private var changedRows: SQLiteStatement? = null

    override fun prepare(sql: String): SQLiteStatement {
        if (sql != CHANGED_ROWS) return connection.prepare(sql)
        return Reused(changedRows ?: connection.prepare(sql).also { changedRows = it })
    }

    override fun close() {
        try {
            changedRows?.close()
        } finally {
            connection.close()
        }
    }

    /** [statement] for one use: closing it leaves it ready for the next. */
    private class Reused(private val statement: SQLiteStatement) : SQLiteStatement by statement {
        override fun close() = statement.reset()
    }

    private companion object {
        const val CHANGED_ROWS = "SELECT changes()"
    }
}
