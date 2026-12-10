package com.napoaf.naughtyornice.managers

import kotlin.math.floor
import kotlin.random.Random

/** Snow accumulation rules as pure functions (no Bukkit types, unit tested). */
object SnowRules {

    const val MAX_LAYERS = 8

    /** What is at the top of a column. */
    sealed interface Surface {
        /** A snow layer block with [layers] layers (1-8). */
        data class Layers(val layers: Int) : Surface
        data object FullBlock : Surface
        /** A solid block that can hold a snow layer. */
        data object Solid : Surface
        /** Ice, liquids, plants, anything that cannot hold snow. */
        data object Unsupported : Surface
    }

    sealed interface Action {
        data object None : Action
        data class SetLayers(val layers: Int) : Action
        /** Eight layers become one full snow block. */
        data object ToFullBlock : Action
        data object PlaceLayerAbove : Action
    }

    /**
     * Decides what one snowfall does to a column. [depthLayers] is the snow already piled in the column and
     * [capLayers] the most allowed, so snow never piles up forever. Snow only goes into free air: it never
     * replaces another block.
     */
    fun decide(surface: Surface, aboveFree: Boolean, depthLayers: Int, capLayers: Int): Action {
        if (depthLayers >= capLayers) return Action.None
        return when (surface) {
            is Surface.Layers ->
                if (surface.layers + 1 >= MAX_LAYERS) Action.ToFullBlock else Action.SetLayers(surface.layers + 1)
            Surface.FullBlock, Surface.Solid -> if (aboveFree) Action.PlaceLayerAbove else Action.None
            Surface.Unsupported -> Action.None
        }
    }

    /**
     * Snow in a column, from the top down: each entry is the layers of one block (1-7 a snow layer block,
     * 8 a full snow block, 0 anything else). Counting stops at the first block that is not snow.
     */
    fun depth(columnTopDown: List<Int>): Int = columnTopDown.takeWhile { it > 0 }.sum()

    /** Columns to try this step: [base] times the session [multiplier], the fraction decided at random. */
    fun effectiveSamples(base: Int, multiplier: Double, random: Random): Int {
        val exact = base * multiplier
        val whole = floor(exact).toInt()
        val extra = if (random.nextDouble() < exact - whole) 1 else 0
        return (whole + extra).coerceAtLeast(0)
    }

    /** A random (dx, dz) inside the square of the given radius. */
    fun randomOffset(radius: Int, random: Random): Pair<Int, Int> =
        Pair(random.nextInt(-radius, radius + 1), random.nextInt(-radius, radius + 1))
}
