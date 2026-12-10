package com.napoaf.naughtyornice.storage

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.logging.Logger

/**
 * SQLite access through a single connection used by a single dedicated thread.
 * All queries go through [withConnection], so they never run on the server thread.
 */
class Database(private val file: File, private val logger: Logger) {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "NaughtyOrNice-DB").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()
    private var connection: Connection? = null

    /** Opens the file and applies pending migrations. Called once on startup. */
    fun open() {
        Class.forName("org.sqlite.JDBC")
        try {
            executor.submit(Runnable {
                connect()
                migrate()
            }).get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    suspend fun <T> withConnection(block: (Connection) -> T): T = withContext(dispatcher) {
        block(checkNotNull(connection) { "Database is closed" })
    }

    /** Waits for queued writes, then closes the connection. */
    fun close() {
        executor.shutdown()
        if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
            logger.warning("Database queue did not finish in time, forcing shutdown")
            executor.shutdownNow()
        }
        runCatching { connection?.close() }
        connection = null
    }

    private fun connect() {
        val c = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
        c.createStatement().use {
            it.execute("PRAGMA journal_mode=WAL")
            it.execute("PRAGMA synchronous=NORMAL")
            it.execute("PRAGMA foreign_keys=ON")
        }
        connection = c
    }

    private fun migrate() {
        val c = checkNotNull(connection)
        val current = c.createStatement().use { st ->
            st.executeQuery("PRAGMA user_version").use { rs -> if (rs.next()) rs.getInt(1) else 0 }
        }
        check(current <= migrations.size) {
            "Database schema version $current is newer than this plugin supports (${migrations.size})"
        }
        for (v in current until migrations.size) {
            c.autoCommit = false
            try {
                migrations[v](c)
                c.createStatement().use { it.execute("PRAGMA user_version = ${v + 1}") }
                c.commit()
            } catch (e: Exception) {
                c.rollback()
                throw e
            } finally {
                c.autoCommit = true
            }
            logger.info("Database migrated to version ${v + 1}")
        }
    }

    // Each entry upgrades the schema by one version. Never edit an existing entry, add a new one.
    private val migrations: List<(Connection) -> Unit> = listOf(
        { c ->
            c.createStatement().use { st ->
                st.executeUpdate(
                    """
                    CREATE TABLE players (
                        uuid          TEXT PRIMARY KEY,
                        name          TEXT NOT NULL,
                        lives         INTEGER NOT NULL,
                        eliminated    INTEGER NOT NULL DEFAULT 0,
                        naughty       INTEGER NOT NULL DEFAULT 0,
                        nice          INTEGER NOT NULL DEFAULT 0,
                        voting_rights INTEGER NOT NULL DEFAULT 0,
                        updated_at    INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                st.executeUpdate(
                    """
                    CREATE TABLE event_state (
                        key   TEXT PRIMARY KEY,
                        value TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        },
        { c ->
            c.createStatement().use { st ->
                st.executeUpdate("ALTER TABLE players ADD COLUMN naughty_since INTEGER NOT NULL DEFAULT 0")
            }
        },
        { c ->
            c.createStatement().use { st ->
                st.executeUpdate("ALTER TABLE players ADD COLUMN nice_voting_rights INTEGER NOT NULL DEFAULT 0")
            }
        },
    )
}
