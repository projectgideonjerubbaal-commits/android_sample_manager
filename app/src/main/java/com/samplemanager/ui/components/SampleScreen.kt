package com.samplemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samplemanager.model.Sample
import com.samplemanager.model.SampleType
import com.samplemanager.model.SortOption
import com.samplemanager.ui.MainViewModel
import com.samplemanager.ui.theme.Studio

@Composable
fun SampleScreen(vm: MainViewModel, modifier: Modifier, onOpenDrawer: () -> Unit) {
    val filtered by vm.filteredSamples.collectAsState()
    val current by vm.currentSample.collectAsState()
    val playing by vm.isPlaying.collectAsState()
    val selected by vm.selectedPaths.collectAsState()
    val favs by vm.favorites.collectAsState()
    val listState = rememberLazyListState()
    var taggingSample by remember { mutableStateOf<Sample?>(null) }

    Column(modifier.fillMaxSize().background(Studio.bgApp)) {
        FilterBar(vm)

        Box(Modifier.fillMaxSize()) {
            if (filtered.isEmpty()) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MusicNote, null, tint = Studio.textDim, modifier = Modifier.size(24.dp))
                    Text("No samples matching criteria", color = Studio.textMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Try clearing filters or adding sample folders", color = Studio.textDim, fontSize = 12.sp)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    item(key = "header") { Header(vm) }
                    items(filtered, key = { it.path }) { sample ->
                        SampleRow(
                            sample = sample,
                            index = filtered.indexOf(sample),
                            isCurrent = current?.path == sample.path,
                            isCurrentPlaying = current?.path == sample.path && playing,
                            isFav = favs.contains(sample.path),
                            isSelected = selected.contains(sample.path),
                            onSelect = { cmd -> vm.toggleSelect(sample.path, cmd) },
                            onAudition = { vm.playSample(sample) },
                            onPlay = {
                                if (current?.path == sample.path) vm.togglePlayPause() else vm.playSample(sample)
                            },
                            onStar = { vm.toggleFavorite(sample.path) },
                            onTag = { taggingSample = sample },
                            onShare = { vm.startShare(sample.path) },
                            onLocate = { vm.setFolder(sample.folder) }
                        )
                    }
                }
            }
        }
    }

    // Tag editor dialog
    taggingSample?.let { sample ->
        TagEditorDialog(
            sample = sample,
            currentTags = sample.tags,
            onRemoveTag = { t -> vm.removeTag(sample.path, t) },
            onAddTag = { t -> vm.addTag(sample.path, t) },
            onDismiss = { taggingSample = null }
        )
    }

    // Batch action bar overlay when multi-selected
    if (selected.size > 1) {
        BatchActionBar(vm)
    }
}

