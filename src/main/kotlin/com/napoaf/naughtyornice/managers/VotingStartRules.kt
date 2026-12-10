package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.VotingStart

/** When a voting session may be opened, as pure functions. */
object VotingStartRules {

    fun naughty(sessionAllows: Boolean, alreadyOpen: Boolean, otherVoteOpen: Boolean): VotingStart = when {
        !sessionAllows -> VotingStart.SESSION_DISABLED
        alreadyOpen -> VotingStart.ALREADY_OPEN
        otherVoteOpen -> VotingStart.OTHER_VOTE_OPEN
        else -> VotingStart.STARTED
    }

    /** The Nice List vote happens only once, and only in sessions whose profile allows it (session 2). */
    fun nice(sessionAllows: Boolean, alreadyOpen: Boolean, alreadyDone: Boolean, otherVoteOpen: Boolean): VotingStart = when {
        !sessionAllows -> VotingStart.SESSION_DISABLED
        alreadyOpen -> VotingStart.ALREADY_OPEN
        alreadyDone -> VotingStart.ALREADY_DONE
        otherVoteOpen -> VotingStart.OTHER_VOTE_OPEN
        else -> VotingStart.STARTED
    }
}
