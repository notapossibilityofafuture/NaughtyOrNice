package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.services.EvilSnowmenSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.Snowman
import org.bukkit.persistence.PersistentDataType
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Evil Snowmen: hostile snow golems that appear when everybody answers Santa Bot wrongly.
 * They are tagged in their PersistentDataContainer, pointed at the nearest player every second, and removed
 * after a delay, on demand or when found left over after a restart. Only one encounter at a time.
 * Call from the main thread.
 */
class EvilSnowmanManager(private val plugin: NaughtyOrNice) {

    private val key = NamespacedKey(plugin, "evil_snowman")
    private val alive = LinkedHashSet<UUID>()
    private var targetJob: Job? = null
    private var despawnJob: Job? = null

    val aliveCount: Int get() = alive.size

    fun isEvil(entity: Entity): Boolean = entity.persistentDataContainer.has(key, PersistentDataType.BYTE)

    /** Spawns the encounter around the players of the night world. Returns how many snowmen appeared. */
    fun spawnEncounter(): Int {
        val cfg = plugin.settings.evilSnowmen
        if (!cfg.enabled) return 0
        if (alive.isNotEmpty()) return 0 // never two encounters at once
        val world = plugin.server.getWorld(plugin.settings.night.world) ?: return 0
        val targets = world.players.filter { isTargetable(it) }
        if (targets.isEmpty()) return 0

        val count = EvilSnowmanRules.spawnCount(targets.size, cfg.perPlayer, cfg.maxTotal)
        var spawned = 0
        for (i in 0 until count) {
            spawn(world, spawnLocation(targets[i % targets.size], cfg.spawnRadius), cfg)
            spawned++
        }
        if (spawned > 0) {
            startTargeting()
            scheduleDespawn(cfg.despawnSeconds)
        }
        return spawned
    }

    /** Removes every Evil Snowman of the current encounter. Returns how many were removed. */
    fun clear(): Int {
        var removed = 0
        for (id in alive.toList()) {
            val entity = plugin.server.getEntity(id)
            if (entity != null) {
                entity.remove()
                removed++
            }
        }
        alive.clear()
        targetJob?.cancel()
        targetJob = null
        despawnJob?.cancel()
        despawnJob = null
        return removed
    }

    /** Startup: removes tagged snowmen left over from a previous run in the loaded chunks. */
    fun cleanupAll() {
        for (world in plugin.server.worlds) cleanupLoaded(world.getEntitiesByClass(Snowman::class.java))
    }

    /** Removes tagged snowmen that do not belong to the current encounter (chunks loaded after a restart). */
    fun cleanupLoaded(entities: Collection<Entity>) {
        for (entity in entities) {
            if (entity is Snowman && isEvil(entity) && entity.uniqueId !in alive) entity.remove()
        }
    }

    /** Nice List players are not attacked unless `attack-nice-list` is enabled (pending organizer decision). */
    fun mayAttack(target: Player): Boolean = isTargetable(target)

    // ---------- internals ----------

    private fun isTargetable(player: Player): Boolean {
        if (player.gameMode == GameMode.SPECTATOR) return false
        val data = plugin.lives.get(player.uniqueId) ?: return false
        if (data.eliminated) return false
        return plugin.settings.evilSnowmen.attackNiceList || !data.nice
    }

    private fun spawnLocation(player: Player, radius: Int): Location {
        val world = player.world
        val angle = Random.nextDouble(0.0, Math.PI * 2)
        val distance = Random.nextDouble(4.0, radius.toDouble().coerceAtLeast(4.5))
        val x = player.location.blockX + (cos(angle) * distance).toInt()
        val z = player.location.blockZ + (sin(angle) * distance).toInt()
        // Never load chunks: fall back to the player's own position.
        if (!world.isChunkLoaded(x shr 4, z shr 4)) return player.location
        val y = world.getHighestBlockYAt(x, z) + 1
        return Location(world, x + 0.5, y.toDouble(), z + 0.5)
    }

    private fun spawn(world: World, location: Location, cfg: EvilSnowmenSettings) {
        val snowman = world.spawn(location, Snowman::class.java) { s -> configure(s, cfg) }
        alive += snowman.uniqueId
    }

    private fun configure(snowman: Snowman, cfg: EvilSnowmenSettings) {
        snowman.persistentDataContainer.set(key, PersistentDataType.BYTE, 1.toByte())
        val name = EvilSnowmanRules.pickName(cfg.names, cfg.namedFraction, Random.Default)
        snowman.customName(Component.text(name ?: "Evil Snowman", NamedTextColor.RED))
        snowman.isCustomNameVisible = true
        snowman.isDerp = false
        snowman.removeWhenFarAway = false
        snowman.getAttribute(Attribute.MAX_HEALTH)?.baseValue = cfg.health
        snowman.health = cfg.health
    }

    // Vanilla snow golems only shoot monsters, so each one is pointed at the nearest player.
    private fun startTargeting() {
        targetJob?.cancel()
        targetJob = plugin.scope.launch {
            while (isActive && alive.isNotEmpty()) {
                delay(1000L)
                retarget()
            }
        }
    }

    private fun retarget() {
        val range = plugin.settings.evilSnowmen.targetRange
        val iterator = alive.iterator()
        while (iterator.hasNext()) {
            val snowman = plugin.server.getEntity(iterator.next()) as? Snowman
            if (snowman == null || snowman.isDead) {
                iterator.remove()
                continue
            }
            snowman.target = snowman.world.players
                .filter { isTargetable(it) && it.location.distanceSquared(snowman.location) <= range * range }
                .minByOrNull { it.location.distanceSquared(snowman.location) }
        }
    }

    private fun scheduleDespawn(seconds: Long) {
        despawnJob?.cancel()
        despawnJob = null
        if (seconds <= 0L) return
        despawnJob = plugin.scope.launch {
            delay(seconds * 1000L)
            despawnJob = null
            clear()
        }
    }
}
