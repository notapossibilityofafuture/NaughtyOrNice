package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.events.AllPlayersInBedEvent
import com.napoaf.naughtyornice.models.AfterTrivia
import com.napoaf.naughtyornice.models.NightPhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.bukkit.GameMode
import org.bukkit.SoundCategory
import org.bukkit.World
import org.bukkit.entity.Player
import org.bukkit.scheduler.BukkitTask

/**
 * The custom night: time stops at midnight, clock ticking, Westminster Chimes, sleeping only after the
 * chimes, Santa Bot (trivia) once everyone is in bed, and the night cannot end until the trivia is done.
 * Sunrise and sundown follow normal Minecraft time. Call from the main thread.
 *
 * The trivia is a later phase: until then `completeTrivia()` (`/nn night endtrivia`) stands in for it, and
 * `AllPlayersInBedEvent` is the hook Santa Bot will listen to.
 */
class NightManager(private val plugin: NaughtyOrNice) {

    var phase: NightPhase = NightPhase.RUNNING
        private set

    private var lastDay = -1L
    private var tickTask: BukkitTask? = null
    private var sequenceJob: Job? = null
    private var stubJob: Job? = null
    private var tickCounter = 0
    private var warnedMissingWorld = false

    // ---------- lifecycle ----------

    /** Startup only: restores the phase after a restart. */
    fun load() {
        val (phaseText, dayText) = runBlocking { plugin.eventState.get(KEY_PHASE) to plugin.eventState.get(KEY_DAY) }
        phase = NightPhase.parse(phaseText) ?: NightPhase.RUNNING
        // A restart in the middle of the sequence replays it from the start.
        if (phase == NightPhase.CHIMES) phase = NightPhase.TICKING
        lastDay = dayText?.toLongOrNull() ?: -1L
    }

    fun start() {
        restartTick()
        if (phase == NightPhase.TICKING) startSequence()
        if (phase == NightPhase.TRIVIA) scheduleTriviaStub()
    }

    /** After /nn reload: only the tick task is restarted, a running sequence is left alone. */
    fun reload() = restartTick()

    fun flush() {
        val current = phase
        val day = lastDay
        runBlocking { write(current, day) }
    }

    // ---------- queries used by the listeners and commands ----------

    /** True when the night rules apply in this world right now. */
    fun controls(world: World): Boolean {
        val cfg = plugin.settings.night
        return cfg.enabled && plugin.eventService.active && world.name.equals(cfg.world, ignoreCase = true)
    }

    fun canSleep(world: World): Boolean = NightRules.canSleep(phase, world.time)

    fun eligibleCount(): Int = nightWorld()?.let { eligiblePlayers(it).size } ?: 0

    fun sleepingCount(): Int = nightWorld()?.let { w -> eligiblePlayers(w).count { it.isSleeping } } ?: 0

    // ---------- admin and Santa Bot entry points ----------

    /** Starts the midnight sequence right now. Only possible while the event runs and the phase is RUNNING. */
    fun trigger(): Boolean {
        if (phase != NightPhase.RUNNING || !plugin.eventService.active) return false
        val world = nightWorld() ?: return false
        beginMidnight(world)
        return true
    }

    /** The trivia is finished: the night may end. Santa Bot calls this when everyone has answered. */
    fun completeTrivia(): Boolean {
        if (phase != NightPhase.TRIVIA) return false
        val world = nightWorld() ?: return false
        stubJob?.cancel()
        stubJob = null
        when (plugin.settings.night.afterTrivia) {
            AfterTrivia.SKIP_TO_SUNRISE -> skip(world)
            AfterTrivia.RELEASE -> {
                setPhase(NightPhase.RELEASED)
                broadcast("night-released")
            }
        }
        return true
    }

    /** Admin: ends the night immediately, whatever the phase. */
    fun skipToSunrise(): Boolean {
        val world = nightWorld() ?: return false
        cancelJobs()
        skip(world)
        return true
    }

    /** Admin: abandons the sequence; time flows again and the phase goes back to RUNNING. */
    fun reset() {
        cancelJobs()
        setPhase(NightPhase.RUNNING)
    }

    // ---------- internals ----------

    private fun restartTick() {
        tickTask?.cancel()
        tickTask = plugin.server.scheduler.runTaskTimer(plugin, Runnable { tick() }, 1L, 1L)
    }

    private fun tick() {
        if (!plugin.settings.night.enabled) return
        if (!plugin.eventService.active) {
            if (phase != NightPhase.RUNNING) reset()
            return
        }
        val world = nightWorld() ?: return
        when (phase) {
            NightPhase.RUNNING -> {
                val day = world.fullTime / NightRules.DAY_LENGTH
                if (NightRules.shouldTriggerMidnight(world.time, day, lastDay)) beginMidnight(world)
            }
            NightPhase.TICKING, NightPhase.CHIMES, NightPhase.TRIVIA -> world.time = NightRules.MIDNIGHT
            NightPhase.SLEEP_ALLOWED -> {
                world.time = NightRules.MIDNIGHT
                tickCounter++
                if (tickCounter % 10 == 0) checkAllInBed(world)
            }
            NightPhase.RELEASED -> if (NightRules.isSunrise(world.time)) finishNight()
        }
    }

