package com.osratube.`data`.local

import androidx.room.RoomDatabaseConstructor

public actual object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
  actual override fun initialize(): AppDatabase = com.osratube.`data`.local.AppDatabase_Impl()
}
