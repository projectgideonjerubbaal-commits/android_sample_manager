package com.samplemanager.analysis

import com.samplemanager.model.SampleType
import java.util.Locale

/**
 * Faithful Kotlin port of the Electron app's `electron/taggingUtils.ts`.
 * Detects tags, BPM, key, sample type and category from file names + optional
 * metadata (bpm/key), replicating the exact heuristics of the original.
 */
object Analysis {

    private val COMMON_TAGS: Map<String, String> = mapOf(
        "kick" to "Kick", "bd" to "Kick", "snare" to "Snare", "snr" to "Snare", "sd" to "Snare",
        "clap" to "Clap", "cp" to "Clap", "hihat" to "HiHat", "hat" to "HiHat", "hh" to "HiHat",
        "closed" to "ClosedHat", "open" to "OpenHat", "oh" to "OpenHat", "ch" to "ClosedHat",
        "cymbal" to "Cymbal", "crash" to "Crash", "ride" to "Ride", "tom" to "Tom", "tm" to "Tom",
        "perc" to "Percussion", "percussion" to "Percussion", "shaker" to "Shaker", "rim" to "Rim",
        "snap" to "Snap", "conga" to "Conga", "bongo" to "Bongo", "tambourine" to "Tambourine",
        "cowbell" to "Cowbell", "bass" to "Bass", "bs" to "Bass", "sub" to "SubBass", "808" to "808",
        "reese" to "ReeseBass", "synth" to "Synth", "syn" to "Synth", "lead" to "Lead", "ld" to "Lead",
        "pad" to "Pad", "keys" to "Keys", "piano" to "Piano", "organ" to "Organ", "epiano" to "Keys",
        "rhodes" to "Keys", "guitar" to "Guitar", "gtr" to "Guitar", "acoustic" to "Acoustic",
        "electric" to "Electric", "string" to "Strings", "strings" to "Strings", "violin" to "Strings",
        "cello" to "Strings", "brass" to "Brass", "horn" to "Brass", "trumpet" to "Brass",
        "sax" to "Brass", "flute" to "Woodwind", "vocal" to "Vocal", "vox" to "Vocal",
        "acapella" to "Vocal", "fx" to "FX", "effect" to "FX", "sfx" to "FX", "riser" to "Riser",
        "sweep" to "Sweep", "uplifter" to "Uplifter", "downlifter" to "Downlifter",
        "impact" to "Impact", "drop" to "Impact", "hit" to "Hit", "stab" to "Stab",
        "loop" to "Loop", "one" to "OneShot", "oneshot" to "OneShot", "shot" to "OneShot",
        "atmosphere" to "Atmosphere", "drone" to "Drone", "texture" to "Texture", "foley" to "Foley",
        "ambience" to "Ambience", "ambient" to "Ambience", "noise" to "Noise",
        "sweepup" to "Uplifter", "beat" to "Loop", "drum" to "Drums", "drums" to "Drums",
        "top" to "TopLoop", "toploop" to "TopLoop", "fill" to "Fill", "groove" to "Groove",
        "riff" to "Riff", "arp" to "Arp", "chord" to "Chord", "melody" to "Melody", "midi" to "MIDI"
    )

    private val STOP_WORDS = setOf(
        "audio", "bounce", "export", "track", "render", "mix", "master", "final", "demo",
        "copy", "new", "old", "v1", "v2", "v3", "v4", "01", "02", "03", "04",
        "wav", "mp3", "flac", "aif", "aiff"
    )

    // Camelot wheel to standard key mapping
    private val CAMELOT_TO_KEY: Map<String, String> = mapOf(
        "1A" to "Ab Min", "1B" to "B Maj",
        "2A" to "Eb Min", "2B" to "F# Maj",
        "3A" to "Bb Min", "3B" to "Db Maj",
        "4A" to "F Min", "4B" to "Ab Maj",
        "5A" to "C Min", "5B" to "Eb Maj",
        "6A" to "G Min", "6B" to "Bb Maj",
        "7A" to "D Min", "7B" to "F Maj",
        "8A" to "A Min", "8B" to "C Maj",
        "9A" to "E Min", "9B" to "G Maj",
        "10A" to "B Min", "10B" to "D Maj",
        "11A" to "F# Min", "11B" to "A Maj",
        "12A" to "Db Min", "12B" to "E Maj"
    )

