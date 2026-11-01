package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "child_profiles")
data class ChildProfile(
    @PrimaryKey val id: String,
    val name: String,
    val gender: ChildGender = ChildGender.BOY,
    val avatarPath: String? = null,
    val dailyLimitMinutes: Int = 0,
    val timeLimitEnabled: Boolean = true,
    val searchEnabled: Boolean = true,
    val passwordEnabled: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val showOriginalTitles: Boolean = true,
    val castEnabled: Boolean = false
)
