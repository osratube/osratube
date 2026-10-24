package com.osratube.data.local

import androidx.room.TypeConverter
import com.osratube.data.entity.ChildGender

class ChildGenderConverter {
    @TypeConverter
    fun fromGender(gender: ChildGender): String = gender.name

    @TypeConverter
    fun toGender(value: String): ChildGender {
        return ChildGender.entries.firstOrNull { it.name == value } ?: ChildGender.BOY
    }
}
