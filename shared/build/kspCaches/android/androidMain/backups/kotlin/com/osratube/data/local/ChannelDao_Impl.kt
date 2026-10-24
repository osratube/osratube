package com.osratube.`data`.local

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.osratube.`data`.entity.AllowedChannel
import com.osratube.`data`.entity.BlockedVideo
import com.osratube.`data`.entity.ChildGender
import com.osratube.`data`.entity.ChildProfile
import javax.`annotation`.processing.Generated
import kotlin.Boolean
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
public class ChannelDao_Impl(
  __db: RoomDatabase,
) : ChannelDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfChildProfile: EntityInsertAdapter<ChildProfile>

  private val __childGenderConverter: ChildGenderConverter = ChildGenderConverter()

  private val __insertAdapterOfAllowedChannel: EntityInsertAdapter<AllowedChannel>

  private val __insertAdapterOfBlockedVideo: EntityInsertAdapter<BlockedVideo>

  private val __deleteAdapterOfChildProfile: EntityDeleteOrUpdateAdapter<ChildProfile>

  private val __deleteAdapterOfAllowedChannel: EntityDeleteOrUpdateAdapter<AllowedChannel>

  private val __deleteAdapterOfBlockedVideo: EntityDeleteOrUpdateAdapter<BlockedVideo>
  init {
    this.__db = __db
    this.__insertAdapterOfChildProfile = object : EntityInsertAdapter<ChildProfile>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `child_profiles` (`id`,`name`,`gender`,`avatarPath`,`dailyLimitMinutes`,`timeLimitEnabled`,`searchEnabled`,`passwordEnabled`,`pinHash`,`pinSalt`,`showOriginalTitles`,`castEnabled`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ChildProfile) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.name)
        val _tmp: String = __childGenderConverter.fromGender(entity.gender)
        statement.bindText(3, _tmp)
        val _tmpAvatarPath: String? = entity.avatarPath
        if (_tmpAvatarPath == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmpAvatarPath)
        }
        statement.bindLong(5, entity.dailyLimitMinutes.toLong())
        val _tmp_1: Int = if (entity.timeLimitEnabled) 1 else 0
        statement.bindLong(6, _tmp_1.toLong())
        val _tmp_2: Int = if (entity.searchEnabled) 1 else 0
        statement.bindLong(7, _tmp_2.toLong())
        val _tmp_3: Int = if (entity.passwordEnabled) 1 else 0
        statement.bindLong(8, _tmp_3.toLong())
        val _tmpPinHash: String? = entity.pinHash
        if (_tmpPinHash == null) {
          statement.bindNull(9)
        } else {
          statement.bindText(9, _tmpPinHash)
        }
        val _tmpPinSalt: String? = entity.pinSalt
        if (_tmpPinSalt == null) {
          statement.bindNull(10)
        } else {
          statement.bindText(10, _tmpPinSalt)
        }
        val _tmp_4: Int = if (entity.showOriginalTitles) 1 else 0
        statement.bindLong(11, _tmp_4.toLong())
        val _tmp_5: Int = if (entity.castEnabled) 1 else 0
        statement.bindLong(12, _tmp_5.toLong())
      }
    }
    this.__insertAdapterOfAllowedChannel = object : EntityInsertAdapter<AllowedChannel>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `allowed_channels` (`id`,`profileId`,`channelId`,`channelName`,`channelUrl`,`thumbnailUrl`,`videoCount`,`channelKey`) VALUES (nullif(?, 0),?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: AllowedChannel) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.profileId)
        statement.bindText(3, entity.channelId)
        statement.bindText(4, entity.channelName)
        statement.bindText(5, entity.channelUrl)
        statement.bindText(6, entity.thumbnailUrl)
        statement.bindLong(7, entity.videoCount)
        statement.bindText(8, entity.channelKey)
      }
    }
    this.__insertAdapterOfBlockedVideo = object : EntityInsertAdapter<BlockedVideo>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `blocked_videos` (`id`,`profileId`,`videoId`,`videoTitle`,`channelName`) VALUES (nullif(?, 0),?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: BlockedVideo) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.profileId)
        statement.bindText(3, entity.videoId)
        statement.bindText(4, entity.videoTitle)
        statement.bindText(5, entity.channelName)
      }
    }
    this.__deleteAdapterOfChildProfile = object : EntityDeleteOrUpdateAdapter<ChildProfile>() {
      protected override fun createQuery(): String = "DELETE FROM `child_profiles` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ChildProfile) {
        statement.bindText(1, entity.id)
      }
    }
    this.__deleteAdapterOfAllowedChannel = object : EntityDeleteOrUpdateAdapter<AllowedChannel>() {
      protected override fun createQuery(): String = "DELETE FROM `allowed_channels` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: AllowedChannel) {
        statement.bindLong(1, entity.id)
      }
    }
    this.__deleteAdapterOfBlockedVideo = object : EntityDeleteOrUpdateAdapter<BlockedVideo>() {
      protected override fun createQuery(): String = "DELETE FROM `blocked_videos` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: BlockedVideo) {
        statement.bindLong(1, entity.id)
      }
    }
  }

  public override suspend fun insertProfile(profile: ChildProfile): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfChildProfile.insert(_connection, profile)
  }

  public override suspend fun insertChannel(channel: AllowedChannel): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfAllowedChannel.insert(_connection, channel)
  }

  public override suspend fun blockVideo(video: BlockedVideo): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfBlockedVideo.insert(_connection, video)
  }

  public override suspend fun deleteProfile(profile: ChildProfile): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfChildProfile.handle(_connection, profile)
  }

  public override suspend fun deleteChannel(channel: AllowedChannel): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfAllowedChannel.handle(_connection, channel)
  }

  public override suspend fun unblockVideo(video: BlockedVideo): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfBlockedVideo.handle(_connection, video)
  }

  public override fun getAllProfiles(): Flow<List<ChildProfile>> {
    val _sql: String = "SELECT * FROM child_profiles ORDER BY name ASC"
    return createFlow(__db, false, arrayOf("child_profiles")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfAvatarPath: Int = getColumnIndexOrThrow(_stmt, "avatarPath")
        val _columnIndexOfDailyLimitMinutes: Int = getColumnIndexOrThrow(_stmt, "dailyLimitMinutes")
        val _columnIndexOfTimeLimitEnabled: Int = getColumnIndexOrThrow(_stmt, "timeLimitEnabled")
        val _columnIndexOfSearchEnabled: Int = getColumnIndexOrThrow(_stmt, "searchEnabled")
        val _columnIndexOfPasswordEnabled: Int = getColumnIndexOrThrow(_stmt, "passwordEnabled")
        val _columnIndexOfPinHash: Int = getColumnIndexOrThrow(_stmt, "pinHash")
        val _columnIndexOfPinSalt: Int = getColumnIndexOrThrow(_stmt, "pinSalt")
        val _columnIndexOfShowOriginalTitles: Int = getColumnIndexOrThrow(_stmt, "showOriginalTitles")
        val _columnIndexOfCastEnabled: Int = getColumnIndexOrThrow(_stmt, "castEnabled")
        val _result: MutableList<ChildProfile> = mutableListOf()
        while (_stmt.step()) {
          val _item: ChildProfile
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpGender: ChildGender
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfGender)
          _tmpGender = __childGenderConverter.toGender(_tmp)
          val _tmpAvatarPath: String?
          if (_stmt.isNull(_columnIndexOfAvatarPath)) {
            _tmpAvatarPath = null
          } else {
            _tmpAvatarPath = _stmt.getText(_columnIndexOfAvatarPath)
          }
          val _tmpDailyLimitMinutes: Int
          _tmpDailyLimitMinutes = _stmt.getLong(_columnIndexOfDailyLimitMinutes).toInt()
          val _tmpTimeLimitEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfTimeLimitEnabled).toInt()
          _tmpTimeLimitEnabled = _tmp_1 != 0
          val _tmpSearchEnabled: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSearchEnabled).toInt()
          _tmpSearchEnabled = _tmp_2 != 0
          val _tmpPasswordEnabled: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfPasswordEnabled).toInt()
          _tmpPasswordEnabled = _tmp_3 != 0
          val _tmpPinHash: String?
          if (_stmt.isNull(_columnIndexOfPinHash)) {
            _tmpPinHash = null
          } else {
            _tmpPinHash = _stmt.getText(_columnIndexOfPinHash)
          }
          val _tmpPinSalt: String?
          if (_stmt.isNull(_columnIndexOfPinSalt)) {
            _tmpPinSalt = null
          } else {
            _tmpPinSalt = _stmt.getText(_columnIndexOfPinSalt)
          }
          val _tmpShowOriginalTitles: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfShowOriginalTitles).toInt()
          _tmpShowOriginalTitles = _tmp_4 != 0
          val _tmpCastEnabled: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfCastEnabled).toInt()
          _tmpCastEnabled = _tmp_5 != 0
          _item = ChildProfile(_tmpId,_tmpName,_tmpGender,_tmpAvatarPath,_tmpDailyLimitMinutes,_tmpTimeLimitEnabled,_tmpSearchEnabled,_tmpPasswordEnabled,_tmpPinHash,_tmpPinSalt,_tmpShowOriginalTitles,_tmpCastEnabled)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getProfileById(profileId: String): Flow<ChildProfile?> {
    val _sql: String = "SELECT * FROM child_profiles WHERE id = ? LIMIT 1"
    return createFlow(__db, false, arrayOf("child_profiles")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfAvatarPath: Int = getColumnIndexOrThrow(_stmt, "avatarPath")
        val _columnIndexOfDailyLimitMinutes: Int = getColumnIndexOrThrow(_stmt, "dailyLimitMinutes")
        val _columnIndexOfTimeLimitEnabled: Int = getColumnIndexOrThrow(_stmt, "timeLimitEnabled")
        val _columnIndexOfSearchEnabled: Int = getColumnIndexOrThrow(_stmt, "searchEnabled")
        val _columnIndexOfPasswordEnabled: Int = getColumnIndexOrThrow(_stmt, "passwordEnabled")
        val _columnIndexOfPinHash: Int = getColumnIndexOrThrow(_stmt, "pinHash")
        val _columnIndexOfPinSalt: Int = getColumnIndexOrThrow(_stmt, "pinSalt")
        val _columnIndexOfShowOriginalTitles: Int = getColumnIndexOrThrow(_stmt, "showOriginalTitles")
        val _columnIndexOfCastEnabled: Int = getColumnIndexOrThrow(_stmt, "castEnabled")
        val _result: ChildProfile?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpGender: ChildGender
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfGender)
          _tmpGender = __childGenderConverter.toGender(_tmp)
          val _tmpAvatarPath: String?
          if (_stmt.isNull(_columnIndexOfAvatarPath)) {
            _tmpAvatarPath = null
          } else {
            _tmpAvatarPath = _stmt.getText(_columnIndexOfAvatarPath)
          }
          val _tmpDailyLimitMinutes: Int
          _tmpDailyLimitMinutes = _stmt.getLong(_columnIndexOfDailyLimitMinutes).toInt()
          val _tmpTimeLimitEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfTimeLimitEnabled).toInt()
          _tmpTimeLimitEnabled = _tmp_1 != 0
          val _tmpSearchEnabled: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSearchEnabled).toInt()
          _tmpSearchEnabled = _tmp_2 != 0
          val _tmpPasswordEnabled: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfPasswordEnabled).toInt()
          _tmpPasswordEnabled = _tmp_3 != 0
          val _tmpPinHash: String?
          if (_stmt.isNull(_columnIndexOfPinHash)) {
            _tmpPinHash = null
          } else {
            _tmpPinHash = _stmt.getText(_columnIndexOfPinHash)
          }
          val _tmpPinSalt: String?
          if (_stmt.isNull(_columnIndexOfPinSalt)) {
            _tmpPinSalt = null
          } else {
            _tmpPinSalt = _stmt.getText(_columnIndexOfPinSalt)
          }
          val _tmpShowOriginalTitles: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfShowOriginalTitles).toInt()
          _tmpShowOriginalTitles = _tmp_4 != 0
          val _tmpCastEnabled: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfCastEnabled).toInt()
          _tmpCastEnabled = _tmp_5 != 0
          _result = ChildProfile(_tmpId,_tmpName,_tmpGender,_tmpAvatarPath,_tmpDailyLimitMinutes,_tmpTimeLimitEnabled,_tmpSearchEnabled,_tmpPasswordEnabled,_tmpPinHash,_tmpPinSalt,_tmpShowOriginalTitles,_tmpCastEnabled)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getProfilesCount(): Int {
    val _sql: String = "SELECT COUNT(*) FROM child_profiles"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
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

  public override fun getChannelsForProfile(profileId: String): Flow<List<AllowedChannel>> {
    val _sql: String = "SELECT * FROM allowed_channels WHERE profileId = ? ORDER BY id ASC"
    return createFlow(__db, false, arrayOf("allowed_channels")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channelId")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfVideoCount: Int = getColumnIndexOrThrow(_stmt, "videoCount")
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _result: MutableList<AllowedChannel> = mutableListOf()
        while (_stmt.step()) {
          val _item: AllowedChannel
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpVideoCount: Long
          _tmpVideoCount = _stmt.getLong(_columnIndexOfVideoCount)
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          _item = AllowedChannel(_tmpId,_tmpProfileId,_tmpChannelId,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpVideoCount,_tmpChannelKey)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun isChannelAllowed(
    profileId: String,
    channelUrl: String,
    channelName: String,
  ): Int {
    val _sql: String = """
        |
        |        SELECT COUNT(*) FROM allowed_channels 
        |        WHERE profileId = ? 
        |        AND (channelUrl = ? OR channelName = ?)
        |    
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, channelUrl)
        _argIndex = 3
        _stmt.bindText(_argIndex, channelName)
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

  public override suspend fun isChannelAllowedByUrlOrKey(
    profileId: String,
    channelUrl: String,
    channelKey: String,
  ): Int {
    val _sql: String = """
        |
        |        SELECT COUNT(*) FROM allowed_channels
        |        WHERE profileId = ?
        |        AND (channelUrl = ? OR (channelKey != '' AND channelKey = ?))
        |    
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, channelUrl)
        _argIndex = 3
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

  public override suspend fun findAllowedChannel(
    profileId: String,
    channelUrl: String,
    channelKey: String,
  ): AllowedChannel? {
    val _sql: String = """
        |
        |        SELECT * FROM allowed_channels
        |        WHERE profileId = ?
        |        AND (channelUrl = ? OR (channelKey != '' AND channelKey = ?))
        |        LIMIT 1
        |    
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, channelUrl)
        _argIndex = 3
        _stmt.bindText(_argIndex, channelKey)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channelId")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfVideoCount: Int = getColumnIndexOrThrow(_stmt, "videoCount")
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _result: AllowedChannel?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpVideoCount: Long
          _tmpVideoCount = _stmt.getLong(_columnIndexOfVideoCount)
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          _result = AllowedChannel(_tmpId,_tmpProfileId,_tmpChannelId,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpVideoCount,_tmpChannelKey)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getChannelsNeedingKeyBackfill(profileId: String): List<AllowedChannel> {
    val _sql: String = """
        |
        |        SELECT * FROM allowed_channels
        |        WHERE profileId = ?
        |        AND (channelKey = '' OR channelKey = channelUrl)
        |    
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channelId")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfChannelUrl: Int = getColumnIndexOrThrow(_stmt, "channelUrl")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfVideoCount: Int = getColumnIndexOrThrow(_stmt, "videoCount")
        val _columnIndexOfChannelKey: Int = getColumnIndexOrThrow(_stmt, "channelKey")
        val _result: MutableList<AllowedChannel> = mutableListOf()
        while (_stmt.step()) {
          val _item: AllowedChannel
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpChannelUrl: String
          _tmpChannelUrl = _stmt.getText(_columnIndexOfChannelUrl)
          val _tmpThumbnailUrl: String
          _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          val _tmpVideoCount: Long
          _tmpVideoCount = _stmt.getLong(_columnIndexOfVideoCount)
          val _tmpChannelKey: String
          _tmpChannelKey = _stmt.getText(_columnIndexOfChannelKey)
          _item = AllowedChannel(_tmpId,_tmpProfileId,_tmpChannelId,_tmpChannelName,_tmpChannelUrl,_tmpThumbnailUrl,_tmpVideoCount,_tmpChannelKey)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getFeedChannelRows(profileId: String): List<ChannelFeedRow> {
    val _sql: String = """
        |
        |        SELECT
        |            ac.channelKey AS channelKey,
        |            ac.channelUrl AS channelUrl,
        |            ac.channelName AS channelName,
        |            ac.thumbnailUrl AS avatarUrl,
        |            COALESCE(css.lastFetchedAt, 0) AS lastFetchedAt,
        |            COALESCE(css.nextAttemptAt, 0) AS nextAttemptAt,
        |            (
        |                SELECT COUNT(*)
        |                FROM channel_videos cv
        |                WHERE cv.channelKey = ac.channelKey
        |            ) AS cachedVideoCount
        |        FROM allowed_channels ac
        |        LEFT JOIN channel_sync_state css ON css.channelKey = ac.channelKey
        |        WHERE ac.profileId = ?
        |        ORDER BY ac.id ASC
        |    
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfChannelKey: Int = 0
        val _columnIndexOfChannelUrl: Int = 1
        val _columnIndexOfChannelName: Int = 2
        val _columnIndexOfAvatarUrl: Int = 3
        val _columnIndexOfLastFetchedAt: Int = 4
        val _columnIndexOfNextAttemptAt: Int = 5
        val _columnIndexOfCachedVideoCount: Int = 6
        val _result: MutableList<ChannelFeedRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: ChannelFeedRow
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
          val _tmpCachedVideoCount: Long
          _tmpCachedVideoCount = _stmt.getLong(_columnIndexOfCachedVideoCount)
          _item = ChannelFeedRow(_tmpChannelKey,_tmpChannelUrl,_tmpChannelName,_tmpAvatarUrl,_tmpLastFetchedAt,_tmpNextAttemptAt,_tmpCachedVideoCount)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getBlockedVideos(profileId: String): Flow<List<BlockedVideo>> {
    val _sql: String = "SELECT * FROM blocked_videos WHERE profileId = ? ORDER BY id DESC"
    return createFlow(__db, false, arrayOf("blocked_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfVideoTitle: Int = getColumnIndexOrThrow(_stmt, "videoTitle")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _result: MutableList<BlockedVideo> = mutableListOf()
        while (_stmt.step()) {
          val _item: BlockedVideo
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpVideoTitle: String
          _tmpVideoTitle = _stmt.getText(_columnIndexOfVideoTitle)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          _item = BlockedVideo(_tmpId,_tmpProfileId,_tmpVideoId,_tmpVideoTitle,_tmpChannelName)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getBlockedVideoIds(profileId: String): Flow<List<String>> {
    val _sql: String = "SELECT videoId FROM blocked_videos WHERE profileId = ?"
    return createFlow(__db, false, arrayOf("blocked_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getAllBlockedVideos(): Flow<List<BlockedVideo>> {
    val _sql: String = "SELECT * FROM blocked_videos ORDER BY id DESC"
    return createFlow(__db, false, arrayOf("blocked_videos")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfProfileId: Int = getColumnIndexOrThrow(_stmt, "profileId")
        val _columnIndexOfVideoId: Int = getColumnIndexOrThrow(_stmt, "videoId")
        val _columnIndexOfVideoTitle: Int = getColumnIndexOrThrow(_stmt, "videoTitle")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _result: MutableList<BlockedVideo> = mutableListOf()
        while (_stmt.step()) {
          val _item: BlockedVideo
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpProfileId: String
          _tmpProfileId = _stmt.getText(_columnIndexOfProfileId)
          val _tmpVideoId: String
          _tmpVideoId = _stmt.getText(_columnIndexOfVideoId)
          val _tmpVideoTitle: String
          _tmpVideoTitle = _stmt.getText(_columnIndexOfVideoTitle)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          _item = BlockedVideo(_tmpId,_tmpProfileId,_tmpVideoId,_tmpVideoTitle,_tmpChannelName)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun isVideoBlocked(profileId: String, videoId: String): Int {
    val _sql: String = "SELECT COUNT(*) FROM blocked_videos WHERE profileId = ? AND videoId = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, videoId)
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

  public override suspend fun updateDailyLimit(profileId: String, limitMinutes: Int) {
    val _sql: String = "UPDATE child_profiles SET dailyLimitMinutes = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limitMinutes.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateTimeLimitEnabled(profileId: String, enabled: Boolean) {
    val _sql: String = "UPDATE child_profiles SET timeLimitEnabled = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (enabled) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateSearchEnabled(profileId: String, enabled: Boolean) {
    val _sql: String = "UPDATE child_profiles SET searchEnabled = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (enabled) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateShowOriginalTitles(profileId: String, enabled: Boolean) {
    val _sql: String = "UPDATE child_profiles SET showOriginalTitles = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (enabled) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateCastEnabled(profileId: String, enabled: Boolean) {
    val _sql: String = "UPDATE child_profiles SET castEnabled = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (enabled) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateGender(profileId: String, gender: ChildGender) {
    val _sql: String = "UPDATE child_profiles SET gender = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __childGenderConverter.fromGender(gender)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateAvatarPath(profileId: String, avatarPath: String?) {
    val _sql: String = "UPDATE child_profiles SET avatarPath = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        if (avatarPath == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindText(_argIndex, avatarPath)
        }
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateProfilePassword(
    profileId: String,
    enabled: Boolean,
    hash: String?,
    salt: String?,
  ) {
    val _sql: String = "UPDATE child_profiles SET passwordEnabled = ?, pinHash = ?, pinSalt = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (enabled) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        if (hash == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindText(_argIndex, hash)
        }
        _argIndex = 3
        if (salt == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindText(_argIndex, salt)
        }
        _argIndex = 4
        _stmt.bindText(_argIndex, profileId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteChannelsForProfile(profileId: String) {
    val _sql: String = "DELETE FROM allowed_channels WHERE profileId = ?"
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

  public override suspend fun backfillChannelKey(
    profileId: String,
    channelUrl: String,
    channelKey: String,
  ) {
    val _sql: String = """
        |
        |        UPDATE allowed_channels
        |        SET channelKey = ?
        |        WHERE profileId = ? AND channelUrl = ? AND channelKey = ''
        |    
        """.trimMargin()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        _argIndex = 2
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 3
        _stmt.bindText(_argIndex, channelUrl)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateChannelKey(id: Long, channelKey: String) {
    val _sql: String = "UPDATE allowed_channels SET channelKey = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelKey)
        _argIndex = 2
        _stmt.bindLong(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun unblockVideoByKey(profileId: String, videoId: String) {
    val _sql: String = "DELETE FROM blocked_videos WHERE profileId = ? AND videoId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, profileId)
        _argIndex = 2
        _stmt.bindText(_argIndex, videoId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteBlockedVideosForProfile(profileId: String) {
    val _sql: String = "DELETE FROM blocked_videos WHERE profileId = ?"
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

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
