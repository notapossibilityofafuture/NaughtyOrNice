package com.napoaf.naughtyornice.commands

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.AnswerResult
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

/** /answer <number or text>: the player's single answer to Santa Bot (the chat buttons run it too). */
class AnswerCommand(private val plugin: NaughtyOrNice) : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val m = plugin.messages
        val player = sender as? Player ?: run {
            m.send(sender, "vote-players-only")
            return true
        }
        val key = when (plugin.trivia.answer(player, args.joinToString(" "))) {
            AnswerResult.CORRECT -> "trivia-correct"
            AnswerResult.INCORRECT -> "trivia-incorrect"
            AnswerResult.NO_QUESTION -> "trivia-none-open"
            AnswerResult.NOT_ALLOWED -> "trivia-not-allowed"
            AnswerResult.ALREADY_ANSWERED -> "trivia-already"
            AnswerResult.INVALID_INPUT -> "trivia-invalid"
        }
        m.send(player, key)
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        if (args.size != 1) return emptyList()
        return (1..plugin.trivia.choiceCount()).map { it.toString() }.filter { it.startsWith(args[0]) }
    }
}
