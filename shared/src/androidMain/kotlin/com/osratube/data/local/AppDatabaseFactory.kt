package com.osratube.data.local

import android.content.Context
import androidx.room.Room

private var INSTANCE: AppDatabase? = null

fun AppDatabase.Companion.getDatabase(context: Context): AppDatabase {
    return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder<AppDatabase>(
            context = context.applicationContext,
            name = "osratube_database",
            factory = { AppDatabaseConstructor.initialize() }
        )
            .addMigrations(*AppDatabase.MIGRATIONS)
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()
            .also { INSTANCE = it }
    }
}