    private fun fileNameWithoutExt(filePath: String): String {
        val base = filePath.substringAfterLast('/')
        return base.substringBeforeLast('.').ifEmpty { base }
    }

    private fun parentName(filePath: String): String {
        val trimmed = filePath.trimEnd('/')
        return trimmed.substringBeforeLast('/', "").substringAfterLast('/')
    }

    fun inferTagsFromName(filePath: String): List<String> {
        val filename = fileNameWithoutExt(filePath)
        val parentDir = parentName(filePath)
        val sourceString = "$parentDir $filename"
        val tokens = sourceString.split(Regex("[\\s_\\-\\.]+"))
        val tags = mutableSetOf<String>()

        for (token in tokens) {
            val subTokens = token.replace(Regex("([A-Z][a-z])"), " $1").trim().split(' ')
            for (subToken in subTokens) {
                val normalized = subToken.lowercase(Locale.ROOT)
                if (normalized.length < 2) continue
                if (normalized.toDoubleOrNull() != null) continue
                if (STOP_WORDS.contains(normalized)) continue
                COMMON_TAGS[normalized]?.let { tags.add(it) }
            }
        }
        return tags.sorted()
    }

    fun detectBpm(filePath: String, metadataBpm: Int? = null): Int? {
        if (metadataBpm != null && metadataBpm in 40..300) return metadataBpm

        val text = parentName(filePath) + " " + fileNameWithoutExt(filePath)

        // Pattern 1: explicit bpm/tempo keyword
        val explicit = Regex("""(?:bpm|tempo)[_\s\-]?(\d{2,3}(?:\.\d+)?)|(\d{2,3}(?:\.\d+)?)[_\s\-]?(?:bpm|tempo)""", RegexOption.IGNORE_CASE)
            .find(text)
        if (explicit != null) {
            val valStr = explicit.groupValues[1].ifEmpty { explicit.groupValues[2] }
            val v = valStr.toDoubleOrNull()
            if (v != null && v in 50.0..240.0) return v.roundToInt()
        }

        // Pattern 2: isolated tempo number 60-220 surrounded by delimiters
        val isolated = Regex("""(?:^|[\s_\-\.\(\[])(6[0-9]|[7-9][0-9]|1[0-9]{2}|2[0-1][0-9])(?:[\s_\-\.\)\]]|$)""")
            .findAll(text)
        for (m in isolated) {
            val num = m.value.replace(Regex("[^\\d]"), "").toIntOrNull() ?: continue
            if (num in 65..210) {
                if (num != 100 && num != 200 && num in 70..190) return num
            }
        }
        return null
    }

