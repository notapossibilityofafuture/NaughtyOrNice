package com.napoaf.naughtyornice.services

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.managers.RewardParser
import com.napoaf.naughtyornice.managers.TriviaContentParser
import com.napoaf.naughtyornice.models.RewardMode
import com.napoaf.naughtyornice.models.RewardProfile
import com.napoaf.naughtyornice.models.RewardsContent
import com.napoaf.naughtyornice.models.TriviaContent
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.potion.PotionEffectType
import java.io.File

/** Loads trivia.yml and rewards.yml (copied from the jar on first start). Bad entries are skipped with a warning. */
class ContentFiles(private val plugin: NaughtyOrNice) {

    var trivia: TriviaContent = TriviaContent(emptyList(), emptyMap())
        private set
    var rewards: RewardsContent = RewardsContent(emptyMap(), RewardProfile(RewardMode.ALL, emptyList(), 0, 0.0, emptyList()))
        private set

    fun load() {
        trivia = loadTrivia()
        rewards = loadRewards()
    }

    private fun yaml(name: String): FileConfiguration {
        val file = File(plugin.dataFolder, name)
        if (!file.exists()) plugin.saveResource(name, false)
        return YamlConfiguration.loadConfiguration(file)
    }

    private fun loadTrivia(): TriviaContent {
        val config = yaml("trivia.yml")
        val parsed = TriviaContentParser.parse(config.getMapList("questions"))
        parsed.warnings.forEach { plugin.logger.warning("trivia.yml: $it") }
        val difficulties = (1..3).associateWith { n ->
            config.getString("sessions.$n.difficulty")?.trim()?.lowercase().orEmpty().ifEmpty { "easy" }
        }
        plugin.logger.info("Loaded ${parsed.questions.size} trivia questions")
        return TriviaContent(parsed.questions, difficulties)
    }

    private fun loadRewards(): RewardsContent {
        val config = yaml("rewards.yml")
        val sessions = (1..3).associateWith { n -> profile(config, "sessions.$n", defaultCoal = 1) }
        return RewardsContent(sessions, profile(config, "nice", defaultCoal = 0))
    }

    private fun profile(config: FileConfiguration, path: String, defaultCoal: Int): RewardProfile {
        val mode = RewardParser.parseMode(config.getString("$path.mode")) ?: RewardMode.ALL
        val items = config.getStringList("$path.items").mapNotNull { raw ->
            val spec = RewardParser.parseItem(raw)
            when {
                spec == null -> {
                    plugin.logger.warning("rewards.yml $path.items: invalid entry '$raw' (use MATERIAL or MATERIAL:amount)")
                    null
                }
                Material.matchMaterial(spec.material) == null -> {
                    plugin.logger.warning("rewards.yml $path.items: unknown material '${spec.material}'")
                    null
                }
                else -> spec
            }
        }
        val effects = config.getStringList("$path.incorrect-penalty.effects").mapNotNull { raw ->
            val spec = RewardParser.parseEffect(raw)
            when {
                spec == null -> {
                    plugin.logger.warning("rewards.yml $path penalty: invalid effect '$raw' (use name:seconds[:amplifier])")
                    null
                }
                PotionEffectType.getByKey(NamespacedKey.minecraft(spec.effect)) == null -> {
                    plugin.logger.warning("rewards.yml $path penalty: unknown effect '${spec.effect}'")
                    null
                }
                else -> spec
            }
        }
        return RewardProfile(
            mode = mode,
            items = items,
            coalOnIncorrect = config.getInt("$path.coal-on-incorrect", defaultCoal).coerceAtLeast(0),
            penaltyDamage = config.getDouble("$path.incorrect-penalty.damage", 0.0).coerceAtLeast(0.0),
            penaltyEffects = effects,
        )
    }
}