    private fun beginMidnight(world: World) {
        lastDay = world.fullTime / NightRules.DAY_LENGTH
        world.time = NightRules.MIDNIGHT
        setPhase(NightPhase.TICKING)
        startSequence()
    }

    private fun startSequence() {
        sequenceJob?.cancel()
        sequenceJob = plugin.scope.launch {
            val cfg = plugin.settings.night
            if (phase == NightPhase.TICKING) {
                for (i in 0 until cfg.tickingSeconds) {
                    playToNightWorld(cfg.tickingSound, cfg.tickingVolume, if (i % 2 == 0) 1.0f else 0.8f)
                    delay(1000L)
                }
                setPhase(NightPhase.CHIMES)
            }
            if (cfg.chimesCustomSound.isNotBlank()) {
                // A custom sound (resource pack) replaces the built-in melody.
                playToNightWorld(cfg.chimesCustomSound, cfg.chimesVolume, 1.0f)
                delay(cfg.chimesCustomSeconds * 1000L)
            } else {
                for (note in NightRules.WESTMINSTER_NOTES) {
                    playToNightWorld(cfg.chimesSound, cfg.chimesVolume, NightRules.pitch(note))
                    delay(cfg.noteIntervalTicks * 50L)
                }
                delay(1000L)
                repeat(cfg.strikes) {
                    playToNightWorld(cfg.strikeSound, cfg.chimesVolume, 0.5f)
                    delay(cfg.strikeIntervalTicks * 50L)
                }
            }
            setPhase(NightPhase.SLEEP_ALLOWED)
            broadcast("night-sleep-now")
        }
    }

    private fun checkAllInBed(world: World) {
        val sleeping = eligiblePlayers(world).map { it.isSleeping }
        if (!NightRules.allInBed(sleeping)) return
        setPhase(NightPhase.TRIVIA)
        broadcast("night-all-in-bed")
        plugin.server.pluginManager.callEvent(AllPlayersInBedEvent(world.name))
        scheduleTriviaStub()
    }

    // Playtest helper until Santa Bot exists: completes the trivia after N seconds (0 = off).
    private fun scheduleTriviaStub() {
        stubJob?.cancel()
        stubJob = null
        val seconds = plugin.settings.night.triviaStubSeconds
        if (seconds <= 0L) return
        stubJob = plugin.scope.launch {
            delay(seconds * 1000L)
            stubJob = null
            completeTrivia()
        }
    }

    private fun skip(world: World) {
        world.fullTime = NightRules.nextSunrise(world.fullTime)
        world.players.filter { it.isSleeping }.forEach { it.wakeup(false) }
        finishNight()
    }

    private fun finishNight() {
        setPhase(NightPhase.RUNNING)
        broadcast("night-sunrise")
        plugin.naughtyList.onSunrise()
    }

    private fun cancelJobs() {
        sequenceJob?.cancel()
        sequenceJob = null
        stubJob?.cancel()
        stubJob = null
    }

    // Everyone who counts for "everyone in bed": online, alive, in the night world. Players in other
    // worlds and offline players are not counted (pending organizer confirmation).
    private fun eligiblePlayers(world: World): List<Player> = world.players.filter { p ->
        p.gameMode != GameMode.SPECTATOR && plugin.lives.get(p.uniqueId)?.eliminated == false
    }

    private fun nightWorld(): World? {
        val name = plugin.settings.night.world
        val world = plugin.server.getWorld(name)
        if (world == null && !warnedMissingWorld) {
            warnedMissingWorld = true
            plugin.logger.warning("Night world '$name' not found: the custom night is paused (see night.world)")
        }
        return world
    }

    private fun playToNightWorld(sound: String, volume: Float, pitch: Float) {
        val world = nightWorld() ?: return
        for (player in world.players) {
            player.playSound(player.location, sound, SoundCategory.MASTER, volume, pitch)
        }
    }

    private fun broadcast(key: String) {
        plugin.server.broadcast(plugin.messages.get(key))
    }

    private fun setPhase(value: NightPhase) {
        phase = value
        val day = lastDay
        plugin.scope.launch { write(value, day) }
    }

    private suspend fun write(value: NightPhase, day: Long) {
        plugin.eventState.set(KEY_PHASE, value.name)
        plugin.eventState.set(KEY_DAY, day.toString())
    }

    private companion object {
        const val KEY_PHASE = "night.phase"
        const val KEY_DAY = "night.last-day"
    }
}
