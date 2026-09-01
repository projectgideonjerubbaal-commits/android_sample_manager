package com.samplemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samplemanager.model.Sample
import com.samplemanager.ui.MainViewModel
import com.samplemanager.ui.theme.Studio

@Composable
fun PlayerBar(vm: MainViewModel, modifier: Modifier = Modifier) {
    val current by vm.currentSample.collectAsState()
    val playing by vm.isPlaying.collectAsState()
    val time by vm.audioTime.collectAsState()
    val duration by vm.audioDuration.collectAsState()
    val peaks by vm.peaks.collectAsState()
    val favs by vm.favorites.collectAsState()
    val isLooping by vm.isLoopingState.collectAsState()
    val isReversed by vm.isReversedState.collectAsState()
    val isMuted by vm.isMutedState.collectAsState()
    val volume by vm.volumeState.collectAsState()
    val pitch by vm.pitchState.collectAsState()
    val speed by vm.speedState.collectAsState()
    val loopStart by vm.loopStartState.collectAsState()
    val loopEnd by vm.loopEndState.collectAsState()
    val isBeatSync by vm.isBeatSyncState.collectAsState()
    val bpmOverride by vm.bpmOverrideState.collectAsState()
    val selectedBeats by vm.selectedBeatsState.collectAsState()

    if (current == null) {
        // empty player state
        Box(modifier.fillMaxWidth().height(64.dp).background(Studio.bgCard), contentAlignment = Alignment.Center) {
            Text("Select a sample to audition and edit", color = Studio.textMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        return
    }

    val s = current!!
    val isFav = favs.contains(s.path)
    val effBpm = bpmOverride ?: s.bpm ?: 120
    val playerPeaks = peaks[s.path]
    var showWaveDetail by remember { mutableStateOf(false) }

    Column(modifier.fillMaxWidth().background(Studio.bgCard)) {
        // Top metadata bar
        Row(
            Modifier.fillMaxWidth().background(Studio.bgSidebar).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Star, null, tint = if (isFav) Studio.amber else Studio.textMuted,
                modifier = Modifier.size(16.dp).clickable { vm.toggleFavorite(s.path) })
            Text(s.name, Modifier.weight(1f), color = Studio.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            BpmBadge(effBpm)
            if (s.key != null) KeyBadge(s.key!!)
            TypeBadge(s.sampleType)
            Text("${(s.sampleRate / 1000f).toInt() / 10.0} kHz", color = Studio.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Text(if (s.channels == 1) "MONO" else "STEREO", color = Studio.textSecondary, fontSize = 10.sp)
            Icon(Icons.Default.FolderOpen, null, tint = Studio.textMuted, modifier = Modifier.size(15.dp).clickable { vm.showInFolder(s.path) })
        }

        // Waveform
        Row(
            Modifier.fillMaxWidth().height(52.dp).clickable { showWaveDetail = !showWaveDetail }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Waveform(
                peaks = playerPeaks ?: EMPTY_PEAKS,
                progress = if (duration > 0) (time / duration).toFloat().coerceIn(0f, 1f) else 0f,
                loopStart = (loopStart / duration).toFloat().coerceIn(0f, 1f),
                loopEnd = if (duration > 0 && duration > loopStart) (loopEnd / duration).toFloat().coerceIn(0f, 1f) else 1f,
                looping = isLooping,
                beatSync = isBeatSync,
                modifier = Modifier.fillMaxWidth()
            ) { frac ->
                vm.seek(frac * duration)
            }
        }

        // Beat-sync toolbar
        Column(Modifier.fillMaxWidth().background(if (isBeatSync) Studio.cyan.copy(alpha = 0.08f) else Studio.bgSurface).padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BeatSyncButton(vm)
                AutoFitButton(vm, effBpm) { vm.snapLoopToBeats(null) }
                Spacer(Modifier.weight(1f))
                Text("${beatEstimate(vm)} bts", color = if (isBeatSync) Studio.cyan else Studio.textMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Icon(Icons.Default.Tune, null, tint = Studio.textMuted, modifier = Modifier.size(14.dp).clickable { showWaveDetail = !showWaveDetail })
            }
            // presets
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("PRESETS:", color = Studio.textDim, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                preset(vm, "½ Bar", 2); preset(vm, "1 Bar", 4); preset(vm, "2 Bars", 8); preset(vm, "4 Bars", 16); preset(vm, "8 Bars", 32)
                Spacer(Modifier.width(4.dp))
                MiniBtn("÷2") { vm.halveLoop() }
                MiniBtn("x2") { vm.doubleLoop() }
                Icon(Icons.Default.ChevronLeft, null, tint = Studio.textSecondary, modifier = Modifier.size(18.dp).clickable { vm.shiftLoop(-1) })
                Icon(Icons.Default.ChevronRight, null, tint = Studio.textSecondary, modifier = Modifier.size(18.dp).clickable { vm.shiftLoop(1) })
            }
        }

        // Bottom controls — transport, pitch, speed (horizontally scrollable on narrow screens)
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.SkipPrevious, null, tint = Studio.textSecondary, modifier = Modifier.size(22.dp).clickable { vm.playPrev() })
            Box(
                Modifier.size(38.dp).background(Studio.primary, RoundedCornerShape(19.dp)).clickable { vm.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(22.dp))
            }
            Icon(Icons.Filled.SkipNext, null, tint = Studio.textSecondary, modifier = Modifier.size(22.dp).clickable { vm.playNext() })
            Text(Formats.time(time), color = Studio.primaryLight, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(2.dp))
            // Pitch
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Default.Bolt, null, tint = Studio.textMuted, modifier = Modifier.size(14.dp))
                Text("${pitchLabel(pitch)}st", color = if (pitch == 0) Studio.textSecondary else Studio.primaryLight, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Default.ChevronLeft, "Pitch down", tint = Studio.textSecondary, modifier = Modifier.size(18.dp).clickable { vm.setPitch(pitch - 1) })
            Icon(Icons.Default.ChevronRight, "Pitch up", tint = Studio.textSecondary, modifier = Modifier.size(18.dp).clickable { vm.setPitch(pitch + 1) })
            // speed
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                SpeedBtn("½x", 0.5f, speed) { vm.setSpeed(0.5f) }
                SpeedBtn("1x", 1.0f, speed) { vm.setSpeed(1.0f) }
                SpeedBtn("2x", 2.0f, speed) { vm.setSpeed(2.0f) }
            }
        }
        // Mode toggles — kept on their own row so they are never crowded off a narrow screen
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Repeat, "Reverse", tint = if (isReversed) Studio.cyan else Studio.textSecondary, modifier = Modifier.size(18.dp).clickable { vm.setReversed(!isReversed) })
            Text("Reverse", color = if (isReversed) Studio.cyan else Studio.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            // Loop toggle
            Icon(Icons.Default.Repeat, "Loop", tint = if (isLooping) Studio.emerald else Studio.textMuted, modifier = Modifier.size(18.dp).clickable { vm.setLooping(!isLooping) })
            Text("Loop", color = if (isLooping) Studio.emerald else Studio.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
        }
        // volume slider
        Slider(
            value = if (isMuted) 0f else volume,
            onValueChange = { vm.setVolume(it) },
            modifier = Modifier.fillMaxWidth().height(20.dp),
            valueRange = 0f..1f
        )
    }

    // Wave detail dialog (expand for a larger waveform + region editing)
    if (showWaveDetail) {
        WaveDetailDialog(vm, current = s, onDismiss = { showWaveDetail = false })
    }
}

