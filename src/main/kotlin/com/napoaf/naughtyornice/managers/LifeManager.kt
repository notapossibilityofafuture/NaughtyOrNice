package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.events.PlayerLifeChangeEvent
import com.napoaf.naughtyornice.models.LifeChangeCause
import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.utils.textColor
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.GameMode
import org.bukkit.entity.Player
import java.util.UUID

/**
 * Source of truth for player lives. All players are kept in memory (about 20 rows) and every change
 * is written to SQLite asynchronously. Call everything from the main thread.
 */
class LifeManager(private val plugin: NaughtyOrNice) {

    private val cache = HashMap<UUID, PlayerData>()

    /** Startup only: reads every stored player. */
    fun loadAll() {
        val stored = runBlocking { plugin.players.findAll() }
        cache.clear()
        stored.forEach { cache[it.uuid] = it }
        plugin.logger.info("Loaded ${cache.size} stored players")
    }

    /** Shutdown only: writes everything and waits for it. */
    fun flush() {
        runBlocking { cache.values.forEach { plugin.players.save(it) } }
    }

    fun get(uuid: UUID): PlayerData? = cache[uuid]

    fun findByName(name: String): PlayerData? =
        cache.values.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun all(): List<PlayerData> = cache.values.toList()

    fun colorOf(uuid: UUID): LifeColor? = cache[uuid]?.color

    fun handleJoin(player: Player) {
        val existing = cache[player.uniqueId]
        val data = when {
            existing == null ->
                PlayerData(player.uniqueId, player.name, plugin.settings.startingLives).also { store(it) }
            existing.name != player.name ->
                existing.copy(name = player.name).also { store(it) }
            else -> existing
        }
        // A revived player who was offline keeps spectator mode from the server; undo it.
        if (!data.eliminated && player.gameMode == GameMode.SPECTATOR && !player.hasPermission("naughtynice.admin")) {
            player.gameMode = GameMode.SURVIVAL
        }
        applyState(player, data)
    }

    fun handleQuit(player: Player) {
        plugin.nameColors.remove(player)
    }

    /** Re-applies name color and spectator mode for an online player. */
    fun applyState(player: Player) {
        cache[player.uniqueId]?.let { applyState(player, it) }
    }

    /** Generic update for systems like the Naughty/Nice lists. Saves and refreshes visuals. */
    fun update(uuid: UUID, transform: (PlayerData) -> PlayerData): PlayerData? {
        val old = cache[uuid] ?: return null
        val updated = transform(old)
        if (updated == old) return old
        store(updated)
        plugin.server.getPlayer(uuid)?.let { applyState(it, updated) }
        return updated
    }

    fun setLives(uuid: UUID, lives: Int, cause: LifeChangeCause): PlayerData? {
        val old = cache[uuid] ?: return null
        val target = lives.coerceIn(0, LifeColor.MAX_LIVES)
        val updated = update(uuid) { it.copy(lives = target, eliminated = target == 0) } ?: return null
        if (updated.lives == old.lives && updated.eliminated == old.eliminated) return updated

        plugin.server.pluginManager.callEvent(
            PlayerLifeChangeEvent(uuid, updated.name, old.lives, updated.lives, cause)
        )

        val online = plugin.server.getPlayer(uuid)
        if (online != null) {
            plugin.messages.send(
                online, "life-changed",
                Placeholder.component("lives", Component.text(updated.lives, updated.color.textColor()))
            )
            if (!updated.eliminated && old.eliminated && !online.isDead) online.gameMode = GameMode.SURVIVAL
        }
        if (updated.eliminated && !old.eliminated) {
            plugin.server.broadcast(plugin.messages.get("eliminated", Placeholder.unparsed("player", updated.name)))
        }
        return updated
    }

    fun removeLives(uuid: UUID, amount: Int, cause: LifeChangeCause): PlayerData? {
        val current = cache[uuid] ?: return null
        return setLives(uuid, current.lives - amount, cause)
    }

    private fun store(data: PlayerData) {
        cache[data.uuid] = data
        plugin.scope.launch { plugin.players.save(data) }
    }

    private fun applyState(player: Player, data: PlayerData) {
        plugin.nameColors.update(player, data)
        if (data.eliminated && !player.isDead && player.gameMode != GameMode.SPECTATOR) {
            player.gameMode = GameMode.SPECTATOR
        }
    }
}
