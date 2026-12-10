package com.napoaf.naughtyornice.services

import com.napoaf.naughtyornice.models.AfterTrivia
import com.napoaf.naughtyornice.models.DeathRules
import com.napoaf.naughtyornice.models.LifeChangeCause
import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.SessionProfile
import com.napoaf.naughtyornice.models.VotingRightsExpiry
import com.napoaf.naughtyornice.utils.WorldMatcher
import org.bukkit.configuration.file.FileConfiguration
import java.util.logging.Logger

data class ProtectionSettings(
    val enabled: Boolean,
    val selfDefenseWindowMs: Long,
)

data class NaughtyListSettings(
    val votingRightsExpiry: VotingRightsExpiry,
    val listSize: Int,
    val votingDurationSeconds: Long,
    val removeOnDeath: Boolean,
    val glowIntervalSeconds: Long,
    val glowDurationSeconds: Long,
)

data class NiceListSettings(
    val listSize: Int,
    val votingDurationSeconds: Long,
    val allowSelfVote: Boolean,
)

data class NightSettings(
    val enabled: Boolean,
    val world: String,
    val tickingSound: String,
    val tickingVolume: Float,
    val tickingSeconds: Int,
    val chimesCustomSound: String,
    val chimesCustomSeconds: Int,
    val chimesSound: String,
    val strikeSound: String,
    val chimesVolume: Float,
    val noteIntervalTicks: Int,
    val strikes: Int,
    val strikeIntervalTicks: Int,
    val afterTrivia: AfterTrivia,
    val triviaStubSeconds: Long,
)

data class TriviaSettings(
    val enabled: Boolean,
    /** 0 = wait for everyone. Above 0, players who have not answered when time runs out count as wrong. */
    val answerTimeoutSeconds: Long,
)

data class EvilSnowmenSettings(
    val enabled: Boolean,
    val perPlayer: Int,
    val maxTotal: Int,
    val spawnRadius: Int,
    val health: Double,
    val snowballDamage: Double,
    val names: List<String>,
    val namedFraction: Double,
    val despawnSeconds: Long,
    val targetRange: Double,
    val attackNiceList: Boolean,
)

data class SnowSettings(
    val enabled: Boolean,
    /** Worlds where it snows (world name patterns). */
    val worlds: WorldMatcher,
    /** Keep the storm on, so it never stops snowing. */
    val keepStorm: Boolean,
    val intervalTicks: Long,
    val samplesPerPlayer: Int,
    val radius: Int,
    val maxDepthBlocks: Int,
    val maxChangesPerStep: Int,
    /** Biome keys (patterns like "minecraft:desert" or "aeroruins:*savanna*") where snow never accumulates. */
    val dryBiomes: WorldMatcher,
)

