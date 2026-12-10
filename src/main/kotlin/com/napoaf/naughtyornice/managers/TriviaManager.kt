package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.AnswerResult
import com.napoaf.naughtyornice.models.NightPhase
import com.napoaf.naughtyornice.models.QuestionType
import com.napoaf.naughtyornice.models.RewardMode
import com.napoaf.naughtyornice.models.RewardProfile
import com.napoaf.naughtyornice.models.RewardSpec
import com.napoaf.naughtyornice.models.TriviaKind
import com.napoaf.naughtyornice.models.TriviaQuestion
import com.napoaf.naughtyornice.models.TriviaStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.event.HoverEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID

/**
 * Santa Bot. Asks one question to every player present, takes one answer per player, gives rewards, voting
 * rights and coal, and tells the night system when it is over. If everybody answers wrongly the Evil Snowmen
 * come. The state is saved, so a restart resumes the open question. Call from the main thread.
 */
class TriviaManager(private val plugin: NaughtyOrNice) {

    data class Status(val open: Boolean, val kind: TriviaKind?, val questionId: String?, val answered: Int, val participants: Int)

    private var open = false
    private var kind = TriviaKind.NIGHTLY
    private var question: TriviaQuestion? = null
    private var nightLinked = false
    private var deadline = 0L
    private val participants = LinkedHashSet<UUID>()
    private val answers = LinkedHashMap<UUID, Boolean>()
    private val used = ArrayList<String>()
    private var timeoutJob: Job? = null

    val isOpen: Boolean get() = open

    // ---------- lifecycle ----------

    /** Startup only: restores an open question after a restart. */
    fun load() {
        val values = runBlocking { ALL_KEYS.associateWith { plugin.eventState.get(it) } }
        kind = TriviaKind.parse(values[K_KIND]) ?: TriviaKind.NIGHTLY
        nightLinked = values[K_LINKED] == "true"
        deadline = values[K_DEADLINE]?.toLongOrNull() ?: 0L
        participants.clear()
        values[K_PARTICIPANTS].orEmpty().split(';').filter { it.isNotBlank() }.forEach { raw ->
            runCatching { participants += UUID.fromString(raw) }
        }
        answers.clear()
        values[K_ANSWERS].orEmpty().split(';').filter { it.isNotBlank() }.forEach { pair ->
            val parts = pair.split('=')
            if (parts.size == 2) runCatching { answers[UUID.fromString(parts[0])] = parts[1] == "1" }
        }
        used.clear()
        used += values[K_USED].orEmpty().split(';').filter { it.isNotBlank() }
        question = values[K_QUESTION]?.let { id -> plugin.content.trivia.questions.firstOrNull { it.id == id } }
        open = values[K_OPEN] == "true" && question != null
        if (!open) reset()
    }

    /** After the night system is up: resumes the timer, or starts the question if the night is waiting for it. */
    fun start() {
        scheduleTimeout()
        if (!open && plugin.night.phase == NightPhase.TRIVIA) onAllInBed()
    }

    fun flush() {
        val data = snapshot()
        runBlocking { write(data) }
    }

    // ---------- entry points ----------

    /** Everyone is in bed: Santa Bot asks tonight's question. If it cannot, the night is not held up. */
    fun onAllInBed() {
        when (begin(TriviaKind.NIGHTLY)) {
            TriviaStart.STARTED, TriviaStart.ALREADY_OPEN -> Unit
            TriviaStart.DISABLED -> plugin.night.completeTrivia()
            TriviaStart.NO_QUESTION -> {
                plugin.logger.severe("Santa Bot has no nightly question to ask: check trivia.yml. The night continues.")
                plugin.night.completeTrivia()
            }
        }
    }

    fun begin(requested: TriviaKind): TriviaStart {
        if (!plugin.settings.trivia.enabled) return TriviaStart.DISABLED
        if (open) return TriviaStart.ALREADY_OPEN
        val content = plugin.content.trivia
        val difficulty = content.difficultyFor(plugin.sessions.current)
        val pick = QuestionPool.pick(content.questions, requested, difficulty, used) ?: return TriviaStart.NO_QUESTION
        if (pick.recycled) plugin.logger.warning("All $requested trivia questions were used: starting over (add more to trivia.yml)")
        if (pick.difficultyFallback) plugin.logger.warning("No $requested question of difficulty '$difficulty': using any difficulty")

        kind = requested
        question = pick.question
        nightLinked = plugin.night.phase == NightPhase.TRIVIA
        participants.clear()
        participants += presentPlayers().map { it.uniqueId }
        answers.clear()
        used += pick.question.id
        while (used.size > MAX_USED) used.removeAt(0)
        open = true
        val timeout = plugin.settings.trivia.answerTimeoutSeconds
        deadline = if (timeout > 0L) System.currentTimeMillis() + timeout * 1000L else 0L
        persist()
        scheduleTimeout()

        for (player in presentPlayers()) {
            player.playSound(player.location, "block.bell.use", SoundCategory.MASTER, 1.0f, 1.0f)
            sendQuestion(player)
        }
        checkComplete() // nobody present: nothing to wait for
        return TriviaStart.STARTED
    }

