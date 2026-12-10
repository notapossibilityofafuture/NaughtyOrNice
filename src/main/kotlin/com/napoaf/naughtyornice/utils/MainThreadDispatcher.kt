package com.napoaf.naughtyornice.utils

import kotlinx.coroutines.CoroutineDispatcher
import org.bukkit.plugin.Plugin
import kotlin.coroutines.CoroutineContext

/** Runs coroutine continuations on the Bukkit main thread. */
class MainThreadDispatcher(private val plugin: Plugin) : CoroutineDispatcher() {

    override fun isDispatchNeeded(context: CoroutineContext): Boolean = !plugin.server.isPrimaryThread

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        // Scheduling on a disabled plugin throws; the scope is cancelled in onDisable anyway.
        if (!plugin.isEnabled) return
        plugin.server.scheduler.runTask(plugin, block)
    }
}
