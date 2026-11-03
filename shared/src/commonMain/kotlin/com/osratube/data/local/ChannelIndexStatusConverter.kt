package com.osratube.data.local

import androidx.room.TypeConverter
import com.osratube.core.model.ChannelIndexStatus

class ChannelIndexStatusConverter {

    @TypeConverter
    fun fromStatus(status: ChannelIndexStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): ChannelIndexStatus {
        return ChannelIndexStatus.entries.firstOrNull { it.name == value }
            ?: ChannelIndexStatus.PENDING
    }
}
