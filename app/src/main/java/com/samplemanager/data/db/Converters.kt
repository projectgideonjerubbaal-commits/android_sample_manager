package com.samplemanager.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromTags(tags: List<String>): String = tags.joinToString("\u0001")

    @TypeConverter
    fun toTags(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split("\u0001")
}
