package com.samplemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Layers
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samplemanager.ui.MainViewModel
import com.samplemanager.ui.theme.Studio

class Cat(val id: String, val label: String, val icon: ImageVector, val color: Color)

val CATEGORIES = listOf(
    Cat("Drums", "Drums", Icons.Default.Album, Color(0xFFF43F5E)),
    Cat("Bass", "Bass & 808", Icons.Default.Radio, Color(0xFFA855F7)),
    Cat("Synth", "Synth", Icons.Default.AutoAwesome, Color(0xFF38BDF8)),
    Cat("Vocals", "Vocals", Icons.Default.Mic, Color(0xFFFBBF24)),
    Cat("FX", "FX & Textures", Icons.Default.VolumeUp, Color(0xFF10B981)),
    Cat("Keys", "Keys", Icons.Default.MusicNote, Color(0xFFEC4899)),
    Cat("Percussion", "Percussion", Icons.Default.Layers, Color(0xFFF97316)),
)

@Composable
fun FilterBar(vm: MainViewModel) {
    val keys by vm.allKeys.collectAsState()
    val filtered by vm.filteredSamples.collectAsState()
    val all by vm.samples.collectAsState()
    val query = vm.searchQuery
    var showAdvanced by remember { mutableStateOf(false) }

    val cat = vm.selectedCategory
    val type = vm.selectedType
    val key = vm.selectedKey
    val bpm = vm.bpmRange

    val isFiltered = cat != null || type != "all" || key != null || bpm.min > 0 || bpm.max < 300 || query.isNotBlank()

    Column(Modifier.fillMaxWidth().background(Studio.bgApp).padding(12.dp)) {
        // Search + type + advanced + reset
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(1f).height(34.dp).background(Studio.bgCard, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = Studio.textMuted, modifier = Modifier.width(14.dp).height(14.dp))
                Spacer(Modifier.width(6.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { vm.setSearch(it) },
                    textStyle = TextStyle(color = Studio.textPrimary, fontSize = 13.sp),
                    singleLine = true,
                    cursorBrush = SolidColor(Studio.primary),
                    modifier = Modifier.weight(1f)
                )
                if (query.isNotEmpty()) {
                    Icon(Icons.Default.Clear, null, tint = Studio.textMuted, modifier = Modifier.clickable { vm.setSearch("") })
                }
            }
            // Advanced (Key & BPM)
            Box(
                Modifier
                    .height(34.dp)
                    .background(if (key != null || bpm.min > 0 || bpm.max < 300) Studio.cyan.copy(alpha = 0.15f) else Studio.bgCard, RoundedCornerShape(6.dp))
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Tune, null, tint = if (key != null || bpm.min > 0 || bpm.max < 300) Studio.cyan else Studio.textSecondary)
                    Text("Key & BPM", color = if (key != null || bpm.min > 0 || bpm.max < 300) Studio.cyan else Studio.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            // reset
            if (isFiltered) {
                Box(
                    Modifier.height(34.dp).background(Studio.rose.copy(alpha = 0.1f), RoundedCornerShape(6.dp)).clickable { vm.resetFilters() }.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RestartAlt, null, tint = Studio.rose, modifier = Modifier.width(12.dp).height(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset (${filtered.size}/${all.size})", color = Studio.rose, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Type segmented
        Row(Modifier.fillMaxWidth().background(Studio.bgCard, RoundedCornerShape(6.dp)).padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TypePill("all", "All Types", type) { vm.setType("all") }
            TypePill("loop", "Loops", type) { vm.setType("loop") }
            TypePill("one-shot", "One-Shots", type) { vm.setType("one-shot") }
        }

        Spacer(Modifier.height(10.dp))

        // Category pills (horizontal scroll)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CategoryPill("All Categories", null, Color.Transparent, cat) { vm.setCategory(null) }
            CATEGORIES.forEach { c ->
                CategoryPill(c.label, c.id, c.color, cat) { vm.setCategory(if (cat?.equals(c.id, true) == true) null else c.id) }
            }
        }

        // Advanced panel
        if (showAdvanced) {
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().background(Studio.bgCard, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("KEY:", color = Studio.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    KeySelector(key, keys) { vm.setKey(it) }
                    if (key != null) Icon(Icons.Default.Clear, null, tint = Studio.textMuted, modifier = Modifier.clickable { vm.setKey(null) })
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("BPM:", color = Studio.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    NumberField(if (bpm.min == 0) "" else bpm.min.toString(), 60.dp) { v -> vm.setBpm(bpm.copy(min = v.toIntOrNull() ?: 0)) }
                    Text("to", color = Studio.textMuted, fontSize = 11.sp)
                    NumberField(if (bpm.max == 300) "" else bpm.max.toString(), 60.dp) { v -> vm.setBpm(bpm.copy(max = v.toIntOrNull() ?: 300)) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TypePill(label: String, text: String, selectedType: String, onClick: () -> Unit) {
    val selected = selectedType == label
    Box(
        Modifier.weight(1f).height(30.dp).background(if (selected) Studio.primary else Color.Transparent, RoundedCornerShape(4.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) Color.White else Studio.textSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
private fun CategoryPill(label: String, id: String?, color: Color, selectedCat: String?, onClick: () -> Unit) {
    val selected = if (id == null) selectedCat == null else selectedCat?.equals(id, true) == true
    val border = if (selected) (color.let { if (id == null) Studio.primary else it }) else Studio.border
    val bg = if (selected) {
        if (id == null) Studio.primary.copy(alpha = 0.15f) else color.copy(alpha = 0.15f)
    } else Studio.bgCard
    Box(
        Modifier.height(30.dp).background(bg, CircleShape).padding(horizontal = 10.dp), contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.FilterAlt, null, tint = if (selected && id != null) Color.White else color, modifier = Modifier.width(12.dp).height(12.dp))
            Text(label, color = if (selected) Color.White else Studio.textSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

@Composable
private fun KeySelector(selected: String?, keys: List<String>, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.background(Studio.bgSurface, RoundedCornerShape(4.dp)).clickable { expanded = true }.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(selected ?: "Any Key", color = Studio.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            androidx.compose.material3.DropdownMenuItem(text = { Text("Any Key") }, onClick = { onSelect(null); expanded = false })
            keys.forEach { k -> androidx.compose.material3.DropdownMenuItem(text = { Text(k) }, onClick = { onSelect(k); expanded = false }) }
        }
    }
}

@Composable
private fun NumberField(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    Box(Modifier.width(width).height(30.dp).background(Studio.bgSurface, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
        BasicTextField(value = value, onValueChange = onChange, textStyle = TextStyle(color = Studio.textPrimary, fontSize = 13.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace), singleLine = true, cursorBrush = SolidColor(Studio.cyan), modifier = Modifier.fillMaxWidth())
    }
}
