package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent

class ConnectionListener(private val plugin: NaughtyOrNice) : Listener {

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        plugin.lives.handleJoin(event.player)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        plugin.lives.handleQuit(event.player)
        plugin.protection.forget(event.player.uniqueId)
    }

    @EventHandler
    fun onRespawn(event: PlayerRespawnEvent) {
        val player = event.player
        // Changing game mode during the respawn event is unsafe, so do it next tick.
        plugin.server.scheduler.runTask(plugin, Runnable {
            if (player.isOnline) plugin.lives.applyState(player)
        })
    }
}
