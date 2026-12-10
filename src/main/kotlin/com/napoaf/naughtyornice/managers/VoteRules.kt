package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.models.VoteResult

/** Validation of a single vote as pure functions. The first failing check wins. */
object VoteRules {

    /** Naughty List vote. Voting rights come from the nightly trivia; self-voting is impossible. */
    fun validate(
        votingEnabled: Boolean,
        votingOpen: Boolean,
        voter: PlayerData,
        target: PlayerData,
        alreadyVoted: Boolean,
    ): VoteResult {
        if (!votingEnabled) return VoteResult.DISABLED
        if (!votingOpen) return VoteResult.CLOSED
        if (voter.eliminated) return VoteResult.VOTER_ELIMINATED
        if (!voter.votingRights) return VoteResult.NO_RIGHTS
        if (alreadyVoted) return VoteResult.ALREADY_VOTED
        if (voter.uuid == target.uuid) return VoteResult.SELF_VOTE
        if (target.eliminated) return VoteResult.TARGET_ELIMINATED
        if (target.color == LifeColor.RED) return VoteResult.TARGET_RED
        if (target.nice) return VoteResult.TARGET_NICE
        if (target.naughty) return VoteResult.TARGET_ALREADY_NAUGHTY
        return VoteResult.OK
    }

    /**
     * Nice List vote: everyone who answered the Nice List trivia correctly can vote. Whether voters may
     * vote for themselves is NOT confirmed by the organizer, so it is a config option ([allowSelfVote]).
     */
    fun validateNice(
        votingOpen: Boolean,
        voter: PlayerData,
        target: PlayerData,
        alreadyVoted: Boolean,
        allowSelfVote: Boolean,
    ): VoteResult {
        if (!votingOpen) return VoteResult.CLOSED
        if (voter.eliminated) return VoteResult.VOTER_ELIMINATED
        if (!voter.niceVotingRights) return VoteResult.NO_RIGHTS
        if (alreadyVoted) return VoteResult.ALREADY_VOTED
        if (voter.uuid == target.uuid && !allowSelfVote) return VoteResult.SELF_VOTE
        if (target.eliminated) return VoteResult.TARGET_ELIMINATED
        if (target.color == LifeColor.RED) return VoteResult.TARGET_RED
        if (target.nice) return VoteResult.TARGET_ALREADY_NICE
        if (target.naughty) return VoteResult.TARGET_NAUGHTY
        return VoteResult.OK
    }
}
