package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.services.SnowSettings
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.bukkit.GameMode
import org.bukkit.HeightMap
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.block.data.type.Snow
import org.bukkit.scheduler.BukkitTask
import kotlin.random.Random

/**
 * Perpetual snowfall and snow accumulation. A timer samples a few random columns around each player (only in
 * chunks that are already loaded, never scanning chunks), and adds one snow layer to the top of the column.
 * Eight layers become a full snow block. Blocks are changed without physics updates, one cap per step.
 * Call from the main thread.
 */
class SnowManager(private val plugin: NaughtyOrNice) {

    /** Runtime switch (`/nn snow toggle`), saved in the database. */
    var active: Boolean = true
        private set

    /** Blocks changed by the last step, for /nn snow status. */
    var lastChanges: Int = 0
        private set

    private var task: BukkitTask? = null
    private var steps = 0L

    // ---------- lifecycle ----------

    fun load() {
        active = runBlocking { plugin.eventState.get(KEY) } != "false"
    }

    /** Starts (or restarts after /nn reload) the timer. Never leaves two timers running. */
    fun start() {
        task?.cancel()
        val interval = plugin.settings.snow.intervalTicks
        task = plugin.server.scheduler.runTaskTimer(plugin, Runnable { tick() }, interval, interval)
        plugin.server.worlds.filter { controls(it) }.forEach { enforceWeather(it) }
    }

    fun flush() {
        val value = active
        runBlocking { plugin.eventState.set(KEY, value.toString()) }
    }

    fun toggle(): Boolean {
        active = !active
        val value = active
        plugin.scope.launch { plugin.eventState.set(KEY, value.toString()) }
        return active
    }

    // ---------- queries ----------

    /** True when the snow rules apply in this world right now. */
    fun controls(world: World): Boolean {
        val cfg = plugin.settings.snow
        return cfg.enabled && active && plugin.eventService.active && cfg.worlds.matches(world.name)
    }

    /** True when the weather must not clear in this world. */
    fun keepsStorm(world: World): Boolean = plugin.settings.snow.keepStorm && controls(world)

    fun snowWorldNames(): List<String> = plugin.server.worlds.filter { controls(it) }.map { it.name }

    // ---------- the timer ----------

    private fun tick() {
        steps++
        // Weather is re-checked every few steps (vanilla may start a clear spell at any time).
        if (steps % 5L == 0L) plugin.server.worlds.filter { keepsStorm(it) }.forEach { enforceWeather(it) }
        step()
    }

    private fun enforceWeather(world: World) {
        if (!plugin.settings.snow.keepStorm) return
        if (!world.hasStorm()) world.setStorm(true)
        if (world.weatherDuration < 12000) world.weatherDuration = 1_000_000
    }

    private fun step() {
        lastChanges = 0
        val cfg = plugin.settings.snow
        var budget = cfg.maxChangesPerStep
        val multiplier = plugin.sessions.profile.snowMultiplier

        for (world in plugin.server.worlds) {
            if (!controls(world)) continue
            for (player in world.players) {
                if (budget <= 0) return
                if (player.gameMode == GameMode.SPECTATOR) continue
                val samples = SnowRules.effectiveSamples(cfg.samplesPerPlayer, multiplier, Random.Default)
                for (i in 0 until samples) {
                    if (budget <= 0) break
                    val (dx, dz) = SnowRules.randomOffset(cfg.radius, Random.Default)
                    if (accumulate(world, player.location.blockX + dx, player.location.blockZ + dz, cfg)) {
                        budget--
                        lastChanges++
                    }
                }
            }
        }
    }

    // ---------- one column ----------

    /** Adds snow to one column. Returns true if a block changed. */
    private fun accumulate(world: World, x: Int, z: Int, cfg: SnowSettings): Boolean {
        // Never load or generate chunks: only columns that are already loaded.
        if (!world.isChunkLoaded(x shr 4, z shr 4)) return false
        val topY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES)
        if (topY < world.minHeight) return false

        var surface = world.getBlockAt(x, topY, z)
        // A thin snow layer may not count as motion blocking, so look one block up as well.
        val above = surface.getRelative(BlockFace.UP)
        if (above.type == Material.SNOW) surface = above

        if (cfg.dryBiomes.matches(world.getBiome(x, surface.y, z).key.toString())) return false

        val depth = SnowRules.depth(columnTopDown(surface, cfg.maxDepthBlocks + 1))
        val free = surface.getRelative(BlockFace.UP).type.isAir
        return when (val action = SnowRules.decide(classify(surface), free, depth, cfg.maxDepthBlocks * SnowRules.MAX_LAYERS)) {
            SnowRules.Action.None -> false
            is SnowRules.Action.SetLayers -> {
                val data = surface.blockData as Snow
                data.layers = action.layers
                surface.setBlockData(data, false)
                true
            }
            SnowRules.Action.ToFullBlock -> {
                surface.setType(Material.SNOW_BLOCK, false)
                true
            }
            SnowRules.Action.PlaceLayerAbove -> {
                surface.getRelative(BlockFace.UP).setType(Material.SNOW, false)
                true
            }
        }
    }

    private fun classify(block: Block): SnowRules.Surface = when {
        block.type == Material.SNOW -> SnowRules.Surface.Layers((block.blockData as Snow).layers)
        block.type == Material.SNOW_BLOCK -> SnowRules.Surface.FullBlock
        canHoldSnow(block.type) -> SnowRules.Surface.Solid
        else -> SnowRules.Surface.Unsupported
    }

    // Full solid blocks only: no ice, magma, liquids, plants or partial blocks.
    private fun canHoldSnow(type: Material): Boolean =
        type.isSolid && type.isOccluding && type !in NO_SNOW

    private fun columnTopDown(top: Block, maxBlocks: Int): List<Int> {
        val column = ArrayList<Int>(maxBlocks)
        var block = top
        for (i in 0 until maxBlocks) {
            val value = when (block.type) {
                Material.SNOW -> (block.blockData as Snow).layers
                Material.SNOW_BLOCK -> SnowRules.MAX_LAYERS
                else -> 0
            }
            column += value
            if (value == 0) break
            block = block.getRelative(BlockFace.DOWN)
        }
        return column
    }

    private companion object {
        const val KEY = "snow.active"
        val NO_SNOW = setOf(Material.ICE, Material.PACKED_ICE, Material.BLUE_ICE, Material.MAGMA_BLOCK, Material.BARRIER)
    }
}
