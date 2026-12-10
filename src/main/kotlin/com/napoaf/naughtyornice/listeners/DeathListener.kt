package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.LifeChangeCause
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.PlayerDeathEvent

class DeathListener(private val plugin: NaughtyOrNice) : Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    fun onDeath(event: PlayerDeathEvent) {
        val player = event.entity
        val settings = plugin.settings
        if (!plugin.eventService.active || !settings.isEventWorld(player.world.name)) return

        val data = plugin.lives.get(player.uniqueId) ?: return
        if (data.eliminated) return

        // Players leave the Naughty List by dying.
        plugin.naughtyList.handleDeath(player.uniqueId)

        // The color is read before the life is removed, so a green dying loses a life under green rules.
        val cause = when {
            player.killer != null -> LifeChangeCause.DEATH_PVP
            player.lastDamageCause is EntityDamageByEntityEvent -> LifeChangeCause.DEATH_MOB
            else -> LifeChangeCause.DEATH_ENVIRONMENT
        }
        val removesLife = settings.deaths.losesLife(data.color, cause)
        if (settings.debug) {
            plugin.logger.info("Death of ${player.name} (${data.color}): $cause, removes life=$removesLife")
        }
        if (removesLife) plugin.lives.removeLives(player.uniqueId, 1, cause)
    }
}
