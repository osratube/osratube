package com.osratube.`data`.local

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AppDatabase_Impl : AppDatabase() {
  private val _channelDao: Lazy<ChannelDao> = lazy {
    ChannelDao_Impl(this)
  }

  private val _watchHistoryDao: Lazy<WatchHistoryDao> = lazy {
    WatchHistoryDao_Impl(this)
  }

  private val _videoLibraryDao: Lazy<VideoLibraryDao> = lazy {
    VideoLibraryDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(10, "697b5bc720c0ff9332ba43a18b7b6fed", "9aeeded203a70fab6f975990f252b0be") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `child_profiles` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `gender` TEXT NOT NULL, `avatarPath` TEXT, `dailyLimitMinutes` INTEGER NOT NULL, `timeLimitEnabled` INTEGER NOT NULL, `searchEnabled` INTEGER NOT NULL, `passwordEnabled` INTEGER NOT NULL, `pinHash` TEXT, `pinSalt` TEXT, `showOriginalTitles` INTEGER NOT NULL, `castEnabled` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `allowed_channels` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` TEXT NOT NULL, `channelId` TEXT NOT NULL, `channelName` TEXT NOT NULL, `channelUrl` TEXT NOT NULL, `thumbnailUrl` TEXT NOT NULL, `videoCount` INTEGER NOT NULL, `channelKey` TEXT NOT NULL DEFAULT '')")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_allowed_channels_profileId_channelUrl` ON `allowed_channels` (`profileId`, `channelUrl`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_allowed_channels_profileId_channelKey` ON `allowed_channels` (`profileId`, `channelKey`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `blocked_videos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` TEXT NOT NULL, `videoId` TEXT NOT NULL, `videoTitle` TEXT NOT NULL, `channelName` TEXT NOT NULL)")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_blocked_videos_profileId_videoId` ON `blocked_videos` (`profileId`, `videoId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `channel_videos` (`channelKey` TEXT NOT NULL, `videoId` TEXT NOT NULL, `videoUrl` TEXT NOT NULL, `title` TEXT NOT NULL, `channelName` TEXT NOT NULL, `channelUrl` TEXT NOT NULL, `thumbnailUrl` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `publishedAtEpochMs` INTEGER NOT NULL, `uploadDateText` TEXT, `viewCount` INTEGER NOT NULL, `cachedAt` INTEGER NOT NULL, PRIMARY KEY(`channelKey`, `videoId`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_channel_videos_channelKey` ON `channel_videos` (`channelKey`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_channel_videos_channelKey_cachedAt` ON `channel_videos` (`channelKey`, `cachedAt`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `channel_sync_state` (`channelKey` TEXT NOT NULL, `channelUrl` TEXT NOT NULL, `channelName` TEXT NOT NULL, `avatarUrl` TEXT NOT NULL, `lastFetchedAt` INTEGER NOT NULL, `nextAttemptAt` INTEGER NOT NULL, `consecutiveFailures` INTEGER NOT NULL, `lastError` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`channelKey`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `favorite_videos` (`videoId` TEXT NOT NULL, `profileId` TEXT NOT NULL, `title` TEXT NOT NULL, `channelName` TEXT NOT NULL, `channelUrl` TEXT NOT NULL, `thumbnailUrl` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `videoId`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_videos_profileId` ON `favorite_videos` (`profileId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `favorite_playlists` (`playlistUrl` TEXT NOT NULL, `profileId` TEXT NOT NULL, `name` TEXT NOT NULL, `channelName` TEXT NOT NULL, `channelUrl` TEXT NOT NULL, `thumbnailUrl` TEXT NOT NULL, `videoCount` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `playlistUrl`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_playlists_profileId` ON `favorite_playlists` (`profileId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `video_metadata` (`videoId` TEXT NOT NULL, `title` TEXT NOT NULL, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`videoId`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `watch_history` (`videoId` TEXT NOT NULL, `profileId` TEXT NOT NULL, `title` TEXT NOT NULL, `channelName` TEXT NOT NULL, `channelUrl` TEXT NOT NULL, `thumbnailUrl` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `lastPositionMs` INTEGER NOT NULL, `lastWatchedAt` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `videoId`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_watch_history_profileId_lastWatchedAt` ON `watch_history` (`profileId`, `lastWatchedAt`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '697b5bc720c0ff9332ba43a18b7b6fed')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `child_profiles`")
        connection.execSQL("DROP TABLE IF EXISTS `allowed_channels`")
        connection.execSQL("DROP TABLE IF EXISTS `blocked_videos`")
        connection.execSQL("DROP TABLE IF EXISTS `channel_videos`")
        connection.execSQL("DROP TABLE IF EXISTS `channel_sync_state`")
        connection.execSQL("DROP TABLE IF EXISTS `favorite_videos`")
        connection.execSQL("DROP TABLE IF EXISTS `favorite_playlists`")
        connection.execSQL("DROP TABLE IF EXISTS `video_metadata`")
        connection.execSQL("DROP TABLE IF EXISTS `watch_history`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection): RoomOpenDelegate.ValidationResult {
        val _columnsChildProfiles: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsChildProfiles.put("id", TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("name", TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("gender", TableInfo.Column("gender", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("avatarPath", TableInfo.Column("avatarPath", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("dailyLimitMinutes", TableInfo.Column("dailyLimitMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("timeLimitEnabled", TableInfo.Column("timeLimitEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("searchEnabled", TableInfo.Column("searchEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("passwordEnabled", TableInfo.Column("passwordEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("pinHash", TableInfo.Column("pinHash", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("pinSalt", TableInfo.Column("pinSalt", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("showOriginalTitles", TableInfo.Column("showOriginalTitles", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChildProfiles.put("castEnabled", TableInfo.Column("castEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysChildProfiles: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesChildProfiles: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoChildProfiles: TableInfo = TableInfo("child_profiles", _columnsChildProfiles, _foreignKeysChildProfiles, _indicesChildProfiles)
        val _existingChildProfiles: TableInfo = read(connection, "child_profiles")
        if (!_infoChildProfiles.equals(_existingChildProfiles)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |child_profiles(com.osratube.data.entity.ChildProfile).
              | Expected:
              |""".trimMargin() + _infoChildProfiles + """
              |
              | Found:
              |""".trimMargin() + _existingChildProfiles)
        }
        val _columnsAllowedChannels: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsAllowedChannels.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("profileId", TableInfo.Column("profileId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("channelId", TableInfo.Column("channelId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("channelUrl", TableInfo.Column("channelUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("thumbnailUrl", TableInfo.Column("thumbnailUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("videoCount", TableInfo.Column("videoCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAllowedChannels.put("channelKey", TableInfo.Column("channelKey", "TEXT", true, 0, "''", TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysAllowedChannels: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesAllowedChannels: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesAllowedChannels.add(TableInfo.Index("index_allowed_channels_profileId_channelUrl", true, listOf("profileId", "channelUrl"), listOf("ASC", "ASC")))
        _indicesAllowedChannels.add(TableInfo.Index("index_allowed_channels_profileId_channelKey", false, listOf("profileId", "channelKey"), listOf("ASC", "ASC")))
        val _infoAllowedChannels: TableInfo = TableInfo("allowed_channels", _columnsAllowedChannels, _foreignKeysAllowedChannels, _indicesAllowedChannels)
        val _existingAllowedChannels: TableInfo = read(connection, "allowed_channels")
        if (!_infoAllowedChannels.equals(_existingAllowedChannels)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |allowed_channels(com.osratube.data.entity.AllowedChannel).
              | Expected:
              |""".trimMargin() + _infoAllowedChannels + """
              |
              | Found:
              |""".trimMargin() + _existingAllowedChannels)
        }
        val _columnsBlockedVideos: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsBlockedVideos.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsBlockedVideos.put("profileId", TableInfo.Column("profileId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsBlockedVideos.put("videoId", TableInfo.Column("videoId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsBlockedVideos.put("videoTitle", TableInfo.Column("videoTitle", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsBlockedVideos.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysBlockedVideos: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesBlockedVideos: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesBlockedVideos.add(TableInfo.Index("index_blocked_videos_profileId_videoId", true, listOf("profileId", "videoId"), listOf("ASC", "ASC")))
        val _infoBlockedVideos: TableInfo = TableInfo("blocked_videos", _columnsBlockedVideos, _foreignKeysBlockedVideos, _indicesBlockedVideos)
        val _existingBlockedVideos: TableInfo = read(connection, "blocked_videos")
        if (!_infoBlockedVideos.equals(_existingBlockedVideos)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |blocked_videos(com.osratube.data.entity.BlockedVideo).
              | Expected:
              |""".trimMargin() + _infoBlockedVideos + """
              |
              | Found:
              |""".trimMargin() + _existingBlockedVideos)
        }
        val _columnsChannelVideos: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsChannelVideos.put("channelKey", TableInfo.Column("channelKey", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("videoId", TableInfo.Column("videoId", "TEXT", true, 2, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("videoUrl", TableInfo.Column("videoUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("title", TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("channelUrl", TableInfo.Column("channelUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("thumbnailUrl", TableInfo.Column("thumbnailUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("durationSeconds", TableInfo.Column("durationSeconds", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("publishedAtEpochMs", TableInfo.Column("publishedAtEpochMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("uploadDateText", TableInfo.Column("uploadDateText", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("viewCount", TableInfo.Column("viewCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelVideos.put("cachedAt", TableInfo.Column("cachedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysChannelVideos: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesChannelVideos: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesChannelVideos.add(TableInfo.Index("index_channel_videos_channelKey", false, listOf("channelKey"), listOf("ASC")))
        _indicesChannelVideos.add(TableInfo.Index("index_channel_videos_channelKey_cachedAt", false, listOf("channelKey", "cachedAt"), listOf("ASC", "ASC")))
        val _infoChannelVideos: TableInfo = TableInfo("channel_videos", _columnsChannelVideos, _foreignKeysChannelVideos, _indicesChannelVideos)
        val _existingChannelVideos: TableInfo = read(connection, "channel_videos")
        if (!_infoChannelVideos.equals(_existingChannelVideos)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |channel_videos(com.osratube.data.entity.ChannelVideo).
              | Expected:
              |""".trimMargin() + _infoChannelVideos + """
              |
              | Found:
              |""".trimMargin() + _existingChannelVideos)
        }
        val _columnsChannelSyncState: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsChannelSyncState.put("channelKey", TableInfo.Column("channelKey", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("channelUrl", TableInfo.Column("channelUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("avatarUrl", TableInfo.Column("avatarUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("lastFetchedAt", TableInfo.Column("lastFetchedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("nextAttemptAt", TableInfo.Column("nextAttemptAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("consecutiveFailures", TableInfo.Column("consecutiveFailures", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("lastError", TableInfo.Column("lastError", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChannelSyncState.put("updatedAt", TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysChannelSyncState: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesChannelSyncState: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoChannelSyncState: TableInfo = TableInfo("channel_sync_state", _columnsChannelSyncState, _foreignKeysChannelSyncState, _indicesChannelSyncState)
        val _existingChannelSyncState: TableInfo = read(connection, "channel_sync_state")
        if (!_infoChannelSyncState.equals(_existingChannelSyncState)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |channel_sync_state(com.osratube.data.entity.ChannelSyncState).
              | Expected:
              |""".trimMargin() + _infoChannelSyncState + """
              |
              | Found:
              |""".trimMargin() + _existingChannelSyncState)
        }
        val _columnsFavoriteVideos: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsFavoriteVideos.put("videoId", TableInfo.Column("videoId", "TEXT", true, 2, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("profileId", TableInfo.Column("profileId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("title", TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("channelUrl", TableInfo.Column("channelUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("thumbnailUrl", TableInfo.Column("thumbnailUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("durationSeconds", TableInfo.Column("durationSeconds", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoriteVideos.put("savedAt", TableInfo.Column("savedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysFavoriteVideos: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesFavoriteVideos: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesFavoriteVideos.add(TableInfo.Index("index_favorite_videos_profileId", false, listOf("profileId"), listOf("ASC")))
        val _infoFavoriteVideos: TableInfo = TableInfo("favorite_videos", _columnsFavoriteVideos, _foreignKeysFavoriteVideos, _indicesFavoriteVideos)
        val _existingFavoriteVideos: TableInfo = read(connection, "favorite_videos")
        if (!_infoFavoriteVideos.equals(_existingFavoriteVideos)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |favorite_videos(com.osratube.data.entity.FavoriteVideo).
              | Expected:
              |""".trimMargin() + _infoFavoriteVideos + """
              |
              | Found:
              |""".trimMargin() + _existingFavoriteVideos)
        }
        val _columnsFavoritePlaylists: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsFavoritePlaylists.put("playlistUrl", TableInfo.Column("playlistUrl", "TEXT", true, 2, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("profileId", TableInfo.Column("profileId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("name", TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("channelUrl", TableInfo.Column("channelUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("thumbnailUrl", TableInfo.Column("thumbnailUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("videoCount", TableInfo.Column("videoCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsFavoritePlaylists.put("savedAt", TableInfo.Column("savedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysFavoritePlaylists: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesFavoritePlaylists: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesFavoritePlaylists.add(TableInfo.Index("index_favorite_playlists_profileId", false, listOf("profileId"), listOf("ASC")))
        val _infoFavoritePlaylists: TableInfo = TableInfo("favorite_playlists", _columnsFavoritePlaylists, _foreignKeysFavoritePlaylists, _indicesFavoritePlaylists)
        val _existingFavoritePlaylists: TableInfo = read(connection, "favorite_playlists")
        if (!_infoFavoritePlaylists.equals(_existingFavoritePlaylists)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |favorite_playlists(com.osratube.data.entity.FavoritePlaylist).
              | Expected:
              |""".trimMargin() + _infoFavoritePlaylists + """
              |
              | Found:
              |""".trimMargin() + _existingFavoritePlaylists)
        }
        val _columnsVideoMetadata: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsVideoMetadata.put("videoId", TableInfo.Column("videoId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsVideoMetadata.put("title", TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsVideoMetadata.put("fetchedAt", TableInfo.Column("fetchedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysVideoMetadata: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesVideoMetadata: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoVideoMetadata: TableInfo = TableInfo("video_metadata", _columnsVideoMetadata, _foreignKeysVideoMetadata, _indicesVideoMetadata)
        val _existingVideoMetadata: TableInfo = read(connection, "video_metadata")
        if (!_infoVideoMetadata.equals(_existingVideoMetadata)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |video_metadata(com.osratube.data.entity.VideoMetadata).
              | Expected:
              |""".trimMargin() + _infoVideoMetadata + """
              |
              | Found:
              |""".trimMargin() + _existingVideoMetadata)
        }
        val _columnsWatchHistory: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsWatchHistory.put("videoId", TableInfo.Column("videoId", "TEXT", true, 2, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("profileId", TableInfo.Column("profileId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("title", TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("channelName", TableInfo.Column("channelName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("channelUrl", TableInfo.Column("channelUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("thumbnailUrl", TableInfo.Column("thumbnailUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("durationSeconds", TableInfo.Column("durationSeconds", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("lastPositionMs", TableInfo.Column("lastPositionMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsWatchHistory.put("lastWatchedAt", TableInfo.Column("lastWatchedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysWatchHistory: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesWatchHistory: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesWatchHistory.add(TableInfo.Index("index_watch_history_profileId_lastWatchedAt", false, listOf("profileId", "lastWatchedAt"), listOf("ASC", "ASC")))
        val _infoWatchHistory: TableInfo = TableInfo("watch_history", _columnsWatchHistory, _foreignKeysWatchHistory, _indicesWatchHistory)
        val _existingWatchHistory: TableInfo = read(connection, "watch_history")
        if (!_infoWatchHistory.equals(_existingWatchHistory)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |watch_history(com.osratube.data.entity.WatchHistory).
              | Expected:
              |""".trimMargin() + _infoWatchHistory + """
              |
              | Found:
              |""".trimMargin() + _existingWatchHistory)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "child_profiles", "allowed_channels", "blocked_videos", "channel_videos", "channel_sync_state", "favorite_videos", "favorite_playlists", "video_metadata", "watch_history")
  }

  public override fun clearAllTables() {
    super.performClear(false, "child_profiles", "allowed_channels", "blocked_videos", "channel_videos", "channel_sync_state", "favorite_videos", "favorite_playlists", "video_metadata", "watch_history")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(ChannelDao::class, ChannelDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(WatchHistoryDao::class, WatchHistoryDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(VideoLibraryDao::class, VideoLibraryDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>): List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun channelDao(): ChannelDao = _channelDao.value

  public override fun watchHistoryDao(): WatchHistoryDao = _watchHistoryDao.value

  public override fun videoLibraryDao(): VideoLibraryDao = _videoLibraryDao.value
}
