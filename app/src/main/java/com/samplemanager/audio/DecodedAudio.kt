package com.samplemanager.audio

data class DecodedAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val peak: Float
)
