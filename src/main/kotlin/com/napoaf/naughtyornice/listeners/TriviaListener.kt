package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.events.AllPlayersInBedEvent
import org.bukkit.entity.Player
import org.bukkit.entity.Snowball
import org.bukkit.entity.Snowman
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.world.EntitiesLoadEvent

class TriviaListener(private val plugin: NaughtyOrNice) : Listener {

    // The night system says everyone is in bed: Santa Bot appears.
    @EventHandler
    fun onAllInBed(event: AllPlayersInBedEvent) {
        plugin.trivia.onAllInBed()
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        // A moment later, so the join messages do not bury the question.
        plugin.server.scheduler.runTaskLater(plugin, Runnable { if (player.isOnline) plugin.trivia.onJoin(player) }, 40L)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        // After the player is gone, the open question may be complete.
        plugin.server.scheduler.runTask(plugin, Runnable { plugin.trivia.recheck() })
    }

    // Evil Snowmen found after a restart are removed.
    @EventHandler
    fun onEntitiesLoad(event: EntitiesLoadEvent) {
        val entities = event.entities
        plugin.server.scheduler.runTask(plugin, Runnable { plugin.evilSnowmen.cleanupLoaded(entities) })
    }

    // Vanilla snow golem snowballs do no damage: Evil Snowmen's hits use the configured damage.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onSnowballHit(event: EntityDamageByEntityEvent) {
        val ball = event.damager as? Snowball ?: return
        val shooter = ball.shooter as? Snowman ?: return
        if (!plugin.evilSnowmen.isEvil(shooter)) return
        val victim = event.entity as? Player ?: return
        event.damage = if (plugin.evilSnowmen.mayAttack(victim)) plugin.settings.evilSnowmen.snowballDamage else 0.0
    }
}
