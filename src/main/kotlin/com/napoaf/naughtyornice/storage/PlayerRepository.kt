package com.napoaf.naughtyornice.storage

import com.napoaf.naughtyornice.models.PlayerData
import java.sql.ResultSet
import java.util.UUID

class PlayerRepository(private val db: Database) {

    suspend fun find(uuid: UUID): PlayerData? = db.withConnection { c ->
        c.prepareStatement("SELECT * FROM players WHERE uuid = ?").use { ps ->
            ps.setString(1, uuid.toString())
            ps.executeQuery().use { rs -> if (rs.next()) rs.toPlayerData() else null }
        }
    }

    suspend fun findAll(): List<PlayerData> = db.withConnection { c ->
        c.createStatement().use { st ->
            st.executeQuery("SELECT * FROM players").use { rs ->
                buildList { while (rs.next()) add(rs.toPlayerData()) }
            }
        }
    }

    suspend fun save(data: PlayerData) {
        db.withConnection { c ->
            c.prepareStatement(
                """
                INSERT INTO players (uuid, name, lives, eliminated, naughty, nice, voting_rights,
                                     naughty_since, nice_voting_rights, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    lives = excluded.lives,
                    eliminated = excluded.eliminated,
                    naughty = excluded.naughty,
                    nice = excluded.nice,
                    voting_rights = excluded.voting_rights,
                    naughty_since = excluded.naughty_since,
                    nice_voting_rights = excluded.nice_voting_rights,
                    updated_at = excluded.updated_at
                """.trimIndent()
            ).use { ps ->
                ps.setString(1, data.uuid.toString())
                ps.setString(2, data.name)
                ps.setInt(3, data.lives)
                ps.setInt(4, if (data.eliminated) 1 else 0)
                ps.setInt(5, if (data.naughty) 1 else 0)
                ps.setInt(6, if (data.nice) 1 else 0)
                ps.setInt(7, if (data.votingRights) 1 else 0)
                ps.setLong(8, data.naughtySince)
                ps.setInt(9, if (data.niceVotingRights) 1 else 0)
                ps.setLong(10, System.currentTimeMillis())
                ps.executeUpdate()
            }
        }
    }

    suspend fun count(): Int = db.withConnection { c ->
        c.createStatement().use { st ->
            st.executeQuery("SELECT COUNT(*) FROM players").use { rs -> if (rs.next()) rs.getInt(1) else 0 }
        }
    }

    private fun ResultSet.toPlayerData() = PlayerData(
        uuid = UUID.fromString(getString("uuid")),
        name = getString("name"),
        lives = getInt("lives"),
        eliminated = getInt("eliminated") == 1,
        naughty = getInt("naughty") == 1,
        nice = getInt("nice") == 1,
        votingRights = getInt("voting_rights") == 1,
        naughtySince = getLong("naughty_since"),
        niceVotingRights = getInt("nice_voting_rights") == 1,
    )
}
