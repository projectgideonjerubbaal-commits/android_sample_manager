package com.samplemanager.model

/**
 * Represents a single audio sample in the library.
 * Mirrors the Electron app's Sample interface.
 */
data class Sample(
    val path: String,          // content Uri string
    val name: String,
    val tags: List<String>,
    val bpm: Int? = null,
    val key: String? = null,
    val duration: Double = 0.0,
    val sampleRate: Int = 44100,
    val bitDepth: Int = 16,
    val channels: Int = 2,
    val fileSize: Long = 0,
    val format: String = "WAV",
    val sampleType: SampleType = SampleType.UNKNOWN,
    val category: String = "Other",
    val favorite: Boolean = false,
    val dateAdded: Long = 0,
    // denormalized folder for fast filtering (parent content Uri directory)
    val folder: String = "",
    // placeholders for waveform peaks (computed lazily and cached by the player)
    val peakVersion: Int = 0
)

enum class SampleType(val desc: String) {
    LOOP("loop"),
    ONE_SHOT("one-shot"),
    UNKNOWN("unknown")
}

data class SampleSet(
    val id: String,
    val name: String,
    val sampleIds: List<String>,
    val color: String? = null
)

enum class SmartView {
    ALL, FAVORITES, LOOPS, ONE_SHOTS, RECENT
}

enum class SortOption {
    NAME, SIZE, DURATION, BPM, KEY, CREATED_AT
}

enum class SortDirection { ASC, DESC }

data class BpmRange(val min: Int = 0, val max: Int = 300)
