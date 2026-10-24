package com.osratube.`data`.local

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.osratube.`data`.entity.ChannelSyncState
import com.osratube.`data`.entity.ChannelVideo
import com.osratube.`data`.entity.FavoritePlaylist
import com.osratube.`data`.entity.FavoriteVideo
import com.osratube.`data`.entity.VideoMetadata
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class VideoLibraryDao_Impl(
  __db: RoomDatabase,
) : VideoLibraryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfChannelVideo: EntityInsertAdapter<ChannelVideo>

  private val __insertAdapterOfVideoMetadata: EntityInsertAdapter<VideoMetadata>

  private val __insertAdapterOfFavoriteVideo: EntityInsertAdapter<FavoriteVideo>

  private val __insertAdapterOfFavoritePlaylist: EntityInsertAdapter<FavoritePlaylist>

  private val __insertAdapterOfChannelSyncState: EntityInsertAdapter<ChannelSyncState>
  init {
    this.__db = __db
    this.__insertAdapterOfChannelVideo = object : EntityInsertAdapter<ChannelVideo>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `channel_videos` (`channelKey`,`videoId`,`videoUrl`,`title`,`channelName`,`channelUrl`,`thumbnailUrl`,`durationSeconds`,`publishedAtEpochMs`,`uploadDateText`,`viewCount`,`cachedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ChannelVideo) {
        statement.bindText(1, entity.channelKey)
        statement.bindText(2, entity.videoId)
        statement.bindText(3, entity.videoUrl)
        statement.bindText(4, entity.title)
        statement.bindText(5, entity.channelName)
        statement.bindText(6, entity.channelUrl)
        statement.bindText(7, entity.thumbnailUrl)
        statement.bindLong(8, entity.durationSeconds)
        statement.bindLong(9, entity.publishedAtEpochMs)
        val _tmpUploadDateText: String? = entity.uploadDateText
        if (_tmpUploadDateText == null) {
          statement.bindNull(10)
        } else {
          statement.bindText(10, _tmpUploadDateText)
        }
        statement.bindLong(11, entity.viewCount)
        statement.bindLong(12, entity.cachedAt)
      }
    }
    this.__insertAdapterOfVideoMetadata = object : EntityInsertAdapter<VideoMetadata>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `video_metadata` (`videoId`,`title`,`fetchedAt`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: VideoMetadata) {
        statement.bindText(1, entity.videoId)
        statement.bindText(2, entity.title)
        statement.bindLong(3, entity.fetchedAt)
      }
    }
    this.__insertAdapterOfFavoriteVideo = object : EntityInsertAdapter<FavoriteVideo>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `favorite_videos` (`videoId`,`profileId`,`title`,`channelName`,`channelUrl`,`thumbnailUrl`,`durationSeconds`,`savedAt`) VALUES (?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: FavoriteVideo) {
        statement.bindText(1, entity.videoId)
        statement.bindText(2, entity.profileId)
        statement.bindText(3, entity.title)
        statement.bindText(4, entity.channelName)
        statement.bindText(5, entity.channelUrl)
        statement.bindText(6, entity.thumbnailUrl)
        statement.bindLong(7, entity.durationSeconds)
        statement.bindLong(8, entity.savedAt)
      }
    }
    this.__insertAdapterOfFavoritePlaylist = object : EntityInsertAdapter<FavoritePlaylist>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `favorite_playlists` (`playlistUrl`,`profileId`,`name`,`channelName`,`channelUrl`,`thumbnailUrl`,`videoCount`,`savedAt`) VALUES (?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: FavoritePlaylist) {
        statement.bindText(1, entity.playlistUrl)
        statement.bindText(2, entity.profileId)
        statement.bindText(3, entity.name)
        statement.bindText(4, entity.channelName)
        statement.bindText(5, entity.channelUrl)
        statement.bindText(6, entity.thumbnailUrl)
        statement.bindLong(7, entity.videoCount)
        statement.bindLong(8, entity.savedAt)
      }
    }
    this.__insertAdapterOfChannelSyncState = object : EntityInsertAdapter<ChannelSyncState>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `channel_sync_state` (`channelKey`,`channelUrl`,`channelName`,`avatarUrl`,`lastFetchedAt`,`nextAttemptAt`,`consecutiveFailures`,`lastError`,`updatedAt`) VALUES (?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ChannelSyncState) {
        statement.bindText(1, entity.channelKey)
        statement.bindText(2, entity.channelUrl)
        statement.bindText(3, entity.channelName)
        statement.bindText(4, entity.avatarUrl)
        statement.bindLong(5, entity.lastFetchedAt)
        statement.bindLong(6, entity.nextAttemptAt)
        statement.bindLong(7, entity.consecutiveFailures.toLong())
        val _tmpLastError: String? = entity.lastError
        if (_tmpLastError == null) {
          statement.bindNull(8)
        } else {
          statement.bindText(8, _tmpLastError)
        }
        statement.bindLong(9, entity.updatedAt)
      }
    }
  }

  public override suspend fun upsertVideos(videos: List<ChannelVideo>): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfChannelVideo.insert(_connection, videos)
  }

  public override suspend fun upsertVideoMetadata(metadata: VideoMetadata): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfVideoMetadata.insert(_connection, metadata)
  }

  public override suspend fun upsertFavorite(video: FavoriteVideo): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfFavoriteVideo.insert(_connection, video)
  }

  public override suspend fun upsertFavoritePlaylist(playlist: FavoritePlaylist): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfFavoritePlaylist.insert(_connection, playlist)
  }

  public override suspend fun upsertSyncState(state: ChannelSyncState): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfChannelSyncState.insert(_connection, state)
  }

  public override fun observeVideos(channelKey: String): Flow<List<ChannelVideo>> {
    val _sql: String = """
        |
        |        SELECT * FROM channel_videos
        |        WHERE channelKey = ?
        |        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("channel_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfVideoUrl: Int = getColumnIndexOrThrow(_stmt, "videoUrl")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfPublishedAtEpochMs: Int = getColumnIndexOrThrow(_stmt, "publishedAtEpochMs")
        val _columnIndexOfUploadDateText: Int = getColumnIndexOrThrow(_stmt, "uploadDateText")
        val _columnIndexOfViewCount: Int = getColumnIndexOrThrow(_stmt, "viewCount")
        val _columnIndexOfCachedAt: Int = getColumnIndexOrThrow(_stmt, "cachedAt")
        val _result: MutableList<ChannelVideo> = mutableListOf()
        while (_stmt.step()) {
          val _item: ChannelVideo
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpVideoUrl: String
          _tmpVideoUrl = _stmt.getText(_columnIndexOfVideoUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpDurationSeconds: Long
          _tmpDurationSeconds = _stmt.getLong(_columnIndexOfDurationSeconds)
          val _tmpPublishedAtEpochMs: Long
          _tmpPublishedAtEpochMs = _stmt.getLong(_columnIndexOfPublishedAtEpochMs)
          val _tmpUploadDateText: String?
          if (_stmt.isNull(_columnIndexOfUploadDateText)) {
            _tmpUploadDateText = null
          } else {
            _tmpUploadDateText = _stmt.getText(_columnIndexOfUploadDateText)
          }
          val _tmpViewCount: Long
          _tmpViewCount = _stmt.getLong(_columnIndexOfViewCount)
          val _tmpCachedAt: Long
          _tmpCachedAt = _stmt.getLong(_columnIndexOfCachedAt)
          _item = ChannelVideo(_tmpChannelKey,_tmpVideoId,_tmpVideoUrl,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpPublishedAtEpochMs,_tmpUploadDateText,_tmpViewCount,_tmpCachedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getVideos(channelKey: String): List<ChannelVideo> {
    val _sql: String = """
        |
        |        SELECT * FROM channel_videos
        |        WHERE channelKey = ?
        |        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        |        
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfVideoUrl: Int = getColumnIndexOrThrow(_stmt, "videoUrl")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfPublishedAtEpochMs: Int = getColumnIndexOrThrow(_stmt, "publishedAtEpochMs")
        val _columnIndexOfUploadDateText: Int = getColumnIndexOrThrow(_stmt, "uploadDateText")
        val _columnIndexOfViewCount: Int = getColumnIndexOrThrow(_stmt, "viewCount")
        val _columnIndexOfCachedAt: Int = getColumnIndexOrThrow(_stmt, "cachedAt")
        val _result: MutableList<ChannelVideo> = mutableListOf()
        while (_stmt.step()) {
          val _item: ChannelVideo
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpVideoUrl: String
          _tmpVideoUrl = _stmt.getText(_columnIndexOfVideoUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpDurationSeconds: Long
          _tmpDurationSeconds = _stmt.getLong(_columnIndexOfDurationSeconds)
          val _tmpPublishedAtEpochMs: Long
          _tmpPublishedAtEpochMs = _stmt.getLong(_columnIndexOfPublishedAtEpochMs)
          val _tmpUploadDateText: String?
          if (_stmt.isNull(_columnIndexOfUploadDateText)) {
            _tmpUploadDateText = null
          } else {
            _tmpUploadDateText = _stmt.getText(_columnIndexOfUploadDateText)
          }
          val _tmpViewCount: Long
          _tmpViewCount = _stmt.getLong(_columnIndexOfViewCount)
          val _tmpCachedAt: Long
          _tmpCachedAt = _stmt.getLong(_columnIndexOfCachedAt)
          _item = ChannelVideo(_tmpChannelKey,_tmpVideoId,_tmpVideoUrl,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpPublishedAtEpochMs,_tmpUploadDateText,_tmpViewCount,_tmpCachedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getVideoCount(channelKey: String): Int {
    val _sql: String = "SELECT COUNT(*) FROM channel_videos WHERE channelKey = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getLastCachedAt(channelKey: String): Long? {
    val _sql: String = "SELECT MAX(cachedAt) FROM channel_videos WHERE channelKey = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        val _result: Long?
        if (_stmt.step()) {
          val _tmp: Long?
          if (_stmt.isNull(0)) {
            _tmp = null
          } else {
            _tmp = _stmt.getLong(0)
          }
          _result = _tmp
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeFeed(profileId: String): Flow<List<ChannelVideo>> {
    val _sql: String = """
        |
        |        SELECT DISTINCT cv.* FROM channel_videos cv
        |        INNER JOIN allowed_channels ac ON ac.channelKey = cv.channelKey
        |        WHERE ac.profileId = ?
        |        AND ac.channelKey != ''
        |        AND NOT EXISTS (
        |            SELECT 1 FROM blocked_videos bv
        |            WHERE bv.profileId = ? AND bv.videoId = cv.videoId
        |        )
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("channel_videos", "allowed_channels", "blocked_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfVideoUrl: Int = getColumnIndexOrThrow(_stmt, "videoUrl")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfPublishedAtEpochMs: Int = getColumnIndexOrThrow(_stmt, "publishedAtEpochMs")
        val _columnIndexOfUploadDateText: Int = getColumnIndexOrThrow(_stmt, "uploadDateText")
        val _columnIndexOfViewCount: Int = getColumnIndexOrThrow(_stmt, "viewCount")
        val _columnIndexOfCachedAt: Int = getColumnIndexOrThrow(_stmt, "cachedAt")
        val _result: MutableList<ChannelVideo> = mutableListOf()
        while (_stmt.step()) {
          val _item: ChannelVideo
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpVideoUrl: String
          _tmpVideoUrl = _stmt.getText(_columnIndexOfVideoUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpDurationSeconds: Long
          _tmpDurationSeconds = _stmt.getLong(_columnIndexOfDurationSeconds)
          val _tmpPublishedAtEpochMs: Long
          _tmpPublishedAtEpochMs = _stmt.getLong(_columnIndexOfPublishedAtEpochMs)
          val _tmpUploadDateText: String?
          if (_stmt.isNull(_columnIndexOfUploadDateText)) {
            _tmpUploadDateText = null
          } else {
            _tmpUploadDateText = _stmt.getText(_columnIndexOfUploadDateText)
          }
          val _tmpViewCount: Long
          _tmpViewCount = _stmt.getLong(_columnIndexOfViewCount)
          val _tmpCachedAt: Long
          _tmpCachedAt = _stmt.getLong(_columnIndexOfCachedAt)
          _item = ChannelVideo(_tmpChannelKey,_tmpVideoId,_tmpVideoUrl,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpPublishedAtEpochMs,_tmpUploadDateText,_tmpViewCount,_tmpCachedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getVideoMetadata(videoId: String): VideoMetadata? {
    val _sql: String = "SELECT * FROM video_metadata WHERE videoId = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, videoId)
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfFetchedAt: Int = getColumnIndexOrThrow(_stmt, "fetchedAt")
        val _result: VideoMetadata?
        if (_stmt.step()) {
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpFetchedAt: Long
          _tmpFetchedAt = _stmt.getLong(_columnIndexOfFetchedAt)
          _result = VideoMetadata(_tmpVideoId,_tmpTitle,_tmpFetchedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeFavoriteCount(videoId: String, profileId: String): Flow<Int> {
    val _sql: String = """
        |
        |        SELECT COUNT(*) FROM favorite_videos
        |        WHERE videoId = ? AND profileId = ?
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("favorite_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, videoId)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeFavorites(profileId: String): Flow<List<FavoriteVideo>> {
    val _sql: String = """
        |
        |        SELECT * FROM favorite_videos
        |        WHERE profileId = ?
        |        ORDER BY savedAt DESC
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("favorite_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfSavedAt: Int = getColumnIndexOrThrow(_stmt, "savedAt")
        val _result: MutableList<FavoriteVideo> = mutableListOf()
        while (_stmt.step()) {
          val _item: FavoriteVideo
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpDurationSeconds: Long
          _tmpDurationSeconds = _stmt.getLong(_columnIndexOfDurationSeconds)
          val _tmpSavedAt: Long
          _tmpSavedAt = _stmt.getLong(_columnIndexOfSavedAt)
          _item = FavoriteVideo(_tmpVideoId,_tmpProfileId,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpSavedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeFavoritePlaylistCount(playlistUrl: String, profileId: String): Flow<Int> {
    val _sql: String = """
        |
        |        SELECT COUNT(*) FROM favorite_playlists
        |        WHERE playlistUrl = ? AND profileId = ?
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("favorite_playlists")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, playlistUrl)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeFavoritePlaylists(profileId: String): Flow<List<FavoritePlaylist>> {
    val _sql: String = """
        |
        |        SELECT * FROM favorite_playlists
        |        WHERE profileId = ?
        |        ORDER BY savedAt DESC
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("favorite_playlists")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfPlaylistUrl: Int = getColumnIndexOrThrow(_stmt, "playlistUrl")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfVideoCount: Int = getColumnIndexOrThrow(_stmt, "videoCount")
        val _columnIndexOfSavedAt: Int = getColumnIndexOrThrow(_stmt, "savedAt")
        val _result: MutableList<FavoritePlaylist> = mutableListOf()
        while (_stmt.step()) {
          val _item: FavoritePlaylist
          val _tmpPlaylistUrl: String
          _tmpPlaylistUrl = _stmt.getText(_columnIndexOfPlaylistUrl)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpVideoCount: Long
          _tmpVideoCount = _stmt.getLong(_columnIndexOfVideoCount)
          val _tmpSavedAt: Long
          _tmpSavedAt = _stmt.getLong(_columnIndexOfSavedAt)
          _item = FavoritePlaylist(_tmpPlaylistUrl,_tmpProfileId,_tmpName,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpVideoCount,_tmpSavedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getSyncState(channelKey: String): ChannelSyncState? {
    val _sql: String = "SELECT * FROM channel_sync_state WHERE channelKey = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfAvatarUrl: Int = getColumnIndexOrThrow(_stmt, "avatarUrl")
        val _columnIndexOfLastFetchedAt: Int = getColumnIndexOrThrow(_stmt, "lastFetchedAt")
        val _columnIndexOfNextAttemptAt: Int = getColumnIndexOrThrow(_stmt, "nextAttemptAt")
        val _columnIndexOfConsecutiveFailures: Int = getColumnIndexOrThrow(_stmt, "consecutiveFailures")
        val _columnIndexOfLastError: Int = getColumnIndexOrThrow(_stmt, "lastError")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: ChannelSyncState?
        if (_stmt.step()) {
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpAvatarUrl: String
          _tmpAvatarUrl = _stmt.getText(_columnIndexOfAvatarUrl)
          val _tmpLastFetchedAt: Long
          _tmpLastFetchedAt = _stmt.getLong(_columnIndexOfLastFetchedAt)
          val _tmpNextAttemptAt: Long
          _tmpNextAttemptAt = _stmt.getLong(_columnIndexOfNextAttemptAt)
          val _tmpConsecutiveFailures: Int
          _tmpConsecutiveFailures = _stmt.getLong(_columnIndexOfConsecutiveFailures).toInt()
          val _tmpLastError: String?
          if (_stmt.isNull(_columnIndexOfLastError)) {
            _tmpLastError = null
          } else {
            _tmpLastError = _stmt.getText(_columnIndexOfLastError)
          }
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          _result = ChannelSyncState(_tmpChannelKey,_tmpChannelUrl,_tmpChannelName,_tmpAvatarUrl,_tmpLastFetchedAt,_tmpNextAttemptAt,_tmpConsecutiveFailures,_tmpLastError,_tmpUpdatedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun trimToLimit(channelKey: String, limit: Int) {
    val _sql: String = """
        |
        |        DELETE FROM channel_videos
        |        WHERE channelKey = ?
        |        AND videoId NOT IN (
        |            SELECT videoId FROM channel_videos
        |            WHERE channelKey = ?
        |            ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        |            LIMIT ?
        |        )
        |        
        """.trimMargin()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        _argIndex = 2
        _stmt.bindText(_argIndex, channelKey)
        _argIndex = 3
        _stmt.bindLong(_argIndex, limit.toLong())
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteVideosForChannel(channelKey: String) {
    val _sql: String = "DELETE FROM channel_videos WHERE channelKey = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAllVideos() {
    val _sql: String = "DELETE FROM channel_videos"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAllSyncState() {
    val _sql: String = "DELETE FROM channel_sync_state"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteExpiredVideoMetadata(cutoff: Long) {
    val _sql: String = "DELETE FROM video_metadata WHERE fetchedAt < ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, cutoff)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteFavorite(videoId: String, profileId: String) {
    val _sql: String = "DELETE FROM favorite_videos WHERE videoId = ? AND profileId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, videoId)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteFavoritePlaylist(playlistUrl: String, profileId: String) {
    val _sql: String = """
        |
        |        DELETE FROM favorite_playlists
        |        WHERE playlistUrl = ? AND profileId = ?
        |        
        """.trimMargin()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, playlistUrl)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