private val EMPTY_PEAKS = FloatArray(400)

/** Estimate beats in current loop length. */
private fun beatEstimate(vm: MainViewModel): String {
    val bpm = vm.bpmOverride ?: vm.currentSample.value?.bpm ?: 120
    val beatSec = 60.0 / bpm
    val len = (vm.loopEnd - vm.loopStart).coerceAtLeast(0.0)
    return String.format(java.util.Locale.US, "%.1f", len / beatSec)
}

private fun pitchLabel(p: Int): String = if (p > 0) "+$p" else "$p"

@Composable
private fun BeatSyncButton(vm: MainViewModel) {
    val isBeatSync by vm.isBeatSyncState.collectAsState()
    val active = isBeatSync
    Box(
        Modifier.height(26.dp).background(if (active) Studio.cyan.copy(alpha = 0.2f) else Studio.bgCard, RoundedCornerShape(4.dp)).clickable {
            if (!active) vm.toggleBeatSync(true) else vm.toggleBeatSync(false)
        }.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.Bolt, null, tint = if (active) Studio.cyan else Studio.textSecondary, modifier = Modifier.size(12.dp))
            Text("BEAT SYNC LOOP", color = if (active) Studio.cyan else Studio.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AutoFitButton(vm: MainViewModel, bpm: Int, onClick: () -> Unit) {
    val selectedBeats by vm.selectedBeatsState.collectAsState()
    val label = if (selectedBeats != null) "$selectedBeats Beats" else "Auto"
    Row(
        Modifier.height(26.dp).background(Studio.primary.copy(alpha = 0.15f), RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Default.CropFree, null, tint = Studio.primaryLight, modifier = Modifier.size(12.dp))
        Text("Auto-Fit ($label)", color = Studio.primaryLight, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun preset(vm: MainViewModel, label: String, beats: Int) {
    val selectedBeats by vm.selectedBeatsState.collectAsState()
    val sel = selectedBeats == beats
    Box(
        Modifier.height(24.dp).background(if (sel) Studio.cyan else Studio.bgCard, RoundedCornerShape(3.dp)).clickable { vm.snapLoopToBeats(beats) }.padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (sel) Color.Black else Studio.textSecondary, fontSize = 9.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun MiniBtn(label: String, onClick: () -> Unit) {
    Box(Modifier.height(24.dp).background(Studio.bgCard, RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Studio.textSecondary, fontSize = 9.sp)
    }
}

@Composable
private fun SpeedBtn(label: String, value: Float, current: Float, onClick: () -> Unit) {
    val sel = current == value
    Box(
        Modifier.height(24.dp).background(if (sel) Studio.primary else Studio.bgCard, RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (sel) Color.White else Studio.textMuted, fontSize = 9.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun Waveform(peaks: FloatArray, progress: Float, loopStart: Float, loopEnd: Float, looping: Boolean, beatSync: Boolean, modifier: Modifier, onSeek: (Float) -> Unit) {
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                val frac = (offset.x / size.width).coerceIn(0f, 1f)
                onSeek(frac)
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val n = peaks.size
        val barW = (w / n).coerceAtLeast(1f)
        // background bars
        for (i in 0 until n) {
            val amp = peaks[i]
            val barH = (amp * h * 0.9f).coerceAtLeast(1f)
            val x = i * barW
            val played = i.toFloat() / n <= progress
            val color = if (played) Studio.primaryLight else Studio.bgSurface
            drawRect(color, topLeft = Offset(x, (h - barH) / 2), size = Size(barW * 0.6f, barH))
        }
        // loop region
        if (looping) {
            val regionColor = if (beatSync) Studio.cyan.copy(alpha = 0.25f) else Studio.primary.copy(alpha = 0.25f)
            drawRect(regionColor, topLeft = Offset(loopStart * w, 0f), size = Size((loopEnd - loopStart) * w, h))
        }
        // playhead
        drawRect(Color(0xFF22D3EE), topLeft = Offset(progress * w - 1f, 0f), size = Size(2f, h))
    }
}

@Composable
private fun WaveDetailDialog(vm: MainViewModel, current: Sample, onDismiss: () -> Unit) {
    val peaks by vm.peaks.collectAsState()
    val time by vm.audioTime.collectAsState()
    val duration by vm.audioDuration.collectAsState()
    val isLooping by vm.isLoopingState.collectAsState()
    val isBeatSync by vm.isBeatSyncState.collectAsState()
    val loopStart by vm.loopStartState.collectAsState()
    val loopEnd by vm.loopEndState.collectAsState()
    val p = peaks[current.path] ?: EMPTY_PEAKS
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sample Editor", color = Studio.textPrimary, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(120.dp).background(Studio.bgSurface, RoundedCornerShape(6.dp)).padding(8.dp)) {
                    Waveform(
                        peaks = p,
                        progress = if (duration > 0) (time / duration).toFloat().coerceIn(0f, 1f) else 0f,
                        loopStart = (loopStart / duration).toFloat().coerceIn(0f, 1f),
                        loopEnd = if (duration > 0) (loopEnd / duration).toFloat().coerceIn(0f, 1f) else 1f,
                        looping = isLooping,
                        beatSync = isBeatSync,
                        modifier = Modifier.fillMaxWidth()
                    ) { frac -> vm.seek(frac * duration) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Formats.time(time), color = Studio.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Text(Formats.time(duration), color = Studio.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Loop:", color = Studio.textMuted, fontSize = 12.sp)
                    androidx.compose.material3.Switch(checked = isLooping, onCheckedChange = { vm.setLooping(it) })
                    Text("Drag region / use presets", color = Studio.textDim, fontSize = 11.sp)
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close", color = Studio.primaryLight) } }
    )
}
