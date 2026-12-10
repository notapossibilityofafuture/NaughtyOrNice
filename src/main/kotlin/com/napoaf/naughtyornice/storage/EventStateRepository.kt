package com.napoaf.naughtyornice.storage

/** Small key/value store for temporary event state that must survive restarts. */
class EventStateRepository(private val db: Database) {

    suspend fun get(key: String): String? = db.withConnection { c ->
        c.prepareStatement("SELECT value FROM event_state WHERE key = ?").use { ps ->
            ps.setString(1, key)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else null }
        }
    }

    suspend fun set(key: String, value: String) {
        db.withConnection { c ->
            c.prepareStatement(
                "INSERT INTO event_state (key, value) VALUES (?, ?) " +
                    "ON CONFLICT(key) DO UPDATE SET value = excluded.value"
            ).use { ps ->
                ps.setString(1, key)
                ps.setString(2, value)
                ps.executeUpdate()
            }
        }
    }
}