    fun answer(player: Player, input: String): AnswerResult {
        val current = question
        if (!open || current == null) return AnswerResult.NO_QUESTION
        if (!canAnswer(player)) return AnswerResult.NOT_ALLOWED
        if (answers.containsKey(player.uniqueId)) return AnswerResult.ALREADY_ANSWERED
        val correct = TriviaRules.grade(current, input) ?: return AnswerResult.INVALID_INPUT

        participants += player.uniqueId
        answers[player.uniqueId] = correct
        persist()
        if (correct) onCorrect(player) else onIncorrect(player)
        checkComplete()
        return if (correct) AnswerResult.CORRECT else AnswerResult.INCORRECT
    }

    /** Admin: closes the question without results or rewards. Unblocks the night if it was waiting. */
    fun stop(): Boolean {
        if (!open) return false
        val linked = nightLinked
        timeoutJob?.cancel()
        timeoutJob = null
        reset()
        persist()
        broadcast("trivia-stopped")
        if (linked) plugin.night.completeTrivia()
        return true
    }

    /** Admin: drops the open question (no results) and asks another one of the same kind. */
    fun next(): TriviaStart {
        val asked = if (open) kind else TriviaKind.NIGHTLY
        timeoutJob?.cancel()
        timeoutJob = null
        if (open) {
            reset()
            persist()
        }
        return begin(asked)
    }

    /** A player left or was eliminated: the question may now be complete. */
    fun recheck() {
        if (open) checkComplete()
    }

    /** Players who join while a question is open get it again. */
    fun onJoin(player: Player) {
        if (!open || !canAnswer(player) || answers.containsKey(player.uniqueId)) return
        sendQuestion(player)
    }

    fun status(): Status = Status(open, if (open) kind else null, question?.id, answers.size, participants.size)

    fun choiceCount(): Int = if (open) question?.takeIf { it.type == QuestionType.CHOICE }?.choices?.size ?: 0 else 0

    // ---------- internals ----------

    private fun canAnswer(player: Player): Boolean {
        if (!plugin.settings.isEventWorld(player.world.name)) return false
        if (player.gameMode == GameMode.SPECTATOR) return false
        return plugin.lives.get(player.uniqueId)?.eliminated == false
    }

    private fun presentPlayers(): List<Player> = plugin.server.onlinePlayers.filter { canAnswer(it) }

    private fun checkComplete() {
        val present = presentPlayers().map { it.uniqueId }.toSet()
        if (TriviaRules.pending(participants, answers, present).isEmpty()) finish(timedOut = false)
    }

    private fun scheduleTimeout() {
        timeoutJob?.cancel()
        timeoutJob = null
        if (!open || deadline <= 0L) return
        timeoutJob = plugin.scope.launch {
            delay((deadline - System.currentTimeMillis()).coerceAtLeast(0L))
            timeoutJob = null
            finish(timedOut = true)
        }
    }

    private fun finish(timedOut: Boolean) {
        val current = question ?: return
        if (!open) return
        timeoutJob?.cancel()
        timeoutJob = null

        val present = presentPlayers().map { it.uniqueId }.toSet()
        val unanswered = participants.filter { it in present && it !in answers }
        val outcome = TriviaRules.outcome(answers, unanswered, timedOut)
        // Players who ran out of time are treated like wrong answers (pending organizer confirmation).
        if (timedOut) unanswered.forEach { id -> plugin.server.getPlayer(id)?.let { onIncorrect(it) } }

        val finishedKind = kind
        val linked = nightLinked
        reset()
        persist()

        broadcast("trivia-result-title")
        plugin.server.broadcast(
            plugin.messages.get("trivia-result-answer", Placeholder.unparsed("answer", current.displayAnswer))
        )
        plugin.server.broadcast(plugin.messages.get("trivia-result-correct", Placeholder.unparsed("players", names(outcome.correct))))
        plugin.server.broadcast(plugin.messages.get("trivia-result-wrong", Placeholder.unparsed("players", names(outcome.incorrect))))

        if (finishedKind == TriviaKind.NIGHTLY && outcome.allIncorrect) {
            broadcast("trivia-all-wrong")
            plugin.evilSnowmen.spawnEncounter()
        }
        if (linked) plugin.night.completeTrivia()
    }

    private fun names(ids: List<UUID>): String =
        if (ids.isEmpty()) "-" else ids.joinToString(", ") { plugin.lives.get(it)?.name ?: it.toString().take(8) }

    private fun reset() {
        open = false
        question = null
        nightLinked = false
        deadline = 0L
        participants.clear()
        answers.clear()
    }

    // ---------- rewards ----------

