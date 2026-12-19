package com.samplemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samplemanager.model.SortOption
import com.samplemanager.ui.MainViewModel
import com.samplemanager.ui.theme.Studio

class Cat(val id: String, val label: String, val color: Color)

val CATEGORIES = listOf(
    Cat("Drums", "Drums", Color(0xFFF43F5E)),
    Cat("Bass", "Bass & 808", Color(0xFFA855F7)),
    Cat("Synth", "Synth", Color(0xFF38BDF8)),
    Cat("Vocals", "Vocals", Color(0xFFFBBF24)),
    Cat("FX", "FX & Textures", Color(0xFF10B981)),
    Cat("Keys", "Keys", Color(0xFFEC4899)),
    Cat("Percussion", "Percussion", Color(0xFFF97316)),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterBar(vm: MainViewModel) {
    val keys by vm.allKeys.collectAsState()
    val tags by vm.allTags.collectAsState()
    val filtered by vm.filteredSamples.collectAsState()
    val all by vm.samples.collectAsState()
    val filterState by vm.filterStateFlow.collectAsState()
    val query = filterState.search
    var showFilter by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    val cat = vm.selectedCategory
    val type = vm.selectedType
    val key = vm.selectedKey
    val bpm = vm.bpmRange
    val advancedActive = key != null || bpm.min > 0 || bpm.max < 300 || vm.filterTags.isNotEmpty()
    val isFiltered = cat != null || type != "all" || advancedActive || query.isNotBlank()
    val sortLabel = when (vm.sortOption) {
        SortOption.NAME -> "Name"
        SortOption.BPM -> "BPM"
        SortOption.KEY -> "Key"
        SortOption.DURATION -> "Duration"
        SortOption.SIZE -> "File size"
        SortOption.CREATED_AT -> "Date added"
    }

    Column(Modifier.fillMaxWidth().background(Studio.bgApp).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.weight(1f).height(36.dp).background(Studio.bgCard, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, tint = Studio.textMuted, modifier = Modifier.width(14.dp).height(14.dp))
                Spacer(Modifier.width(6.dp))
                BasicTextField(value = query, onValueChange = { vm.setSearch(it) }, textStyle = TextStyle(color = Studio.textPrimary, fontSize = 13.sp), singleLine = true, cursorBrush = SolidColor(Studio.primary), modifier = Modifier.weight(1f))
                if (query.isNotEmpty()) Icon(Icons.Default.Clear, null, tint = Studio.textMuted, modifier = Modifier.clickable { vm.setSearch("") })
            }
            Box {
                Row(Modifier.height(36.dp).background(Studio.bgCard, RoundedCornerShape(6.dp)).clickable { showSort = true }.padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Default.Sort, null, tint = Studio.primary)
                    Text("Sort", color = Studio.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                    listOf(SortOption.NAME to "Name", SortOption.BPM to "BPM", SortOption.KEY to "Musical key", SortOption.DURATION to "Duration", SortOption.SIZE to "File size", SortOption.CREATED_AT to "Date added").forEach { (option, label) ->
                        DropdownMenuItem(text = { Text(if (vm.sortOption == option) "✓  $label" else label, color = if (vm.sortOption == option) Studio.primary else Studio.textPrimary) }, onClick = { vm.setSort(option); showSort = false })
                    }
                    DropdownMenuItem(text = { Text(if (vm.sortDirection.name == "ASC") "↑  Ascending" else "↓  Descending") }, onClick = { vm.toggleSortDirection(); showSort = false })
                }
            }
            Box {
                Row(Modifier.height(36.dp).background(if (isFiltered) Studio.cyan.copy(alpha = 0.15f) else Studio.bgCard, RoundedCornerShape(6.dp)).clickable { showFilter = true }.padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Default.FilterAlt, null, tint = if (isFiltered) Studio.cyan else Studio.textSecondary)
                    Text("Filter", color = if (isFiltered) Studio.cyan else Studio.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                DropdownMenu(expanded = showFilter, onDismissRequest = { showFilter = false }, modifier = Modifier.background(Studio.bgCard)) {
                    Column(Modifier.width(300.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SAMPLE TYPE", color = Studio.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip("All", type == "all") { vm.setType("all") }
                            FilterChip("Loops", type == "loop") { vm.setType("loop") }
                            FilterChip("One-shots", type == "one-shot") { vm.setType("one-shot") }
                        }
                        Text("CATEGORY", color = Studio.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip("All", cat == null) { vm.setCategory(null) }
                            CATEGORIES.forEach { c -> FilterChip(c.label, cat.equals(c.id, true), c.color) { vm.setCategory(if (cat.equals(c.id, true)) null else c.id) } }
                        }
                        Text("MUSICAL KEY", color = Studio.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        KeySelector(key, keys) { vm.setKey(it) }
                        Text("BPM RANGE", color = Studio.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            NumberField(if (bpm.min == 0) "" else bpm.min.toString(), 76.dp) { v -> vm.setBpm(bpm.copy(min = v.toIntOrNull()?.coerceIn(0, 300) ?: 0)) }
                            Text("to", color = Studio.textMuted, fontSize = 11.sp)
                            NumberField(if (bpm.max == 300) "" else bpm.max.toString(), 76.dp) { v -> vm.setBpm(bpm.copy(max = v.toIntOrNull()?.coerceIn(0, 300) ?: 300)) }
                        }
                        if (tags.isNotEmpty()) {
                            Text("TAGS (ALL SELECTED TAGS MUST MATCH)", color = Studio.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                tags.forEach { tag -> FilterChip(tag, vm.filterTags.contains(tag)) { vm.toggleFilterTag(tag) } }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${filtered.size} of ${all.size} samples", color = Studio.textMuted, fontSize = 11.sp)
                            androidx.compose.material3.TextButton(onClick = { vm.resetFilters(); showFilter = false }) { Text("Clear filters", color = Studio.rose, fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (isFiltered) {
                Box(Modifier.height(36.dp).background(Studio.rose.copy(alpha = 0.1f), RoundedCornerShape(6.dp)).clickable { vm.resetFilters() }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.RestartAlt, null, tint = Studio.rose, modifier = Modifier.width(15.dp).height(15.dp))
                }
            }
        }
        if (isFiltered) {
            Spacer(Modifier.height(6.dp))
            Text("Showing ${filtered.size} of ${all.size} samples", color = Studio.textMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, color: Color = Studio.primary, onClick: () -> Unit) {
    Box(Modifier.background(if (selected) color.copy(alpha = 0.2f) else Studio.bgSurface, CircleShape).clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 6.dp)) {
        Text(label, color = if (selected) color else Studio.textSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun KeySelector(selected: String?, keys: List<String>, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.background(Studio.bgSurface, RoundedCornerShape(4.dp)).clickable { expanded = true }.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(selected ?: "Any Key", color = Studio.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Any Key") }, onClick = { onSelect(null); expanded = false })
            keys.forEach { k -> DropdownMenuItem(text = { Text(k) }, onClick = { onSelect(k); expanded = false }) }
        }
    }
}

@Composable
private fun NumberField(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    Box(Modifier.width(width).height(32.dp).background(Studio.bgSurface, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
        BasicTextField(value = value, onValueChange = onChange, textStyle = TextStyle(color = Studio.textPrimary, fontSize = 13.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace), singleLine = true, cursorBrush = SolidColor(Studio.cyan), modifier = Modifier.fillMaxWidth())
    }
}