@Composable
private fun Header(vm: MainViewModel) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val selectedSortLabel = when (vm.sortOption) {
        SortOption.NAME -> "Name"
        SortOption.BPM -> "BPM"
        SortOption.KEY -> "Musical key"
        SortOption.DURATION -> "Duration"
        SortOption.SIZE -> "File size"
        SortOption.CREATED_AT -> "Date added"
    }

    Row(
        Modifier.fillMaxWidth().background(Studio.bgSidebar).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box {
            Row(
                Modifier
                    .background(Studio.bgCard, RoundedCornerShape(6.dp))
                    .clickable { sortMenuExpanded = true }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Default.Sort, null, tint = Studio.primary, modifier = Modifier.size(16.dp))
                Text("Sort: $selectedSortLabel", color = Studio.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                listOf(
                    SortOption.NAME to "Name",
                    SortOption.BPM to "BPM",
                    SortOption.KEY to "Musical key",
                    SortOption.DURATION to "Duration",
                    SortOption.SIZE to "File size",
                    SortOption.CREATED_AT to "Date added"
                ).forEach { (option, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (vm.sortOption == option) "✓  $label" else label,
                                color = if (vm.sortOption == option) Studio.primary else Studio.textPrimary
                            )
                        },
                        onClick = {
                            vm.setSort(option)
                            sortMenuExpanded = false
                        }
                    )
                }
            }
        }

        Row(
            Modifier
                .background(Studio.bgCard, RoundedCornerShape(6.dp))
                .clickable { vm.toggleSortDirection() }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                if (vm.sortDirection.name == "ASC") Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                null,
                tint = Studio.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                if (vm.sortDirection.name == "ASC") "Ascending" else "Descending",
                color = Studio.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SampleRow(
    sample: Sample,
    index: Int,
    isCurrent: Boolean,
    isCurrentPlaying: Boolean,
    isFav: Boolean,
    isSelected: Boolean,
    onSelect: (cmd: Boolean) -> Unit,
    onAudition: () -> Unit,
    onPlay: () -> Unit,
    onStar: () -> Unit,
    onTag: () -> Unit,
    onShare: () -> Unit,
    onLocate: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) Studio.bgActive else if (isCurrent) Studio.primary.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(
                onClick = {
                    // Desktop behaviour: selecting a row also triggers audition.
                    onSelect(false)
                    onAudition()
                }
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Play button
        Box(
            Modifier.size(28.dp).clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            if (isCurrentPlaying) Icon(Icons.Default.Pause, null, tint = Studio.primary)
            else if (isCurrent) Icon(Icons.Default.PlayArrow, null, tint = Studio.primary)
            else Text("${index + 1}", color = Studio.textDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        // Star
        Icon(
            Icons.Default.Star, null,
            tint = if (isFav) Studio.amber else Studio.textDim,
            modifier = Modifier.size(16.dp).clickable(onClick = onStar)
        )
        // Name
        Column(Modifier.weight(1f)) {
            Text(sample.name, color = if (isCurrent) Studio.primaryLight else Studio.textPrimary, fontSize = 13.sp, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (sample.sampleType != SampleType.UNKNOWN) {
                    TypeBadge(sample.sampleType)
                }
                sample.category?.let { cat ->
                    if (cat != "Other") Text(cat, color = Studio.textDim, fontSize = 10.sp)
                }
            }
        }
        // BPM
        Box(Modifier.width(44.dp)) {
            if (sample.bpm != null) BpmBadge(sample.bpm!!) else Text("--", color = Studio.textDim, fontSize = 11.sp)
        }
        // Key
        if (sample.key != null) KeyBadge(sample.key!!) else Text("--", color = Studio.textDim, fontSize = 11.sp)
        // tag / share / locate
        Icon(Icons.Default.Tag, null, tint = Studio.textMuted, modifier = Modifier.size(16.dp).clickable(onClick = onTag))
        Icon(Icons.Default.Share, null, tint = Studio.textMuted, modifier = Modifier.size(16.dp).clickable(onClick = onShare))
        Icon(Icons.Default.FolderOpen, null, tint = Studio.textMuted, modifier = Modifier.size(16.dp).clickable(onClick = onLocate))
    }
}

@Composable
fun TypeBadge(type: SampleType) {
    val loop = type == SampleType.LOOP
    val color = if (loop) Studio.emerald else Studio.primaryLight
    val bg = if (loop) Studio.emerald.copy(alpha = 0.12f) else Studio.primary.copy(alpha = 0.12f)
    Box(
        Modifier.background(bg, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(if (loop) "LOOP" else "1-SHOT", color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BpmBadge(bpm: Int) {
    Box(Modifier.background(Studio.cyan.copy(alpha = 0.12f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) {
        Text("$bpm", color = Color(0xFF38BDF8), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
fun KeyBadge(key: String) {
    Box(Modifier.background(Studio.amber.copy(alpha = 0.12f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) {
        Text(key, color = Color(0xFFFBBF24), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditorDialog(
    sample: Sample,
    currentTags: List<String>,
    onRemoveTag: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tagInput by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tags · ${sample.name}", color = Studio.textPrimary, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    currentTags.forEach { t ->
                        Row(
                            Modifier.background(Studio.bgSurface, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(t, color = Studio.textSecondary, fontSize = 11.sp)
                            Icon(Icons.Default.Close, null, tint = Studio.textMuted, modifier = Modifier.size(12.dp).clickable { onRemoveTag(t) })
                        }
                    }
                    if (currentTags.isEmpty()) Text("No tags", color = Studio.textDim, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(34.dp).background(Studio.bgSurface, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                        BasicTextField(
                            value = tagInput,
                            onValueChange = { tagInput = it },
                            textStyle = TextStyle(color = Studio.textPrimary, fontSize = 13.sp),
                            singleLine = true,
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Studio.primary)
                        )
                    }
                    androidx.compose.material3.Button(onClick = {
                        val t = tagInput.trim()
                        if (t.isNotEmpty()) { onAddTag(t); tagInput = "" }
                    }) { Text("Add") }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Done", color = Studio.primaryLight) } }
    )
}

@Composable
fun BatchActionBar(vm: MainViewModel) {
    val selected by vm.selectedPaths.collectAsState()
    val sets by vm.sets.collectAsState()
    val paths = selected.toList()
    if (paths.size <= 1) return
    var showSetMenu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier
                .padding(16.dp)
                .background(Studio.bgSurface, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.background(Studio.primary, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text("${paths.size} selected", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Icon(Icons.Default.Star, null, tint = Studio.amber, modifier = Modifier.size(16.dp).clickable { vm.batchFavorite(paths, true) })
            androidx.compose.foundation.layout.Box {
                Icon(Icons.Default.PlaylistAdd, null, tint = Studio.cyan, modifier = Modifier.size(16.dp).clickable { showSetMenu = !showSetMenu })
                DropdownMenu(expanded = showSetMenu, onDismissRequest = { showSetMenu = false }) {
                    if (sets.isEmpty()) DropdownMenuItem(text = { Text("No sets available") }, onClick = { showSetMenu = false })
                    sets.forEach { s -> DropdownMenuItem(text = { Text(s.name) }, onClick = { vm.batchAddSamplesToSet(s.id, paths); showSetMenu = false }) }
                }
            }
            Icon(Icons.Default.Close, null, tint = Studio.textMuted, modifier = Modifier.size(16.dp).clickable { vm.clearSelection() })
        }
    }
}
