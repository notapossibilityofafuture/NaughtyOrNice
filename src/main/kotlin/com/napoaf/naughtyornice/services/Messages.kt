package com.napoaf.naughtyornice.services

import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.io.InputStreamReader

/** Loads messages.yml (MiniMessage format). Missing keys fall back to the bundled defaults. */
class Messages(private val plugin: JavaPlugin) {

    private val mm = MiniMessage.miniMessage()
    private var cfg: FileConfiguration = YamlConfiguration()

    fun load() {
        val file = File(plugin.dataFolder, "messages.yml")
        if (!file.exists()) plugin.saveResource("messages.yml", false)
        val loaded = YamlConfiguration.loadConfiguration(file)
        plugin.getResource("messages.yml")?.use { stream ->
            loaded.setDefaults(YamlConfiguration.loadConfiguration(InputStreamReader(stream, Charsets.UTF_8)))
        }
        cfg = loaded
    }

    fun get(key: String, vararg resolvers: TagResolver): Component {
        val raw = cfg.getString(key) ?: return Component.text("Missing message: $key")
        val prefix = cfg.getString("prefix").orEmpty()
        return mm.deserialize(raw, Placeholder.parsed("prefix", prefix), *resolvers)
    }

    fun send(audience: Audience, key: String, vararg resolvers: TagResolver) {
        audience.sendMessage(get(key, *resolvers))
    }

    fun actionBar(audience: Audience, key: String, vararg resolvers: TagResolver) {
        audience.sendActionBar(get(key, *resolvers))
    }
}
