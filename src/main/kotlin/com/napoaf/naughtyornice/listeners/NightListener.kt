package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.managers.NightRules
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerBedEnterEvent
import org.bukkit.event.world.TimeSkipEvent

class NightListener(private val plugin: NaughtyOrNice) : Listener {

    // Players cannot sleep before the Westminster Chimes.
    @EventHandler(priority = EventPriority.HIGH)
    fun onBedEnter(event: PlayerBedEnterEvent) {
        val world = event.player.world
        if (!plugin.night.controls(world)) return
        // Daytime and other vanilla refusals keep their own messages.
        if (event.bedEnterResult != PlayerBedEnterEvent.BedEnterResult.OK) return
        if (plugin.night.canSleep(world)) return
        event.setUseBed(Event.Result.DENY)
        plugin.messages.send(event.player, "night-too-excited")
    }

    // The night cannot end by itself while the sequence is active (everyone asleep would skip it).
    @EventHandler(priority = EventPriority.HIGH)
    fun onTimeSkip(event: TimeSkipEvent) {
        if (event.skipReason != TimeSkipEvent.SkipReason.NIGHT_SKIP) return
        if (!plugin.night.controls(event.world)) return
        if (NightRules.blocksVanillaSkip(plugin.night.phase)) event.isCancelled = true
    }
}
