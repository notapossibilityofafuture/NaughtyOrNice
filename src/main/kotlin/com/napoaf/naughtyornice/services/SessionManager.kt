package com.napoaf.naughtyornice.services

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.SessionProfile
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The current event session (1-3), persisted in SQLite. Session rules live in config.yml under `sessions`.
 * Later phases (trivia difficulty, snow rate, rewards, Red Winter) read their per-session values from here.
 */
class SessionManager(private val plugin: NaughtyOrNice) {

    var current: Int = 1
        private set

    val profile: SessionProfile get() = plugin.settings.sessionProfile(current)

    fun load() {
        val stored = runBlocking { plugin.eventState.get(KEY) }?.toIntOrNull() ?: 1
        current = stored.coerceIn(1, MAX)
    }

    /** Returns false when [session] is not 1..3. */
    fun set(session: Int): Boolean {
        if (session !in 1..MAX) return false
        current = session
        plugin.scope.launch { plugin.eventState.set(KEY, session.toString()) }
        return true
    }

    fun flush() {
        val value = current
        runBlocking { plugin.eventState.set(KEY, value.toString()) }
    }

    companion object {
        const val MAX = 3
        private const val KEY = "session.current"
    }
}
