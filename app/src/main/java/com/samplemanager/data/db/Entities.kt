package com.samplemanager.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.samplemanager.model.Sample
import com.samplemanager.model.SampleType

@Entity(tableName = "samples")
data class SampleEntity(
    @PrimaryKey val path: String,
    val name: String,
    val tags: List<String>,
    val bpm: Int?,
    val key: String?,
    val duration: Double,
    val sampleRate: Int,
    val bitDepth: Int,
    val channels: Int,
    val fileSize: Long,
    val format: String,
    val sampleType: String,
    val category: String,
    val favorite: Boolean,
    val dateAdded: Long,
    val folder: String,
    val lastModified: Long
)

fun SampleEntity.toModel(): Sample = Sample(
    path = path, name = name, tags = tags,
    bpm = bpm, key = key, duration = duration,
    sampleRate = sampleRate, bitDepth = bitDepth, channels = channels,
    fileSize = fileSize, format = format,
    sampleType = when (sampleType) {
        "loop" -> SampleType.LOOP
        "one-shot" -> SampleType.ONE_SHOT
        else -> SampleType.UNKNOWN
    },
    category = category, favorite = favorite,
    dateAdded = dateAdded, folder = folder
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val path: String,
    val uri: String,
    val displayName: String,
    val dateAdded: Long
)

@Entity(tableName = "sets")
data class SampleSetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: String?
)

@Entity(tableName = "set_entries", primaryKeys = ["setId", "samplePath"])
data class SetEntryEntity(
    val setId: String,
    val samplePath: String
)
