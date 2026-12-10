package com.napoaf.naughtyornice.commands

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.LifeChangeCause
import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.ListChange
import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.models.TriviaKind
import com.napoaf.naughtyornice.models.TriviaStart
import com.napoaf.naughtyornice.models.VotingStart
import com.napoaf.naughtyornice.utils.textColor
import kotlinx.coroutines.launch
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import java.util.UUID

class NnCommand(private val plugin: NaughtyOrNice) : CommandExecutor, TabCompleter {

    private val m get() = plugin.messages

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        when (args.firstOrNull()?.lowercase()) {
            null, "help" -> if (require(sender, ADMIN)) help(sender)
            "reload" -> if (require(sender, ADMIN)) {
                plugin.reloadAll()
                m.send(sender, "reloaded")
            }
            "status" -> if (require(sender, ADMIN)) status(sender)
            "start" -> if (require(sender, EVENTS)) setEvent(sender, true)
            "stop" -> if (require(sender, EVENTS)) setEvent(sender, false)
            "session" -> if (require(sender, EVENTS)) session(sender, args)
            "night" -> if (require(sender, EVENTS)) night(sender, args)
            "trivia" -> if (require(sender, TRIVIA)) trivia(sender, args)
            "snow" -> if (require(sender, EVENTS)) snow(sender, args)
            "lives" -> if (require(sender, LIVES)) lives(sender, args)
            "naughty" -> if (require(sender, LISTS)) naughty(sender, args)
            "nice" -> if (require(sender, LISTS)) nice(sender, args)
            else -> m.send(sender, "unknown-command")
        }
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        val sub = args[0].lowercase()
        val options: List<String> = when {
            args.size == 1 -> buildList {
                if (sender.hasPermission(ADMIN)) addAll(listOf("help", "reload", "status"))
                if (sender.hasPermission(EVENTS)) addAll(listOf("start", "stop", "session", "night", "snow"))
                if (sender.hasPermission(LIVES)) add("lives")
                if (sender.hasPermission(LISTS)) addAll(listOf("naughty", "nice"))
                if (sender.hasPermission(TRIVIA)) add("trivia")
            }
            sub == "snow" && sender.hasPermission(EVENTS) -> if (args.size == 2) listOf("toggle", "status") else emptyList()
            sub == "trivia" && sender.hasPermission(TRIVIA) -> when (args.size) {
                2 -> listOf("start", "stop", "next", "status", "snowmen")
                3 -> when (args[1].lowercase()) {
                    "start" -> listOf("nightly", "nice")
                    "snowmen" -> listOf("spawn", "clear")
                    else -> emptyList()
                }
                else -> emptyList()
            }
            sub == "night" && sender.hasPermission(EVENTS) ->
                if (args.size == 2) listOf("status", "trigger", "endtrivia", "skip", "reset") else emptyList()
            sub == "session" && sender.hasPermission(EVENTS) -> if (args.size == 2) listOf("1", "2", "3") else emptyList()
            sub == "lives" && sender.hasPermission(LIVES) -> when (args.size) {
                2 -> MODIFIERS.toList() + playerNames()
                3 -> if (args[1].lowercase() in MODIFIERS) playerNames() else emptyList()
                4 -> if (args[1].lowercase() in MODIFIERS) listOf("1", "2", "3") else emptyList()
                else -> emptyList()
            }
            (sub == "naughty" || sub == "nice") && sender.hasPermission(LISTS) -> when (args.size) {
                2 -> if (sub == "naughty") NAUGHTY_SUBS else NICE_SUBS
                3 -> if (args[1].lowercase() in listOf("add", "remove", "rights")) playerNames() else emptyList()
                4 -> if (args[1].equals("rights", ignoreCase = true)) listOf("on", "off") else emptyList()
                else -> emptyList()
            }
            else -> emptyList()
        }
        return options.filter { it.startsWith(args.last(), ignoreCase = true) }
    }

    private fun require(sender: CommandSender, permission: String): Boolean {
        if (sender.hasPermission(permission)) return true
        m.send(sender, "no-permission")
        return false
    }

    private fun help(sender: CommandSender) {
        val keys = listOf(
            "help-header", "help-help", "help-reload", "help-status", "help-start", "help-session", "help-night", "help-trivia", "help-snow",
            "help-lives", "help-naughty", "help-nice", "help-vote",
        )
        keys.forEach { m.send(sender, it) }
    }

    private fun status(sender: CommandSender) {
        plugin.scope.launch {
            val stored = plugin.players.count()
            // Back on the main thread here (see MainThreadDispatcher).
            val event = if (plugin.eventService.active) "<green>ACTIVE</green>" else "<red>INACTIVE</red>"
            m.send(
                sender, "status",
                Placeholder.unparsed("version", plugin.pluginMeta.version),
                Placeholder.parsed("event", event),
                Placeholder.unparsed("session", plugin.sessions.current.toString()),
                Placeholder.unparsed("players", stored.toString()),
                Placeholder.unparsed("lives", plugin.settings.startingLives.toString()),
            )
        }
    }

    private fun setEvent(sender: CommandSender, start: Boolean) {
        if (plugin.eventService.active == start) {
            m.send(sender, if (start) "event-already-active" else "event-not-active")
            return
        }
        plugin.eventService.setActive(start)
        plugin.server.broadcast(m.get(if (start) "event-started" else "event-stopped"))
    }

    // ---------- /nn session ----------

    private fun session(sender: CommandSender, args: Array<out String>) {
        if (args.size > 2) return m.send(sender, "session-invalid")
        if (args.size == 2) {
            val number = args[1].toIntOrNull()
            if (number == null || !plugin.sessions.set(number)) return m.send(sender, "session-invalid")
        }
        val profile = plugin.sessions.profile
        m.send(
            sender, "session-info",
            Placeholder.unparsed("session", plugin.sessions.current.toString()),
            Placeholder.parsed("naughty", yesNo(profile.naughtyVoting)),
            Placeholder.parsed("nice", yesNo(profile.niceVoting)),
        )
    }

    private fun yesNo(value: Boolean): String = if (value) "<green>yes</green>" else "<red>no</red>"

    // ---------- /nn snow ----------

    private fun snow(sender: CommandSender, args: Array<out String>) {
        val snow = plugin.snow
        when (args.getOrNull(1)?.lowercase()) {
            "toggle" -> m.send(sender, "snow-toggled", Placeholder.parsed("state", onOff(snow.toggle())))
            "status" -> m.send(
                sender, "snow-status",
                Placeholder.parsed("state", onOff(snow.active)),
                Placeholder.unparsed("multiplier", plugin.sessions.profile.snowMultiplier.toString()),
                Placeholder.unparsed("worlds", snow.snowWorldNames().joinToString(", ").ifEmpty { "-" }),
                Placeholder.unparsed("changes", snow.lastChanges.toString()),
            )
            else -> m.send(sender, "snow-usage")
        }
    }

    private fun onOff(value: Boolean): String = if (value) "<green>ON</green>" else "<red>OFF</red>"

    // ---------- /nn trivia ----------

    private fun trivia(sender: CommandSender, args: Array<out String>) {
        val trivia = plugin.trivia
        when (args.getOrNull(1)?.lowercase()) {
            "start" -> {
                val kind = when (args.getOrNull(2)?.lowercase()) {
                    null, "nightly" -> TriviaKind.NIGHTLY
                    "nice" -> TriviaKind.NICE
                    else -> return m.send(sender, "trivia-usage")
                }
                reportTriviaStart(sender, trivia.begin(kind))
            }
            "stop" -> m.send(sender, if (trivia.stop()) "trivia-stopped-admin" else "trivia-none-open")
            "next" -> reportTriviaStart(sender, trivia.next())
            "status" -> {
                val status = trivia.status()
                m.send(
                    sender, "trivia-status",
                    Placeholder.parsed("state", if (status.open) "<green>OPEN</green>" else "<red>CLOSED</red>"),
                    Placeholder.unparsed("kind", status.kind?.name ?: "-"),
                    Placeholder.unparsed("question", status.questionId ?: "-"),
                    Placeholder.unparsed("answered", "${status.answered}/${status.participants}"),
                    Placeholder.unparsed("snowmen", plugin.evilSnowmen.aliveCount.toString()),
                )
            }
            "snowmen" -> when (args.getOrNull(2)?.lowercase()) {
                "spawn" -> m.send(sender, "snowmen-spawned", Placeholder.unparsed("count", plugin.evilSnowmen.spawnEncounter().toString()))
                "clear" -> m.send(sender, "snowmen-cleared", Placeholder.unparsed("count", plugin.evilSnowmen.clear().toString()))
                else -> m.send(sender, "trivia-usage")
            }
            else -> m.send(sender, "trivia-usage")
        }
    }

    private fun reportTriviaStart(sender: CommandSender, result: TriviaStart) {
        val key = when (result) {
            TriviaStart.STARTED -> return // the question is on every player's screen
            TriviaStart.ALREADY_OPEN -> "trivia-already-open"
            TriviaStart.DISABLED -> "trivia-disabled"
            TriviaStart.NO_QUESTION -> "trivia-no-question"
        }
        m.send(sender, key)
    }

    // ---------- /nn night ----------

    private fun night(sender: CommandSender, args: Array<out String>) {
        val night = plugin.night
        when (args.getOrNull(1)?.lowercase()) {
            "status" -> m.send(
                sender, "night-status",
                Placeholder.unparsed("phase", night.phase.name),
                Placeholder.unparsed("sleeping", night.sleepingCount().toString()),
                Placeholder.unparsed("eligible", night.eligibleCount().toString()),
            )
            "trigger" -> m.send(sender, if (night.trigger()) "night-triggered" else "night-not-ready")
            "endtrivia" -> m.send(sender, if (night.completeTrivia()) "night-trivia-done" else "night-not-ready")
            "skip" -> m.send(sender, if (night.skipToSunrise()) "night-skipped" else "night-world-missing")
            "reset" -> {
                night.reset()
                m.send(sender, "night-reset")
            }
            else -> m.send(sender, "night-usage")
        }
    }

    // ---------- /nn lives ----------

    private fun lives(sender: CommandSender, args: Array<out String>) {
        val action = args.getOrNull(1)?.lowercase() ?: return m.send(sender, "usage-lives")
        val isModifier = action in MODIFIERS
        when {
            args.size == 2 && !isModifier -> showLives(sender, args[1])
            args.size == 4 && isModifier -> modifyLives(sender, action, args[2], args[3])
            else -> m.send(sender, "usage-lives")
        }
    }

    private fun showLives(sender: CommandSender, name: String) {
        val target = resolve(name) ?: return m.send(sender, "player-not-found", Placeholder.unparsed("player", name))
        m.send(
            sender, "lives-info",
            Placeholder.unparsed("player", target.name),
            Placeholder.component("lives", livesComponent(target)),
        )
    }

    private fun modifyLives(sender: CommandSender, action: String, name: String, amountArg: String) {
        val amount = amountArg.toIntOrNull()
        val minimum = if (action == "set") 0 else 1
        if (amount == null || amount !in minimum..LifeColor.MAX_LIVES) return m.send(sender, "invalid-amount")
        val target = resolve(name) ?: return m.send(sender, "player-not-found", Placeholder.unparsed("player", name))

        val newLives = when (action) {
            "set" -> amount
            "add" -> target.lives + amount
            else -> target.lives - amount
        }
        val result = plugin.lives.setLives(target.uuid, newLives, LifeChangeCause.ADMIN) ?: return
        m.send(
            sender, "lives-updated",
            Placeholder.unparsed("player", result.name),
            Placeholder.component("lives", livesComponent(result)),
        )
    }

    // ---------- /nn naughty ----------

    private fun naughty(sender: CommandSender, args: Array<out String>) {
        val list = plugin.naughtyList
        when (args.getOrNull(1)?.lowercase()) {
            "add" -> target(sender, args, "usage-naughty")?.let {
                report(sender, list.add(it.uuid), it, "naughty-admin-added")
            }
            "remove" -> target(sender, args, "usage-naughty")?.let {
                report(sender, list.remove(it.uuid), it, "naughty-admin-removed")
            }
            "list" -> showList(sender, "Naughty List", list.list())
            "startvote" -> reportStart(sender, list.startVoting())
            "endvote" -> if (list.votingOpen) list.endVoting() else m.send(sender, "vote-not-open")
            "status" -> voteStatus(sender, list.votingOpen, list.votesCast, list.votingEndsAt)
            "rights" -> rights(sender, args, "usage-naughty") { id, on -> list.setVotingRights(id, on) }
            "sunrise" -> sunrise(sender)
            else -> m.send(sender, "usage-naughty")
        }
    }

    // Test hook: the night system will call onSunrise() by itself in a later phase.
    private fun sunrise(sender: CommandSender) {
        val removed = plugin.naughtyList.onSunrise()
        m.send(sender, "naughty-sunrise-done", Placeholder.unparsed("count", removed.toString()))
    }

    // ---------- /nn nice ----------

    private fun nice(sender: CommandSender, args: Array<out String>) {
        val list = plugin.niceList
        when (args.getOrNull(1)?.lowercase()) {
            "add" -> target(sender, args, "usage-nice")?.let { report(sender, list.add(it.uuid), it, "nice-admin-added") }
            "remove" -> target(sender, args, "usage-nice")?.let { report(sender, list.remove(it.uuid), it, "nice-admin-removed") }
            "list" -> showList(sender, "Nice List", list.list())
            "startvote" -> reportStart(sender, list.startVoting())
            "endvote" -> if (list.votingOpen) list.endVoting() else m.send(sender, "vote-not-open")
            "status" -> voteStatus(sender, list.votingOpen, list.votesCast, list.votingEndsAt)
            "rights" -> rights(sender, args, "usage-nice") { id, on -> list.setVotingRights(id, on) }
            "resetvote" -> if (list.resetVoting()) m.send(sender, "nice-vote-reset") else m.send(sender, "vote-already-open")
            else -> m.send(sender, "usage-nice")
        }
    }

    // ---------- shared helpers ----------

    private fun reportStart(sender: CommandSender, result: VotingStart) {
        val key = when (result) {
            VotingStart.STARTED -> return // the start is broadcast
            VotingStart.SESSION_DISABLED -> "vote-disabled"
            VotingStart.ALREADY_OPEN -> "vote-already-open"
            VotingStart.ALREADY_DONE -> "vote-already-done"
            VotingStart.OTHER_VOTE_OPEN -> "vote-other-open"
        }
        m.send(sender, key)
    }

    private fun voteStatus(sender: CommandSender, open: Boolean, votes: Int, endsAt: Long) {
        val state = if (open) "<green>OPEN</green>" else "<red>CLOSED</red>"
        val ends = if (open && endsAt > 0L) {
            "${((endsAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)}s left"
        } else {
            "manual"
        }
        m.send(
            sender, "vote-status",
            Placeholder.parsed("state", state),
            Placeholder.unparsed("votes", votes.toString()),
            Placeholder.unparsed("ends", ends),
        )
    }

    private fun rights(sender: CommandSender, args: Array<out String>, usageKey: String, apply: (UUID, Boolean) -> Boolean) {
        if (args.size != 4) return m.send(sender, usageKey)
        val state = when (args[3].lowercase()) {
            "on", "true", "give" -> true
            "off", "false", "revoke" -> false
            else -> return m.send(sender, usageKey)
        }
        val target = resolve(args[2]) ?: return m.send(sender, "player-not-found", Placeholder.unparsed("player", args[2]))
        apply(target.uuid, state)
        m.send(
            sender, "rights-updated",
            Placeholder.unparsed("player", target.name),
            Placeholder.parsed("state", if (state) "<green>ON</green>" else "<red>OFF</red>"),
        )
    }

    /** Expects "/nn <list> <action> <player>"; sends usage or an unknown-player message otherwise. */
    private fun target(sender: CommandSender, args: Array<out String>, usageKey: String): PlayerData? {
        if (args.size != 3) {
            m.send(sender, usageKey)
            return null
        }
        return resolve(args[2]) ?: run {
            m.send(sender, "player-not-found", Placeholder.unparsed("player", args[2]))
            null
        }
    }

    private fun report(sender: CommandSender, result: ListChange, target: PlayerData, successKey: String) {
        val key = when (result) {
            ListChange.OK -> successKey
            ListChange.UNKNOWN -> "player-not-found"
            ListChange.ELIMINATED -> "list-eliminated"
            ListChange.RED_NOT_ALLOWED -> "list-red"
            ListChange.NICE_LISTED -> "list-nice-listed"
            ListChange.NAUGHTY_LISTED -> "list-naughty-listed"
            ListChange.UNCHANGED -> "list-unchanged"
        }
        m.send(sender, key, Placeholder.unparsed("player", target.name))
    }

    private fun showList(sender: CommandSender, title: String, players: List<PlayerData>) {
        m.send(sender, "list-header", Placeholder.unparsed("title", title))
        if (players.isEmpty()) {
            m.send(sender, "list-empty")
            return
        }
        players.forEach { m.send(sender, "list-entry", Placeholder.unparsed("player", it.name)) }
    }

    private fun resolve(name: String): PlayerData? {
        plugin.server.getPlayerExact(name)?.let { return plugin.lives.get(it.uniqueId) }
        return plugin.lives.findByName(name)
    }

    private fun livesComponent(data: PlayerData): Component = Component.text(data.lives, data.color.textColor())

    private fun playerNames(): List<String> = plugin.lives.all().map { it.name }

    private companion object {
        const val ADMIN = "naughtynice.admin"
        const val LIVES = "naughtynice.lives"
        const val LISTS = "naughtynice.lists"
        const val EVENTS = "naughtynice.events"
        const val TRIVIA = "naughtynice.trivia"
        val MODIFIERS = setOf("set", "add", "remove")
        val NAUGHTY_SUBS = listOf("add", "remove", "list", "startvote", "endvote", "status", "rights", "sunrise")
        val NICE_SUBS = listOf("add", "remove", "list", "startvote", "endvote", "status", "rights", "resetvote")
    }
}
