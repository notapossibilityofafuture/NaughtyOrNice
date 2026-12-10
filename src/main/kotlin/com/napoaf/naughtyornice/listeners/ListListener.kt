package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.events.PlayerLifeChangeEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

class ListListener(private val plugin: NaughtyOrNice) : Listener {

    // Eliminated players leave both lists.
    @EventHandler
    fun onLifeChange(event: PlayerLifeChangeEvent) {
        if (event.newLives <= 0) {
            plugin.lives.update(event.playerId) { it.copy(naughty = false, nice = false, naughtySince = 0L) }
        }
    }
}
