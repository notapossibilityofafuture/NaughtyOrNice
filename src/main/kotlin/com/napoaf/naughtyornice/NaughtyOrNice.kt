package com.napoaf.naughtyornice

import com.napoaf.naughtyornice.commands.AnswerCommand
import com.napoaf.naughtyornice.commands.NnCommand
import com.napoaf.naughtyornice.commands.VoteCommand
import com.napoaf.naughtyornice.listeners.CombatListener
import com.napoaf.naughtyornice.listeners.ConnectionListener
import com.napoaf.naughtyornice.listeners.DeathListener
import com.napoaf.naughtyornice.listeners.ListListener
import com.napoaf.naughtyornice.listeners.NightListener
import com.napoaf.naughtyornice.listeners.SnowListener
import com.napoaf.naughtyornice.listeners.TriviaListener
import com.napoaf.naughtyornice.managers.EvilSnowmanManager
import com.napoaf.naughtyornice.managers.LifeManager
import com.napoaf.naughtyornice.managers.NaughtyListManager
import com.napoaf.naughtyornice.managers.NightManager
import com.napoaf.naughtyornice.managers.NiceListManager
import com.napoaf.naughtyornice.managers.ProtectionManager
import com.napoaf.naughtyornice.managers.SnowManager
import com.napoaf.naughtyornice.managers.TriviaManager
import com.napoaf.naughtyornice.services.ContentFiles
import com.napoaf.naughtyornice.services.EventService
import com.napoaf.naughtyornice.services.Messages
import com.napoaf.naughtyornice.services.NameColors
import com.napoaf.naughtyornice.services.PluginSettings
import com.napoaf.naughtyornice.services.SessionManager
import com.napoaf.naughtyornice.storage.Database
import com.napoaf.naughtyornice.storage.EventStateRepository
import com.napoaf.naughtyornice.storage.PlayerRepository
import com.napoaf.naughtyornice.utils.MainThreadDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.util.logging.Level

class NaughtyOrNice : JavaPlugin() {

    lateinit var settings: PluginSettings
        private set
    lateinit var messages: Messages
        private set
    lateinit var database: Database
        private set
    lateinit var players: PlayerRepository
        private set
    lateinit var eventState: EventStateRepository
        private set
    lateinit var lives: LifeManager
        private set
    lateinit var protection: ProtectionManager
        private set
    lateinit var naughtyList: NaughtyListManager
        private set
    lateinit var niceList: NiceListManager
        private set
    lateinit var night: NightManager
        private set
    lateinit var content: ContentFiles
        private set
    lateinit var trivia: TriviaManager
        private set
    lateinit var evilSnowmen: EvilSnowmanManager
        private set
    lateinit var snow: SnowManager
        private set
    lateinit var eventService: EventService
        private set
    lateinit var nameColors: NameColors
        private set
    lateinit var sessions: SessionManager
        private set

    /** Coroutines launched here resume on the main thread unless they switch context. */
    lateinit var scope: CoroutineScope
        private set

    private var ready = false

    override fun onEnable() {
        dataFolder.mkdirs()
        saveDefaultConfig()
        settings = PluginSettings.load(config, logger)
        messages = Messages(this).also { it.load() }
        content = ContentFiles(this).also { it.load() }

        val db = Database(File(dataFolder, "data.db"), logger)
        try {
            db.open()
        } catch (e: Throwable) {
            logger.log(Level.SEVERE, "Could not open the database, disabling plugin", e)
            server.pluginManager.disablePlugin(this)
            return
        }
        database = db
        players = PlayerRepository(db)
        eventState = EventStateRepository(db)

        scope = CoroutineScope(
            SupervisorJob() + MainThreadDispatcher(this) +
                CoroutineExceptionHandler { _, e -> logger.log(Level.SEVERE, "Unhandled error in plugin task", e) }
        )

        nameColors = NameColors(this).also { it.setup() }
        lives = LifeManager(this).also { it.loadAll() }
        eventService = EventService(this).also { it.load() }
        sessions = SessionManager(this).also { it.load() }
        protection = ProtectionManager(this)
        naughtyList = NaughtyListManager(this).also { it.load() }
        niceList = NiceListManager(this).also { it.load() }
        night = NightManager(this).also { it.load() }
        evilSnowmen = EvilSnowmanManager(this)
        trivia = TriviaManager(this).also { it.load() }
        snow = SnowManager(this).also { it.load() }

        server.pluginManager.registerEvents(ConnectionListener(this), this)
        server.pluginManager.registerEvents(DeathListener(this), this)
        server.pluginManager.registerEvents(CombatListener(this), this)
        server.pluginManager.registerEvents(ListListener(this), this)
        server.pluginManager.registerEvents(NightListener(this), this)
        server.pluginManager.registerEvents(TriviaListener(this), this)
        server.pluginManager.registerEvents(SnowListener(this), this)

        val nn = NnCommand(this)
        val cmd = getCommand("nn")
        if (cmd == null) {
            logger.severe("Command 'nn' is missing from plugin.yml")
        } else {
            cmd.setExecutor(nn)
            cmd.tabCompleter = nn
        }
        val answer = AnswerCommand(this)
        val answerCmd = getCommand("answer")
        if (answerCmd == null) {
            logger.severe("Command 'answer' is missing from plugin.yml")
        } else {
            answerCmd.setExecutor(answer)
            answerCmd.tabCompleter = answer
        }
        val vote = VoteCommand(this)
        val voteCmd = getCommand("vote")
        if (voteCmd == null) {
            logger.severe("Command 'vote' is missing from plugin.yml")
        } else {
            voteCmd.setExecutor(vote)
            voteCmd.tabCompleter = vote
        }

        // Players already online (plugin loaded while the server is running).
        server.onlinePlayers.forEach { lives.handleJoin(it) }

        naughtyList.start()
        niceList.start()
        night.start()
        trivia.start()
        snow.start()
        evilSnowmen.cleanupAll()

        ready = true
        logger.info("NaughtyOrNice ${pluginMeta.version} enabled (event active: ${eventService.active})")
    }

    override fun onDisable() {
        if (ready) {
            naughtyList.flush()
            niceList.flush()
            night.flush()
            trivia.flush()
            snow.flush()
            evilSnowmen.clear()
            sessions.flush()
            lives.flush()
            eventService.flush()
            nameColors.shutdown()
        }
        if (::scope.isInitialized) scope.cancel()
        if (::database.isInitialized) database.close()
    }

    /** Reloads config.yml and messages.yml. */
    fun reloadAll() {
        reloadConfig()
        settings = PluginSettings.load(config, logger)
        messages.load()
        content.load()
        if (ready) {
            naughtyList.start()
            niceList.start()
            night.reload()
            snow.start()
        }
    }
}
