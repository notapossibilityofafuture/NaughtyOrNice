package com.napoaf.naughtyornice.commands

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.VoteResult
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

/** /vote <player>: votes in whichever list vote is open (only one can be open at a time). */
class VoteCommand(private val plugin: NaughtyOrNice) : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val m = plugin.messages
        val voter = sender as? Player ?: run {
            m.send(sender, "vote-players-only")
            return true
        }
        val name = args.firstOrNull() ?: run {
            m.send(voter, "vote-usage")
            return true
        }
        val target = plugin.lives.findByName(name) ?: run {
            m.send(voter, "player-not-found", Placeholder.unparsed("player", name))
            return true
        }

        val result = if (plugin.niceList.votingOpen) {
            plugin.niceList.castVote(voter, target)
        } else {
            plugin.naughtyList.castVote(voter, target)
        }
        val key = when (result) {
            VoteResult.OK -> "vote-ok"
            VoteResult.DISABLED -> "vote-disabled"
            VoteResult.CLOSED -> "vote-closed"
            VoteResult.NO_RIGHTS -> "vote-no-rights"
            VoteResult.ALREADY_VOTED -> "vote-already"
            VoteResult.SELF_VOTE -> "vote-self"
            VoteResult.VOTER_ELIMINATED -> "vote-voter-eliminated"
            VoteResult.TARGET_ELIMINATED -> "vote-target-eliminated"
            VoteResult.TARGET_RED -> "vote-target-red"
            VoteResult.TARGET_NICE -> "vote-target-nice"
            VoteResult.TARGET_ALREADY_NAUGHTY -> "vote-target-naughty"
            VoteResult.TARGET_ALREADY_NICE -> "vote-target-already-nice"
            VoteResult.TARGET_NAUGHTY -> "vote-target-naughty-nice"
        }
        m.send(voter, key, Placeholder.unparsed("player", target.name))
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        if (args.size != 1) return emptyList()
        return plugin.lives.all()
            .filter { !it.eliminated && !it.nice && it.color != LifeColor.RED }
            .map { it.name }
            .filter { it.startsWith(args[0], ignoreCase = true) }
    }
}
