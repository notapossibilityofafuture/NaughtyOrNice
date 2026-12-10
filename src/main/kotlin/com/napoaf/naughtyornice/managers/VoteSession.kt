package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.UUID

/**
 * State of one voting session (open flag, votes, optional deadline), persisted in `event_state` under
 * `<prefix>.voting.*` so a restart does not lose it. [onTimeout] runs when the deadline passes.
 * Call from the main thread.
 */
class VoteSession(
    private val plugin: NaughtyOrNice,
    private val prefix: String,
    private val onTimeout: () -> Unit,
) {
    var open: Boolean = false
        private set
    var endsAt: Long = 0L
        private set
    val count: Int get() = votes.size

    private val votes = LinkedHashMap<UUID, UUID>() // voter -> target
    private var job: Job? = null

    fun hasVoted(voter: UUID): Boolean = votes.containsKey(voter)

    /** Startup only: restores the stored session. */
    fun load() {
        val (openText, voteText, endsText) = runBlocking {
            Triple(
                plugin.eventState.get("$prefix.voting.open"),
                plugin.eventState.get("$prefix.voting.votes"),
                plugin.eventState.get("$prefix.voting.ends-at"),
            )
        }
        open = openText == "true"
        endsAt = endsText?.toLongOrNull() ?: 0L
        votes.clear()
        if (!voteText.isNullOrBlank()) {
            for (pair in voteText.split(';')) {
                val parts = pair.split('=')
                if (parts.size == 2) runCatching { votes[UUID.fromString(parts[0])] = UUID.fromString(parts[1]) }
            }
        }
    }

    /** Shutdown only: blocking write of the state. */
    fun flush() {
        val isOpen = open
        val text = serialize()
        val ends = endsAt
        runBlocking { write(isOpen, text, ends) }
    }

    /** Opens a new session. A duration of 0 means it stays open until [close] is called. */
    fun start(durationSeconds: Long) {
        votes.clear()
        open = true
        endsAt = if (durationSeconds > 0L) System.currentTimeMillis() + durationSeconds * 1000L else 0L
        schedule()
        persist()
    }

    fun record(voter: UUID, target: UUID) {
        votes[voter] = target
        persist()
    }

    /** (Re)starts the deadline timer. Call after [load] and after /nn reload. */
    fun schedule() {
        job?.cancel()
        job = null
        if (!open || endsAt <= 0L) return
        job = plugin.scope.launch {
            delay((endsAt - System.currentTimeMillis()).coerceAtLeast(0L))
            job = null
            onTimeout()
        }
    }

    /** Closes the session and returns the votes (voter -> target). */
    fun close(): Map<UUID, UUID> {
        job?.cancel()
        job = null
        val snapshot = LinkedHashMap(votes)
        votes.clear()
        open = false
        endsAt = 0L
        persist()
        return snapshot
    }

    private fun serialize(): String = votes.entries.joinToString(";") { "${it.key}=${it.value}" }

    private fun persist() {
        val isOpen = open
        val text = serialize()
        val ends = endsAt
        plugin.scope.launch { write(isOpen, text, ends) }
    }

    private suspend fun write(isOpen: Boolean, votesText: String, ends: Long) {
        plugin.eventState.set("$prefix.voting.open", isOpen.toString())
        plugin.eventState.set("$prefix.voting.votes", votesText)
        plugin.eventState.set("$prefix.voting.ends-at", ends.toString())
    }
}
