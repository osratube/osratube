package com.osratube.`data`.local

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.osratube.`data`.entity.WatchHistory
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
public class WatchHistoryDao_Impl(
  __db: RoomDatabase,
) : WatchHistoryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfWatchHistory: EntityInsertAdapter<WatchHistory>
  init {
    this.__db = __db
    this.__insertAdapterOfWatchHistory = object : EntityInsertAdapter<WatchHistory>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `watch_history` (`videoId`,`profileId`,`title`,`channelName`,`channelUrl`,`thumbnailUrl`,`durationSeconds`,`lastPositionMs`,`lastWatchedAt`) VALUES (?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: WatchHistory) {
        statement.bindText(1, entity.videoId)
        statement.bindText(2, entity.profileId)
        statement.bindText(3, entity.title)
        statement.bindText(4, entity.channelName)
        statement.bindText(5, entity.channelUrl)
        statement.bindText(6, entity.thumbnailUrl)
        statement.bindLong(7, entity.durationSeconds)
        statement.bindLong(8, entity.lastPositionMs)
        statement.bindLong(9, entity.lastWatchedAt)
      }
    }
  }

  public override suspend fun upsert(history: WatchHistory): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfWatchHistory.insert(_connection, history)
  }

  public override fun observeRecent(profileId: String, limit: Int): Flow<List<WatchHistory>> {
    val _sql: String = "SELECT * FROM watch_history WHERE profileId = ? ORDER BY lastWatchedAt DESC LIMIT ?"
    return createFlow(__db, false, arrayOf("watch_history")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfLastPositionMs: Int = getColumnIndexOrThrow(_stmt, "lastPositionMs")
        val _columnIndexOfLastWatchedAt: Int = getColumnIndexOrThrow(_stmt, "lastWatchedAt")
        val _result: MutableList<WatchHistory> = mutableListOf()
        while (_stmt.step()) {
          val _item: WatchHistory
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
          val _tmpLastPositionMs: Long
          _tmpLastPositionMs = _stmt.getLong(_columnIndexOfLastPositionMs)
          val _tmpLastWatchedAt: Long
          _tmpLastWatchedAt = _stmt.getLong(_columnIndexOfLastWatchedAt)
          _item = WatchHistory(_tmpVideoId,_tmpProfileId,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpLastPositionMs,_tmpLastWatchedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRecentSince(since: Long, limit: Int): Flow<List<WatchHistory>> {
    val _sql: String = "SELECT * FROM watch_history WHERE lastWatchedAt >= ? ORDER BY lastWatchedAt DESC LIMIT ?"
    return createFlow(__db, false, arrayOf("watch_history")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, since)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfLastPositionMs: Int = getColumnIndexOrThrow(_stmt, "lastPositionMs")
        val _columnIndexOfLastWatchedAt: Int = getColumnIndexOrThrow(_stmt, "lastWatchedAt")
        val _result: MutableList<WatchHistory> = mutableListOf()
        while (_stmt.step()) {
          val _item: WatchHistory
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
          val _tmpLastPositionMs: Long
          _tmpLastPositionMs = _stmt.getLong(_columnIndexOfLastPositionMs)
          val _tmpLastWatchedAt: Long
          _tmpLastWatchedAt = _stmt.getLong(_columnIndexOfLastWatchedAt)
          _item = WatchHistory(_tmpVideoId,_tmpProfileId,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpLastPositionMs,_tmpLastWatchedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getEntry(profileId: String, videoId: String): WatchHistory? {
    val _sql: String = "SELECT * FROM watch_history WHERE profileId = ? AND videoId = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, videoId)
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfDurationSeconds: Int = getColumnIndexOrThrow(_stmt, "durationSeconds")
        val _columnIndexOfLastPositionMs: Int = getColumnIndexOrThrow(_stmt, "lastPositionMs")
        val _columnIndexOfLastWatchedAt: Int = getColumnIndexOrThrow(_stmt, "lastWatchedAt")
        val _result: WatchHistory?
        if (_stmt.step()) {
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
          val _tmpLastPositionMs: Long
          _tmpLastPositionMs = _stmt.getLong(_columnIndexOfLastPositionMs)
          val _tmpLastWatchedAt: Long
          _tmpLastWatchedAt = _stmt.getLong(_columnIndexOfLastWatchedAt)
          _result = WatchHistory(_tmpVideoId,_tmpProfileId,_tmpTitle,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpDurationSeconds,_tmpLastPositionMs,_tmpLastWatchedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteForProfile(profileId: String) {
    val _sql: String = "DELETE FROM watch_history WHERE profileId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteOlderThan(before: Long) {
    val _sql: String = "DELETE FROM watch_history WHERE lastWatchedAt < ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, before)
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
