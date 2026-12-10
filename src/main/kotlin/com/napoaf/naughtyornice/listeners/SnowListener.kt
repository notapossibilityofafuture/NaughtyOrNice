package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import org.bukkit.Material
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockFadeEvent
import org.bukkit.event.weather.WeatherChangeEvent

class SnowListener(private val plugin: NaughtyOrNice) : Listener {

    // Torches and other light sources must not melt snow.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onFade(event: BlockFadeEvent) {
        if (event.block.type == Material.SNOW && plugin.snow.controls(event.block.world)) event.isCancelled = true
    }

    // It never stops snowing: clearing the weather is refused.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onWeather(event: WeatherChangeEvent) {
        if (!event.toWeatherState() && plugin.snow.keepsStorm(event.world)) event.isCancelled = true
    }
}
