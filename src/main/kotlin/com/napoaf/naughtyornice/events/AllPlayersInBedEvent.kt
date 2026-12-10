package com.napoaf.naughtyornice.events

import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/** Fired when every eligible player of the night world is in bed. Santa Bot (trivia) starts from this. */
class AllPlayersInBedEvent(val worldName: String) : Event() {

    override fun getHandlers(): HandlerList = HANDLERS

    companion object {
        @JvmField
        val HANDLERS = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = HANDLERS
    }
}
