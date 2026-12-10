package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.ListChange
import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.models.VoteResult
import com.napoaf.naughtyornice.models.VotingStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.entity.Player
import java.util.UUID

/**
 * Nice List. Confirmed: pink name, complete immunity (enforced first in ProtectionRules), reds cannot be
 * added, and the 3 members are chosen by a one-time vote (Session 2) of everyone who answered the Nice
 * List trivia correctly: the players with the most votes win, ties broken randomly.
 *
 * NOT implemented, separate and unconfirmed: the extra-life decision by the three members, and how long
 * membership lasts (members stay until an admin removes them).
 */
class NiceListManager(private val plugin: NaughtyOrNice) {

    private val session = VoteSession(plugin, "nice") { endVoting() }
    private var voteDone = false

    val votingOpen: Boolean get() = session.open
    val votingEndsAt: Long get() = session.endsAt
    val votesCast: Int get() = session.count

    // ---------- lifecycle ----------

    fun load() {
        session.load()
        voteDone = runBlocking { plugin.eventState.get(KEY_DONE) } == "true"
    }

    fun start() = session.schedule()

    fun flush() {
        session.flush()
        val done = voteDone
        runBlocking { plugin.eventState.set(KEY_DONE, done.toString()) }
    }

    // ---------- voting ----------

    fun startVoting(): VotingStart {
        val result = VotingStartRules.nice(
            sessionAllows = plugin.sessions.profile.niceVoting,
            alreadyOpen = session.open,
            alreadyDone = voteDone,
            otherVoteOpen = plugin.naughtyList.votingOpen,
        )
        if (result != VotingStart.STARTED) return result
        setDone(true)
        session.start(plugin.settings.niceList.votingDurationSeconds)
        plugin.server.broadcast(plugin.messages.get("nice-vote-started"))
        return VotingStart.STARTED
    }

    /** Admin escape hatch: allows the one-time vote to be held again. Refused while a vote is open. */
    fun resetVoting(): Boolean {
        if (session.open) return false
        setDone(false)
        return true
    }

    fun castVote(voter: Player, target: PlayerData): VoteResult {
        val voterData = plugin.lives.get(voter.uniqueId) ?: return VoteResult.CLOSED
        val result = VoteRules.validateNice(
            votingOpen = session.open,
            voter = voterData,
            target = target,
            alreadyVoted = session.hasVoted(voter.uniqueId),
            allowSelfVote = plugin.settings.niceList.allowSelfVote,
        )
        if (result == VoteResult.OK) session.record(voter.uniqueId, target.uuid)
        return result
    }

    /** Closes the vote and adds the most voted players (random tie-break) to the Nice List. */
    fun endVoting(): List<PlayerData> {
        if (!session.open) return emptyList()
        val cfg = plugin.settings.niceList
        val votes = session.close()

        val targets = if (cfg.allowSelfVote) votes.values.toList() else VoteTally.targetsExcludingSelfVotes(votes)
        // Eligibility is checked again now: a target may have turned red or joined a list since the vote.
        val picked = VoteTally.select(
            votes = targets,
            eligible = { id -> plugin.lives.get(id)?.let { ListRules.canBeVotedOntoNice(it) } == true },
            size = cfg.listSize,
        )
        val selected = picked.mapNotNull { (id, count) -> plugin.lives.get(id)?.let { it to count } }
        selected.forEach { (data, _) -> setNice(data.uuid, true) }

        // The Nice List trivia rights are used up with the vote.
        plugin.lives.all().filter { it.niceVotingRights }.forEach { d ->
            plugin.lives.update(d.uuid) { it.copy(niceVotingRights = false) }
        }

        if (selected.isEmpty()) {
            plugin.server.broadcast(plugin.messages.get("nice-none"))
        } else {
            val text = selected.joinToString(", ") { (data, count) -> "${data.name} ($count)" }
            plugin.server.broadcast(plugin.messages.get("nice-selected", Placeholder.unparsed("players", text)))
        }
        return selected.mapNotNull { (data, _) -> plugin.lives.get(data.uuid) }
    }

    fun setVotingRights(uuid: UUID, value: Boolean): Boolean =
        plugin.lives.update(uuid) { it.copy(niceVotingRights = value) } != null

    // ---------- list management (admin) ----------

    fun list(): List<PlayerData> = plugin.lives.all().filter { it.nice }

    fun add(uuid: UUID): ListChange {
        val data = plugin.lives.get(uuid) ?: return ListChange.UNKNOWN
        val result = ListRules.addToNice(data)
        if (result == ListChange.OK) setNice(uuid, true)
        return result
    }

    fun remove(uuid: UUID): ListChange {
        val data = plugin.lives.get(uuid) ?: return ListChange.UNKNOWN
        if (!data.nice) return ListChange.UNCHANGED
        setNice(uuid, false)
        return ListChange.OK
    }

    // ---------- internals ----------

    private fun setNice(uuid: UUID, value: Boolean) {
        plugin.lives.update(uuid) { it.copy(nice = value) }
        plugin.server.getPlayer(uuid)?.let { plugin.messages.send(it, if (value) "nice-added" else "nice-removed") }
    }

    private fun setDone(value: Boolean) {
        voteDone = value
        plugin.scope.launch { plugin.eventState.set(KEY_DONE, value.toString()) }
    }

    private companion object {
        const val KEY_DONE = "nice.vote.done"
    }
}
