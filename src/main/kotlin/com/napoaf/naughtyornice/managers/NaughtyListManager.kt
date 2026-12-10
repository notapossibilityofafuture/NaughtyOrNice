package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.ListChange
import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.models.VoteResult
import com.napoaf.naughtyornice.models.VotingRightsExpiry
import com.napoaf.naughtyornice.models.VotingStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID

/**
 * Naughty List: voting sessions, selection, removal and visual effects.
 * Independent from the trivia system: Santa Bot only has to call [setVotingRights].
 * The night system must call [onSunrise] when the night ends. Call from the main thread.
 */
class NaughtyListManager(private val plugin: NaughtyOrNice) {

    private val session = VoteSession(plugin, "naughty") { endVoting() }
    private var glowJob: Job? = null

    val votingOpen: Boolean get() = session.open
    val votingEndsAt: Long get() = session.endsAt
    val votesCast: Int get() = session.count

    // ---------- lifecycle ----------

    fun load() = session.load()

    /** Starts (or restarts after /nn reload) the voting timer and the glow task. */
    fun start() {
        session.schedule()
        startGlow()
    }

    fun flush() = session.flush()

    // ---------- voting ----------

    fun startVoting(): VotingStart {
        val result = VotingStartRules.naughty(
            sessionAllows = plugin.sessions.profile.naughtyVoting,
            alreadyOpen = session.open,
            otherVoteOpen = plugin.niceList.votingOpen,
        )
        if (result != VotingStart.STARTED) return result
        session.start(plugin.settings.naughtyList.votingDurationSeconds)
        plugin.server.broadcast(plugin.messages.get("naughty-vote-started"))
        return VotingStart.STARTED
    }

    fun castVote(voter: Player, target: PlayerData): VoteResult {
        val voterData = plugin.lives.get(voter.uniqueId) ?: return VoteResult.CLOSED
        val result = VoteRules.validate(
            votingEnabled = plugin.sessions.profile.naughtyVoting,
            votingOpen = session.open,
            voter = voterData,
            target = target,
            alreadyVoted = session.hasVoted(voter.uniqueId),
        )
        if (result == VoteResult.OK) session.record(voter.uniqueId, target.uuid)
        return result
    }

    /** Closes the session, picks the most voted players (random tie-break) and puts them on the list. */
    fun endVoting(): List<PlayerData> {
        if (!session.open) return emptyList()
        val cfg = plugin.settings.naughtyList
        val votes = session.close()

        // Eligibility is checked again now: a target may have turned red or joined a list since the vote.
        val picked = VoteTally.select(
            votes = VoteTally.targetsExcludingSelfVotes(votes),
            eligible = { id -> plugin.lives.get(id)?.let { ListRules.canBeVotedOntoNaughty(it) } == true },
            size = cfg.listSize,
        )
        val selected = picked.mapNotNull { (id, count) -> plugin.lives.get(id)?.let { it to count } }
        selected.forEach { (data, _) -> setNaughty(data.uuid, true) }

        if (cfg.votingRightsExpiry == VotingRightsExpiry.VOTING_END) clearVotingRights()

        if (selected.isEmpty()) {
            plugin.server.broadcast(plugin.messages.get("naughty-none"))
        } else {
            val text = selected.joinToString(", ") { (data, count) -> "${data.name} ($count)" }
            plugin.server.broadcast(plugin.messages.get("naughty-selected", Placeholder.unparsed("players", text)))
        }
        return selected.mapNotNull { (data, _) -> plugin.lives.get(data.uuid) }
    }

    fun setVotingRights(uuid: UUID, value: Boolean): Boolean =
        plugin.lives.update(uuid) { it.copy(votingRights = value) } != null

    // ---------- list management ----------

    fun list(): List<PlayerData> = plugin.lives.all().filter { it.naughty }

    fun add(uuid: UUID): ListChange {
        val data = plugin.lives.get(uuid) ?: return ListChange.UNKNOWN
        val result = ListRules.addToNaughty(data)
        if (result == ListChange.OK) setNaughty(uuid, true)
        return result
    }

    fun remove(uuid: UUID): ListChange {
        val data = plugin.lives.get(uuid) ?: return ListChange.UNKNOWN
        if (!data.naughty) return ListChange.UNCHANGED
        setNaughty(uuid, false)
        return ListChange.OK
    }

    /** Players leave the list by dying (configurable). */
    fun handleDeath(uuid: UUID) {
        if (!plugin.settings.naughtyList.removeOnDeath) return
        if (plugin.lives.get(uuid)?.naughty == true) setNaughty(uuid, false)
    }

    /**
     * Naughty players who survive until sunrise are removed automatically.
     * Called by the night system (a later phase); `/nn naughty sunrise` calls it for testing.
     * Returns how many players were removed.
     */
    fun onSunrise(): Int {
        val toRemove = ListRules.naughtyToRemoveAtSunrise(plugin.lives.all())
        toRemove.forEach { setNaughty(it.uuid, false) }
        if (plugin.settings.naughtyList.votingRightsExpiry == VotingRightsExpiry.SUNRISE) clearVotingRights()
        return toRemove.size
    }

    // ---------- internals ----------

    private fun clearVotingRights() {
        plugin.lives.all().filter { it.votingRights }.forEach { d ->
            plugin.lives.update(d.uuid) { it.copy(votingRights = false) }
        }
    }

    private fun setNaughty(uuid: UUID, value: Boolean) {
        val old = plugin.lives.get(uuid) ?: return
        if (old.naughty == value) return
        plugin.lives.update(uuid) {
            it.copy(naughty = value, naughtySince = if (value) System.currentTimeMillis() else 0L)
        }
        plugin.server.getPlayer(uuid)?.let { plugin.messages.send(it, if (value) "naughty-added" else "naughty-removed") }
    }

    // Purple names glow periodically so everyone can find them.
    private fun startGlow() {
        glowJob?.cancel()
        glowJob = null
        val cfg = plugin.settings.naughtyList
        if (cfg.glowIntervalSeconds <= 0L) return
        glowJob = plugin.scope.launch {
            while (isActive) {
                delay(cfg.glowIntervalSeconds * 1000L)
                if (!plugin.eventService.active) continue
                val ticks = (cfg.glowDurationSeconds * 20L).toInt()
                for (data in list()) {
                    plugin.server.getPlayer(data.uuid)?.addPotionEffect(
                        PotionEffect(PotionEffectType.GLOWING, ticks, 0, false, false)
                    )
                }
            }
        }
    }
}
