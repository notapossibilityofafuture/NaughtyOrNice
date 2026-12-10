package com.napoaf.naughtyornice.services

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.PlayerData
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.entity.Player
import org.bukkit.scoreboard.Team

/**
 * Colors player names (name tag, tab list and glow outline) through scoreboard teams.
 * Priority: eliminated (gray), Nice List (pink), Naughty List (purple), then the life color.
 */
class NameColors(private val plugin: NaughtyOrNice) {

    private val teams = LinkedHashMap<String, Team>()

    fun setup() {
        val board = plugin.server.scoreboardManager?.mainScoreboard
        if (board == null) {
            plugin.logger.warning("Scoreboard manager unavailable, name colors disabled")
            return
        }
        val styles = linkedMapOf(
            "green" to NamedTextColor.GREEN,
            "yellow" to NamedTextColor.YELLOW,
            "red" to NamedTextColor.RED,
            "eliminated" to NamedTextColor.GRAY,
            "naughty" to NamedTextColor.DARK_PURPLE,
            "nice" to NamedTextColor.LIGHT_PURPLE,
        )
        for ((key, color) in styles) {
            val name = "nn_$key"
            val team = board.getTeam(name) ?: board.registerNewTeam(name)
            team.color(color)
            teams[key] = team
        }
    }

    fun update(player: Player, data: PlayerData) {
        val style = styleOf(data)
        val entry = player.name
        for ((key, team) in teams) {
            if (key != style) team.removeEntry(entry)
        }
        teams[style]?.addEntry(entry)
    }

    fun remove(player: Player) {
        teams.values.forEach { it.removeEntry(player.name) }
    }

    fun shutdown() {
        teams.values.forEach { runCatching { it.unregister() } }
        teams.clear()
    }

    private fun styleOf(data: PlayerData): String = when {
        data.eliminated -> "eliminated"
        data.nice -> "nice"
        data.naughty -> "naughty"
        else -> data.color.name.lowercase()
    }
}