    fun detectKey(filePath: String, metadataKey: String? = null): String? {
        if (!metadataKey.isNullOrBlank()) {
            val cleaned = metadataKey.trim()
            if (Regex("""^[A-G][#b]?(?:m|min|minor|maj|major)?$""", RegexOption.IGNORE_CASE).matches(cleaned)) {
                return formatStandardKey(cleaned)
            }
        }

        val text = parentName(filePath) + " " + fileNameWithoutExt(filePath)

        // Camelot wheel notation
        val camelot = Regex("""(?:^|[\s_\-\.\(\[])([1-9]|1[0-2])([AB])(?:[\s_\-\.\)\]]|$)""", RegexOption.IGNORE_CASE)
            .find(text)
        if (camelot != null) {
            val code = "${camelot.groupValues[1]}${camelot.groupValues[2].uppercase(Locale.ROOT)}"
            CAMELOT_TO_KEY[code]?.let { return it }
        }

        // key/scale prefix
        val keyPref = Regex("""(?:key|scale)[_\s\-:]+([A-G][#b]?(?:m|min|minor|maj|major)?)(?:[\s_\-\.\)\]]|$)""", RegexOption.IGNORE_CASE)
            .find(text)
        if (keyPref != null) {
            val g1 = keyPref.groupValues[1]
            if (g1.isNotEmpty()) return formatStandardKey(g1)
        }

        // explicit root + mode
        val explicit = Regex("""(?:^|[\s_\-\.\(\[])([A-G][#b]?)(maj|min|minor|major|m|M)(?:[\s_\-\.\)\]]|$)""")
            .find(text)
        if (explicit != null) {
            val root = explicit.groupValues[1]
            val mode = explicit.groupValues[2].lowercase(Locale.ROOT)
            return formatStandardKey(root + mode)
        }
        return null
    }

    private fun formatStandardKey(rawKey: String): String {
        val m = Regex("""^([A-G])([#b]?)(.*)$""", RegexOption.IGNORE_CASE).matchEntire(rawKey) ?: return rawKey
        val root = m.groupValues[1].uppercase(Locale.ROOT)
        val accidental = if (m.groupValues[2].isNotEmpty()) m.groupValues[2].lowercase(Locale.ROOT) else ""
        val modeRaw = m.groupValues[3].lowercase(Locale.ROOT)
        val isMinor = modeRaw.contains("m")
        return "$root$accidental ${if (isMinor) "Min" else "Maj"}"
    }

    fun detectSampleType(filePath: String, duration: Double? = null, bpm: Int? = null, tags: List<String> = emptyList()): SampleType {
        val text = (fileNameWithoutExt(filePath) + " " + tags.joinToString(" ")).lowercase(Locale.ROOT)

        if (listOf("loop", "toploop", "beat", "riff", "groove", "stem", "drumloop").any { text.contains(it) }) return SampleType.LOOP

        if (listOf("shot", "oneshot", "one-shot", "hit", "stab", "kick", "snare", "clap", "hat", "perc", "crash", "tom", "rim", "snap").any { text.contains(it) }) {
            return SampleType.ONE_SHOT
        }

        if (duration != null) {
            if (duration < 1.8) return SampleType.ONE_SHOT
            if (duration >= 3.0 && bpm != null) return SampleType.LOOP
            if (duration >= 5.0) return SampleType.LOOP
        }
        return if (bpm != null) SampleType.LOOP else SampleType.ONE_SHOT
    }

    fun detectCategory(filePath: String, tags: List<String> = emptyList()): String {
        val text = (fileNameWithoutExt(filePath) + " " + parentName(filePath) + " " + tags.joinToString(" ")).lowercase(Locale.ROOT)
        when {
            listOf("kick", "snare", "clap", "hat", "hihat", "cymbal", "crash", "ride", "tom", "drum", "toploop").any { text.contains(it) } -> return "Drums"
            listOf("808", "bass", "sub", "reese").any { text.contains(it) } -> return "Bass"
            listOf("synth", "lead", "pad", "arp", "chord", "melody").any { text.contains(it) } -> return "Synth"
            listOf("vocal", "vox", "acapella", "chant").any { text.contains(it) } -> return "Vocal"
            listOf("piano", "keys", "organ", "rhodes").any { text.contains(it) } -> return "Keys"
            listOf("guitar", "gtr", "acoustic", "electric").any { text.contains(it) } -> return "Guitar"
            listOf("perc", "shaker", "conga", "bongo", "tambourine").any { text.contains(it) } -> return "Percussion"
            listOf("fx", "effect", "riser", "impact", "downlifter", "uplifter", "noise", "foley", "ambient").any { text.contains(it) } -> return "FX"
        }
        return "Other"
    }

    private fun Double.roundToInt(): Int = Math.round(this).toInt()
}