data class PluginSettings(
    val startingLives: Int,
    val worlds: WorldMatcher,
    val deaths: DeathRules,
    val protection: ProtectionSettings,
    val naughtyList: NaughtyListSettings,
    val niceList: NiceListSettings,
    val night: NightSettings,
    val trivia: TriviaSettings,
    val evilSnowmen: EvilSnowmenSettings,
    val snow: SnowSettings,
    val sessions: Map<Int, SessionProfile>,
    val debug: Boolean,
) {
    fun isEventWorld(name: String): Boolean = worlds.matches(name)

    fun sessionProfile(session: Int): SessionProfile = sessions[session] ?: SessionProfile.defaultFor(session)

    companion object {
        fun load(config: FileConfiguration, logger: Logger): PluginSettings {
            val rawLives = config.getInt("event.starting-lives", LifeColor.MAX_LIVES)
            val lives = rawLives.coerceIn(1, LifeColor.MAX_LIVES)
            if (lives != rawLives) {
                logger.warning("event.starting-lives=$rawLives is outside 1..${LifeColor.MAX_LIVES}, using $lives")
            }
            val windowSeconds = config.getLong("protection.self-defense-window-seconds", 15L).coerceAtLeast(0L)
            val defaults = DeathRules.DEFAULT
            return PluginSettings(
                startingLives = lives,
                worlds = WorldMatcher(config.getStringList("event.worlds")),
                deaths = DeathRules(
                    green = readCauses(config, "deaths.green", defaults.green, logger),
                    yellow = readCauses(config, "deaths.yellow", defaults.yellow, logger),
                    red = readCauses(config, "deaths.red", defaults.red, logger),
                ),
                protection = ProtectionSettings(
                    enabled = config.getBoolean("protection.enabled", true),
                    selfDefenseWindowMs = windowSeconds * 1000L,
                ),
                naughtyList = NaughtyListSettings(
                    votingRightsExpiry = readExpiry(config, logger),
                    listSize = config.getInt("naughty-list.list-size", 3).coerceAtLeast(1),
                    votingDurationSeconds = config.getLong("naughty-list.voting-duration-seconds", 0L).coerceAtLeast(0L),
                    removeOnDeath = config.getBoolean("naughty-list.removal.on-death", true),
                    glowIntervalSeconds = config.getLong("naughty-list.glow.interval-seconds", 60L).coerceAtLeast(0L),
                    glowDurationSeconds = config.getLong("naughty-list.glow.duration-seconds", 5L).coerceAtLeast(1L),
                ),
                niceList = NiceListSettings(
                    listSize = config.getInt("nice-list.list-size", 3).coerceAtLeast(1),
                    votingDurationSeconds = config.getLong("nice-list.voting-duration-seconds", 0L).coerceAtLeast(0L),
                    allowSelfVote = config.getBoolean("nice-list.allow-self-vote", false),
                ),
                night = readNight(config, logger),
                trivia = TriviaSettings(
                    enabled = config.getBoolean("trivia.enabled", true),
                    answerTimeoutSeconds = config.getLong("trivia.answer-timeout-seconds", 0L).coerceAtLeast(0L),
                ),
                evilSnowmen = EvilSnowmenSettings(
                    enabled = config.getBoolean("evil-snowmen.enabled", true),
                    perPlayer = config.getInt("evil-snowmen.per-player", 2).coerceAtLeast(0),
                    maxTotal = config.getInt("evil-snowmen.max-total", 24).coerceAtLeast(0),
                    spawnRadius = config.getInt("evil-snowmen.spawn-radius", 12).coerceAtLeast(4),
                    health = config.getDouble("evil-snowmen.health", 10.0).coerceIn(1.0, 1024.0),
                    snowballDamage = config.getDouble("evil-snowmen.snowball-damage", 2.0).coerceAtLeast(0.0),
                    names = config.getStringList("evil-snowmen.names"),
                    namedFraction = config.getDouble("evil-snowmen.named-fraction", 0.5).coerceIn(0.0, 1.0),
                    despawnSeconds = config.getLong("evil-snowmen.despawn-after-seconds", 300L).coerceAtLeast(0L),
                    targetRange = config.getDouble("evil-snowmen.target-range", 24.0).coerceAtLeast(4.0),
                    attackNiceList = config.getBoolean("evil-snowmen.attack-nice-list", false),
                ),
                snow = readSnow(config),
                sessions = (1..3).associateWith { n ->
                    val d = SessionProfile.defaultFor(n)
                    SessionProfile(
                        naughtyVoting = config.getBoolean("sessions.$n.naughty-voting", d.naughtyVoting),
                        niceVoting = config.getBoolean("sessions.$n.nice-voting", d.niceVoting),
                        snowMultiplier = config.getDouble("sessions.$n.snow-multiplier", d.snowMultiplier).coerceAtLeast(0.0),
                    )
                },
                debug = config.getBoolean("debug", false),
            )
        }

        private fun readSnow(config: FileConfiguration): SnowSettings = SnowSettings(
            enabled = config.getBoolean("snow.enabled", true),
            worlds = WorldMatcher(config.getStringList("snow.worlds")),
            keepStorm = config.getBoolean("snow.keep-storm", true),
            intervalTicks = config.getLong("snow.interval-ticks", 20L).coerceAtLeast(1L),
            samplesPerPlayer = config.getInt("snow.samples-per-player", 6).coerceAtLeast(0),
            radius = config.getInt("snow.radius", 48).coerceIn(4, 128),
            maxDepthBlocks = config.getInt("snow.max-depth-blocks", 4).coerceAtLeast(1),
            maxChangesPerStep = config.getInt("snow.max-changes-per-step", 40).coerceAtLeast(0),
            dryBiomes = WorldMatcher(config.getStringList("snow.dry-biomes")),
        )

        private fun readNight(config: FileConfiguration, logger: Logger): NightSettings {
            val rawAfter = config.getString("night.after-trivia")
            val after = AfterTrivia.parse(rawAfter) ?: run {
                if (rawAfter != null) logger.warning("Unknown night.after-trivia '$rawAfter' (use skip-to-sunrise or release)")
                AfterTrivia.SKIP_TO_SUNRISE
            }
            return NightSettings(
                enabled = config.getBoolean("night.enabled", true),
                world = config.getString("night.world") ?: "world",
                tickingSound = config.getString("night.ticking.sound") ?: "block.note_block.hat",
                tickingVolume = config.getDouble("night.ticking.volume", 1.0).toFloat(),
                tickingSeconds = config.getInt("night.ticking.duration-seconds", 10).coerceAtLeast(0),
                chimesCustomSound = config.getString("night.chimes.custom-sound") ?: "",
                chimesCustomSeconds = config.getInt("night.chimes.custom-duration-seconds", 20).coerceAtLeast(1),
                chimesSound = config.getString("night.chimes.sound") ?: "block.note_block.chime",
                strikeSound = config.getString("night.chimes.strike-sound") ?: "block.bell.use",
                chimesVolume = config.getDouble("night.chimes.volume", 1.0).toFloat(),
                noteIntervalTicks = config.getInt("night.chimes.note-interval-ticks", 10).coerceAtLeast(1),
                strikes = config.getInt("night.chimes.strikes", 12).coerceAtLeast(0),
                strikeIntervalTicks = config.getInt("night.chimes.strike-interval-ticks", 30).coerceAtLeast(1),
                afterTrivia = after,
                triviaStubSeconds = config.getLong("night.trivia-stub-seconds", 0L).coerceAtLeast(0L),
            )
        }

        private fun readExpiry(config: FileConfiguration, logger: Logger): VotingRightsExpiry {
            val raw = config.getString("naughty-list.voting-rights-expiry")
            val parsed = VotingRightsExpiry.parse(raw)
            if (parsed == null) {
                if (raw != null) logger.warning("Unknown naughty-list.voting-rights-expiry '$raw' (use voting-end, sunrise or never)")
                return VotingRightsExpiry.VOTING_END
            }
            return parsed
        }

        private fun readCauses(
            config: FileConfiguration,
            path: String,
            fallback: Set<LifeChangeCause>,
            logger: Logger,
        ): Set<LifeChangeCause> {
            if (!config.isList(path)) return fallback
            val result = mutableSetOf<LifeChangeCause>()
            for (raw in config.getStringList(path)) {
                when (raw.trim().lowercase()) {
                    "pvp" -> result += LifeChangeCause.DEATH_PVP
                    "mob" -> result += LifeChangeCause.DEATH_MOB
                    "environment" -> result += LifeChangeCause.DEATH_ENVIRONMENT
                    else -> logger.warning("Unknown death type '$raw' in $path (use pvp, mob or environment)")
                }
            }
            return result
        }
    }
}
