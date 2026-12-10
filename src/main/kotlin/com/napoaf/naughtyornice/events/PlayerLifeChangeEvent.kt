package com.napoaf.naughtyornice.events

import com.napoaf.naughtyornice.models.LifeChangeCause
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import java.util.UUID

/** Fired after a player's lives changed. Red Winter and other systems can listen to this. */
class PlayerLifeChangeEvent(
    val playerId: UUID,
    val playerName: String,
    val oldLives: Int,
    val newLives: Int,
    val cause: LifeChangeCause,
) : Event() {

    override fun getHandlers(): HandlerList = HANDLERS

    companion object {
        @JvmField
        val HANDLERS = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = HANDLERS
    }
}