    private fun profile(): RewardProfile =
        if (kind == TriviaKind.NICE) plugin.content.rewards.nice else plugin.content.rewards.forSession(plugin.sessions.current)

    private fun onCorrect(player: Player) {
        val profile = profile()
        val items = when (profile.mode) {
            RewardMode.ALL -> profile.items
            RewardMode.RANDOM_ONE -> listOfNotNull(profile.items.randomOrNull())
        }
        val given = give(player, items)
        if (given.isNotEmpty()) {
            plugin.messages.send(player, "trivia-rewards", Placeholder.unparsed("items", given.joinToString(", ")))
        }
        // Voting rights only exist when the session allows that vote.
        when (kind) {
            TriviaKind.NIGHTLY -> if (plugin.sessions.profile.naughtyVoting) {
                plugin.naughtyList.setVotingRights(player.uniqueId, true)
                plugin.messages.send(player, "trivia-vote-right")
            }
            TriviaKind.NICE -> if (plugin.sessions.profile.niceVoting) {
                plugin.niceList.setVotingRights(player.uniqueId, true)
                plugin.messages.send(player, "trivia-vote-right-nice")
            }
        }
    }

    private fun onIncorrect(player: Player) {
        val profile = profile()
        if (profile.coalOnIncorrect > 0) {
            give(player, listOf(RewardSpec("COAL", profile.coalOnIncorrect)))
            plugin.messages.send(player, "trivia-coal", Placeholder.unparsed("amount", profile.coalOnIncorrect.toString()))
        }
        // The penalty is pending organizer confirmation: it only acts if rewards.yml defines one.
        if (kind != TriviaKind.NIGHTLY) return
        if (profile.penaltyDamage > 0.0) player.damage(profile.penaltyDamage)
        for (effect in profile.penaltyEffects) {
            val type = PotionEffectType.getByKey(NamespacedKey.minecraft(effect.effect)) ?: continue
            player.addPotionEffect(PotionEffect(type, effect.seconds * 20, effect.amplifier))
        }
    }

    private fun give(player: Player, specs: List<RewardSpec>): List<String> {
        val description = ArrayList<String>()
        for (spec in specs) {
            val material = Material.matchMaterial(spec.material) ?: continue
            val leftovers = player.inventory.addItem(ItemStack(material, spec.amount))
            leftovers.values.forEach { player.world.dropItemNaturally(player.location, it) }
            description += "${material.name.lowercase().replace('_', ' ')} x${spec.amount}"
        }
        return description
    }

    // ---------- the question on screen ----------

    private fun sendQuestion(player: Player) {
        val current = question ?: return
        val header = if (kind == TriviaKind.NICE) "trivia-header-nice" else "trivia-header"
        plugin.messages.send(player, header)
        plugin.messages.send(player, "trivia-question", Placeholder.unparsed("question", current.text))
        when (current.type) {
            QuestionType.CHOICE -> current.choices.forEachIndexed { index, choice ->
                val number = index + 1
                player.sendMessage(
                    Component.text("  [$number] ", NamedTextColor.GOLD)
                        .append(Component.text(choice, NamedTextColor.WHITE))
                        .clickEvent(ClickEvent.runCommand("/answer $number"))
                        .hoverEvent(HoverEvent.showText(Component.text("Click to answer", NamedTextColor.GRAY)))
                )
            }
            QuestionType.TEXT -> plugin.messages.send(player, "trivia-text-hint")
        }
        plugin.messages.send(player, "trivia-one-answer")
    }

    private fun broadcast(key: String) {
        plugin.server.broadcast(plugin.messages.get(key))
    }

    // ---------- persistence ----------

    private fun snapshot(): Map<String, String> = mapOf(
        K_OPEN to open.toString(),
        K_KIND to kind.name,
        K_QUESTION to (question?.id ?: ""),
        K_LINKED to nightLinked.toString(),
        K_PARTICIPANTS to participants.joinToString(";"),
        K_ANSWERS to answers.entries.joinToString(";") { "${it.key}=${if (it.value) 1 else 0}" },
        K_DEADLINE to deadline.toString(),
        K_USED to used.joinToString(";"),
    )

    private fun persist() {
        val data = snapshot()
        plugin.scope.launch { write(data) }
    }

    private suspend fun write(data: Map<String, String>) {
        for ((key, value) in data) plugin.eventState.set(key, value)
    }

    private companion object {
        const val MAX_USED = 500
        const val K_OPEN = "trivia.open"
        const val K_KIND = "trivia.kind"
        const val K_QUESTION = "trivia.question"
        const val K_LINKED = "trivia.linked"
        const val K_PARTICIPANTS = "trivia.participants"
        const val K_ANSWERS = "trivia.answers"
        const val K_DEADLINE = "trivia.deadline"
        const val K_USED = "trivia.used"
        val ALL_KEYS = listOf(K_OPEN, K_KIND, K_QUESTION, K_LINKED, K_PARTICIPANTS, K_ANSWERS, K_DEADLINE, K_USED)
    }
}
