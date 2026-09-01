package com.samplemanager.ui.components

import java.util.Locale

object Formats {
    fun duration(sec: Double?): String {
        if (sec == null || sec.isNaN() || sec <= 0) return "--"
        if (sec < 60) return String.format(Locale.US, "%.2fs", sec)
        val m = sec.toInt() / 60
        val s = sec.toInt() % 60
        return "$m:${if (s < 10) "0" else ""}$s"
    }

    fun time(sec: Double): String {
        if (sec.isNaN() || sec <= 0) return "0:00"
        val m = sec.toInt() / 60
        val s = sec.toInt() % 60
        return "$m:${if (s < 10) "0" else ""}${s}"
    }

    fun size(bytes: Long): String {
        if (bytes <= 0) return "--"
        val kb = bytes / 1024.0
        return if (kb < 1024) String.format(Locale.US, "%.0f KB", kb)
        else String.format(Locale.US, "%.1f MB", kb / 1024.0)
    }
}
