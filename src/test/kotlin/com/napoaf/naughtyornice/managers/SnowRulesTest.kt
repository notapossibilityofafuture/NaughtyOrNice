package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.managers.SnowRules.Action
import com.napoaf.naughtyornice.managers.SnowRules.Surface
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SnowRulesTest {

    private val cap = 32 // 4 blocks of 8 layers

    // ---- eight layers form a full block ----

    @Test
    fun aSnowLayerGrowsOneLayerAtATime() {
        assertEquals(Action.SetLayers(2), SnowRules.decide(Surface.Layers(1), aboveFree = true, depthLayers = 1, capLayers = cap))
        assertEquals(Action.SetLayers(7), SnowRules.decide(Surface.Layers(6), aboveFree = true, depthLayers = 6, capLayers = cap))
    }

    @Test
    fun eightLayersBecomeAFullSnowBlock() {
        assertEquals(Action.ToFullBlock, SnowRules.decide(Surface.Layers(7), aboveFree = true, depthLayers = 7, capLayers = cap))
        assertEquals(Action.ToFullBlock, SnowRules.decide(Surface.Layers(8), aboveFree = true, depthLayers = 8, capLayers = cap))
    }

    @Test
    fun aFullBlockOrSolidGroundGetsANewLayerOnTop() {
        assertEquals(Action.PlaceLayerAbove, SnowRules.decide(Surface.FullBlock, aboveFree = true, depthLayers = 8, capLayers = cap))
        assertEquals(Action.PlaceLayerAbove, SnowRules.decide(Surface.Solid, aboveFree = true, depthLayers = 0, capLayers = cap))
    }

    // ---- snow never replaces blocks or sits where it cannot ----

    @Test
    fun snowNeverReplacesABlockAbove() {
        assertEquals(Action.None, SnowRules.decide(Surface.Solid, aboveFree = false, depthLayers = 0, capLayers = cap))
        assertEquals(Action.None, SnowRules.decide(Surface.FullBlock, aboveFree = false, depthLayers = 8, capLayers = cap))
    }

    @Test
    fun unsupportedSurfacesGetNoSnow() {
        assertEquals(Action.None, SnowRules.decide(Surface.Unsupported, aboveFree = true, depthLayers = 0, capLayers = cap))
    }

    // ---- snow does not pile up forever ----

    @Test
    fun theDepthCapStopsAccumulation() {
        assertEquals(Action.None, SnowRules.decide(Surface.Layers(3), aboveFree = true, depthLayers = cap, capLayers = cap))
        assertEquals(Action.None, SnowRules.decide(Surface.FullBlock, aboveFree = true, depthLayers = cap + 8, capLayers = cap))
        assertEquals(Action.SetLayers(4), SnowRules.decide(Surface.Layers(3), aboveFree = true, depthLayers = cap - 1, capLayers = cap))
    }

    @Test
    fun depthCountsTheSnowFromTheTopDownToTheFirstOtherBlock() {
        assertEquals(0, SnowRules.depth(listOf(0)))
        assertEquals(3, SnowRules.depth(listOf(3, 0, 8)))
        assertEquals(19, SnowRules.depth(listOf(3, 8, 8, 0, 8)))
        assertEquals(0, SnowRules.depth(emptyList()))
    }

    // ---- session speed ----

    @Test
    fun theSessionMultiplierScalesTheSamples() {
        assertEquals(6, SnowRules.effectiveSamples(6, 1.0, Random(1)))
        assertEquals(12, SnowRules.effectiveSamples(6, 2.0, Random(1)))
        assertEquals(0, SnowRules.effectiveSamples(6, 0.0, Random(1)))
        assertEquals(0, SnowRules.effectiveSamples(0, 3.0, Random(1)))
    }

    @Test
    fun fractionalSamplesAverageOut() {
        var total = 0
        for (seed in 0 until 2000) total += SnowRules.effectiveSamples(3, 0.5, Random(seed))
        val average = total / 2000.0
        assertTrue(average in 1.35..1.65, "average was $average")
    }

    // ---- where snow falls ----

    @Test
    fun offsetsStayInsideTheRadius() {
        for (seed in 0 until 500) {
            val (dx, dz) = SnowRules.randomOffset(10, Random(seed))
            assertTrue(dx in -10..10 && dz in -10..10)
        }
        assertEquals(Pair(0, 0), SnowRules.randomOffset(0, Random(1)))
    }
}
