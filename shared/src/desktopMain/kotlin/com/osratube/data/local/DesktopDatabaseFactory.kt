package com.osratube.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

fun openDesktopDatabase(path: String): AppDatabase {
    val file = File(path).absoluteFile
    file.parentFile?.mkdirs()
    return Room.databaseBuilder<AppDatabase>(
        name = file.path,
        factory = { AppDatabaseConstructor.initialize() }
    )
        .setDriver(BundledSQLiteDriver())
        .addMigrations(*AppDatabase.MIGRATIONS)
        .fallbackToDestructiveMigration(dropAllTables = false)
        .build()
}

fun openInMemoryDesktopDatabase(): AppDatabase {
    return Room.inMemoryDatabaseBuilder<AppDatabase>(
        factory = { AppDatabaseConstructor.initialize() }
    )
        .setDriver(BundledSQLiteDriver())
        .build()
}
