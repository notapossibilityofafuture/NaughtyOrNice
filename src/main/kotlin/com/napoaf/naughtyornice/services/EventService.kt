package com.napoaf.naughtyornice.services

import com.napoaf.naughtyornice.NaughtyOrNice
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** Whether the event is running. Persisted so a restart does not stop the event. */
class EventService(private val plugin: NaughtyOrNice) {

    var active: Boolean = false
        private set

    fun load() {
        active = runBlocking { plugin.eventState.get(KEY) } == "true"
    }

    fun setActive(value: Boolean) {
        active = value
        plugin.scope.launch { plugin.eventState.set(KEY, value.toString()) }
    }

    /** Blocking write used on shutdown. */
    fun flush() {
        runBlocking { plugin.eventState.set(KEY, active.toString()) }
    }

    private companion object {
        const val KEY = "active"
    }
}
