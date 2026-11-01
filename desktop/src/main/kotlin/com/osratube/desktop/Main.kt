package com.osratube.desktop

import com.osratube.core.storage.PropertiesKeyValueStore
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.openDesktopDatabase
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.security.PinManager
import com.osratube.data.security.ProfilePinHasher
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private const val DEFAULT_DB_NAME = "osratube_desktop.db"
private const val DEFAULT_SETTINGS_NAME = "desktop.properties"
private const val DEMO_PROFILE_ID = "desktop-demo"
private const val LOCKED_PROFILE_ID = "desktop-locked"

fun main(args: Array<String>) = runBlocking {
    val options = parseOptions(args)
    if (options.help) {
        printHelp()
        return@runBlocking
    }

    val dataDir = (options.dataDir?.let { File(it) } ?: defaultDataDir()).apply { mkdirs() }
    val dbPath = options.dbPath ?: File(dataDir, DEFAULT_DB_NAME).path
    val settings = PropertiesKeyValueStore(File(dataDir, DEFAULT_SETTINGS_NAME))
    val database = openDesktopDatabase(dbPath)

    try {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()
        val historyDao = database.watchHistoryDao()

        when (val command = options.command) {
            "summary" -> {
                settings.putString("last_command", command)
                val profiles = channelDao.getAllProfiles().first()
                println("Database: $dbPath")
                println("Profiles: ${profiles.size}")
                profiles.forEach { profile ->
                    val channels = channelDao.getChannelsForProfile(profile.id).first()
                    val favorites = libraryDao.observeFavorites(profile.id).first()
                    val history = historyDao.observeRecent(profile.id, limit = 100).first()
                    println(
                        "  ${profile.id}\t${profile.name}\t" +
                            "channels=${channels.size}\t" +
                            "favorites=${favorites.size}\thistory=${history.size}"
                    )
                }
            }

            "profiles" -> {
                settings.putString("last_command", command)
                channelDao.getAllProfiles().first().forEach { profile ->
                    println("${profile.id}\t${profile.name}\t${profile.gender}")
                }
            }

            "channels" -> {
                val profileId = options.argument ?: missingProfile("channels")
                channelDao.getChannelsForProfile(profileId).first().forEach { channel ->
                    println("${channel.channelKey}\t${channel.channelName}\t${channel.channelUrl}")
                }
            }

            "favorites" -> {
                val profileId = options.argument ?: missingProfile("favorites")
                libraryDao.observeFavorites(profileId).first().forEach { favorite ->
                    println("${favorite.videoId}\t${favorite.title}\t${favorite.channelName}")
                }
            }

            "history" -> {
                val profileId = options.argument ?: missingProfile("history")
                historyDao.observeRecent(profileId, limit = 50).first().forEach { entry ->
                    println(
                        "${entry.videoId}\t${entry.title}\t" +
                            "positionMs=${entry.lastPositionMs}"
                    )
                }
            }

            "seed" -> {
                seedDemo(channelDao, libraryDao, historyDao)
                settings.putString("last_seed_profile", DEMO_PROFILE_ID)
                OnboardingManager(settings).setCompleted(true)
                val pinManager = PinManager(settings, createDefaultPin = false)
                if (!pinManager.isPinSet()) {
                    pinManager.setPin("1234")
                    println("Dev parent PIN: 1234")
                }
                println("Seeded profiles '$DEMO_PROFILE_ID' and '$LOCKED_PROFILE_ID'")
            }

            "settings" -> {
                println("last_command=${settings.getString("last_command")}")
                println("last_seed_profile=${settings.getString("last_seed_profile")}")
            }

            "set" -> {
                val key = options.argument ?: error("Usage: set <key> <value>")
                val value = options.extraArgument ?: error("Usage: set <key> <value>")
                settings.putString(key, value)
                println("$key=$value")
            }

            "help" -> printHelp()

            else -> {
                println("Unknown command: $command")
                printHelp()
            }
        }
    } finally {
        database.close()
    }
}

private suspend fun seedDemo(
    channelDao: com.osratube.data.local.ChannelDao,
    libraryDao: com.osratube.data.local.VideoLibraryDao,
    historyDao: com.osratube.data.local.WatchHistoryDao
) {
    channelDao.insertProfile(
        ChildProfile(id = DEMO_PROFILE_ID, name = "Desktop Demo")
    )

    val lockedSalt = ProfilePinHasher.generateSalt()
    channelDao.insertProfile(
        ChildProfile(
            id = LOCKED_PROFILE_ID,
            name = "Locked Demo",
            passwordEnabled = true,
            pinHash = ProfilePinHasher.hash("1234", lockedSalt),
            pinSalt = lockedSalt
        )
    )

    channelDao.insertChannel(
        AllowedChannel(
            profileId = DEMO_PROFILE_ID,
            channelId = "demo-channel",
            channelName = "Demo Channel",
            channelUrl = "https://www.youtube.com/@demo",
            channelKey = "demo-channel"
        )
    )
    libraryDao.upsertFavorite(
        FavoriteVideo(
            videoId = "demo-video",
            profileId = DEMO_PROFILE_ID,
            title = "Demo Video",
            channelName = "Demo Channel",
            channelUrl = "https://www.youtube.com/@demo"
        )
    )
    historyDao.upsert(
        WatchHistory(
            videoId = "demo-video",
            profileId = DEMO_PROFILE_ID,
            title = "Demo Video",
            channelName = "Demo Channel",
            channelUrl = "https://www.youtube.com/@demo",
            lastPositionMs = 42_000
        )
    )
}

private fun missingProfile(command: String): Nothing {
    error("Usage: $command <profileId>")
}

private fun defaultDataDir(): File {
    return File(System.getProperty("user.home"), ".osratube")
}

private data class Options(
    val command: String,
    val argument: String?,
    val extraArgument: String?,
    val dbPath: String?,
    val dataDir: String?,
    val help: Boolean
)

private fun parseOptions(args: Array<String>): Options {
    var dbPath: String? = null
    var dataDir: String? = null
    var help = false
    val positional = mutableListOf<String>()
    var index = 0
    while (index < args.size) {
        when (val argument = args[index]) {
            "--db" -> {
                dbPath = args.getOrNull(++index)
                    ?: error("Missing value for --db")
            }

            "--data-dir" -> {
                dataDir = args.getOrNull(++index)
                    ?: error("Missing value for --data-dir")
            }

            "-h", "--help" -> help = true

            else -> positional += argument
        }
        index++
    }
    return Options(
        command = positional.getOrNull(0) ?: "summary",
        argument = positional.getOrNull(1),
        extraArgument = positional.getOrNull(2),
        dbPath = dbPath,
        dataDir = dataDir,
        help = help
    )
}

private fun printHelp() {
    println(
        """
        OsraTube desktop harness

        Usage:
          :desktop:run [--db <path>] [--data-dir <dir>] <command> [args]

        Commands:
          summary                 Show profile counts (default)
          profiles                List child profiles
          channels <profileId>    List approved channels
          favorites <profileId>   List favorite videos
          history <profileId>     List watch history
          seed                    Insert demo profile/channel/favorites/history
          settings                Show harness settings
          set <key> <value>       Write a harness setting
          help                    Show this help
        """.trimIndent()
    )
}
