package com.samplemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samplemanager.model.SmartView
import com.samplemanager.ui.MainViewModel
import com.samplemanager.ui.theme.Studio
import com.samplemanager.ui.util.FolderTree
import com.samplemanager.ui.util.TreeNode

@Composable
fun SidebarDrawer(
    vm: MainViewModel,
    onAddFolder: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val samples by vm.samples.collectAsState()
    val folders by vm.folders.collectAsState()
    val sets by vm.sets.collectAsState()
    val favs by vm.favorites.collectAsState()
    val scan by vm.scan.collectAsState()
    val isRescanning by vm.isRescanning.collectAsState()

    val smartView = vm.smartView
    val selectedFolder = vm.selectedFolder
    val selectedSet = vm.selectedSet

    val tree = remember(folders, samples) { FolderTree.build(samples.map { it.path }, folders.map { it.path }) }

    var creatingSet by remember { mutableStateOf(false) }
    var newSetName by remember { mutableStateOf("") }

    val favCount = samples.count { it.favorite }
    val loopCount = samples.count { it.sampleType.name == "LOOP" }
    val oneShotCount = samples.count { it.sampleType.name == "ONE_SHOT" }
    val weekAgo = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000
    val recentCount = samples.count { it.dateAdded != 0L && it.dateAdded >= weekAgo }

    Column(
        Modifier
            .fillMaxHeight()
            .width(300.dp)
            .background(Studio.bgSidebar)
    ) {
        // Branding header
        Row(
            Modifier
                .fillMaxWidth()
                .background(Studio.bgSidebar)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier
                    .width(28.dp)
                    .height(28.dp)
                    .background(Studio.primary.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MusicNote, null, tint = Studio.primaryLight)
            }
            Column {
                Text("SAMPLE MANAGER", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Text("PRO", color = Studio.textDim, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
        }

        LazyColumn(Modifier.weight(1f)) {
            // Smart views
            item { SectionHeader("Collections") }
            item { SmartNavItem("All Samples", Icons.Default.MusicNote, Studio.primary, smartView == SmartView.ALL && selectedFolder == null && selectedSet == null, samples.size) { vm.setSmartView(SmartView.ALL); onCloseDrawer() } }
            item { SmartNavItem("Favorites", Icons.Default.Star, Studio.amber, smartView == SmartView.FAVORITES, favCount) { vm.setSmartView(SmartView.FAVORITES); onCloseDrawer() } }
            item { SmartNavItem("Loops", Icons.Default.Repeat, Studio.emerald, smartView == SmartView.LOOPS, loopCount) { vm.setSmartView(SmartView.LOOPS); onCloseDrawer() } }
            item { SmartNavItem("One-Shots", Icons.Default.Adjust, Studio.primary, smartView == SmartView.ONE_SHOTS, oneShotCount) { vm.setSmartView(SmartView.ONE_SHOTS); onCloseDrawer() } }
            item { SmartNavItem("Recent", Icons.Default.AccessTime, Studio.cyan, smartView == SmartView.RECENT, recentCount) { vm.setSmartView(SmartView.RECENT); onCloseDrawer() } }

            item { Spacer(Modifier.height(12.dp)) }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionHeader("Folders")
                    Icon(Icons.Default.Add, "Add folder", tint = Studio.primaryLight,
                        modifier = Modifier.clickable { onAddFolder() })
                }
            }
            if (tree.isEmpty() && folders.isEmpty()) {
                item { Text("No folders added yet", color = Studio.textMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) }
            } else {
                items(tree) { node -> FolderTreeItem(node, selectedFolder, { p -> vm.setFolder(p); onCloseDrawer() }, { vm.removeFolder(it) }) }
            }

            item { Spacer(Modifier.height(12.dp)) }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionHeader("Sets & Playlists")
                    Icon(Icons.Default.Add, "New set", tint = Studio.primaryLight,
                        modifier = Modifier.clickable { creatingSet = !creatingSet })
                }
            }
            if (creatingSet) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicInput(Modifier.weight(1f), newSetName, { newSetName = it }, "Set name…", onEnter = {
                            if (newSetName.isNotBlank()) { vm.addSet(newSetName.trim()); newSetName = ""; creatingSet = false }
                        })
                    }
                }
            }
            if (sets.isEmpty() && !creatingSet) {
                item { Text("No sets created", color = Studio.textMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) }
            } else {
                items(sets) { set ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
                            .background(if (selectedSet == set.id) Studio.bgActive else Color.Transparent, RoundedCornerShape(4.dp))
                            .clickable { vm.setSet(set.id); onCloseDrawer() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Folder, null, tint = set.color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Studio.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(set.name, Modifier.weight(1f), color = if (selectedSet == set.id) Studio.primaryLight else Studio.textSecondary, fontSize = 12.sp)
                        Text("${set.sampleIds.size}", color = Studio.textDim, fontSize = 10.sp)
                        Icon(Icons.Default.Delete, "delete", tint = Studio.textMuted, modifier = Modifier
                            .clickable { vm.removeSet(set.id) }
                            .padding(2.dp))
                    }
                }
            }
        }

        // Bottom actions
        Column(Modifier.fillMaxWidth().background(Studio.bgApp).padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(Modifier.weight(1f), Icons.Default.Add, "Add Folder", onAddFolder)
                Box(
                    Modifier.width(40.dp).height(34.dp).background(Studio.bgCard, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Refresh, "Rescan", tint = if (isRescanning) Studio.primary else Studio.textSecondary,
                        modifier = Modifier.clickable(enabled = !isRescanning) { vm.rescan() })
                }
            }
            scan?.let {
                Spacer(Modifier.height(8.dp))
                Text(it.message, color = Studio.textSecondary, fontSize = 10.sp, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).background(Studio.bgCard, RoundedCornerShape(2.dp))) {
                    Box(Modifier.fillMaxWidth(fraction = if (it.total > 0) (it.processed.toFloat() / it.total).coerceIn(0f, 1f) else 1f).height(3.dp).background(Studio.primary, RoundedCornerShape(2.dp)))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${folders.size} folder${if (folders.size == 1) "" else "s"}", color = Studio.textDim, fontSize = 10.sp)
                Text("${samples.size} samples total", color = Studio.textDim, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text.uppercase(), color = Studio.textDim, fontWeight = FontWeight.Bold, fontSize = 10.sp,
        modifier = Modifier.padding(horizontal = 14.dp))
}

@Composable
private fun SmartNavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, selected: Boolean, count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) Studio.bgActive else Color.Transparent, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) accent else Studio.textMuted, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.weight(1f), color = if (selected) accent else Studio.textSecondary, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 12.sp)
        Text("$count", color = Studio.textDim, fontSize = 10.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
    }
}

@Composable
private fun FolderTreeItem(node: TreeNode, selectedFolder: String?, onSelect: (String) -> Unit, onRemove: (String) -> Unit) {
    var expanded by remember { mutableStateOf(selectedFolder?.startsWith(node.path + "/") == true || selectedFolder == node.path) }
    val hasChildren = node.children.isNotEmpty()
    val isSelected = selectedFolder == node.path
    Row(
        Modifier.fillMaxWidth().clickable { onSelect(node.path) }.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasChildren) {
            Icon(if (expanded) Icons.Default.ArrowForward else Icons.Default.ChevronRight, null, tint = Studio.textMuted, modifier = Modifier.clickable { expanded = !expanded })
        } else Spacer(Modifier.width(24.dp))
        Icon(if (expanded) Icons.Default.FolderOpen else Icons.Default.Folder, null, tint = if (isSelected) Studio.primary else Studio.textMuted)
        Spacer(Modifier.width(6.dp))
        Text(node.name, color = if (isSelected) Studio.primaryLight else Studio.textSecondary, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, fontSize = 12.sp, maxLines = 1)
    }
    if (expanded) {
        node.children.values.sortedBy { it.name }.forEach { child ->
            FolderTreeItem(child, selectedFolder, onSelect, onRemove)
        }
    }
}

@Composable
private fun BasicInput(modifier: Modifier, value: String, onChange: (String) -> Unit, placeholder: String, onEnter: () -> Unit) {
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Studio.primary),
        singleLine = true,
        modifier = modifier.background(Studio.bgSurface, RoundedCornerShape(4.dp)).padding(8.dp)
    )
}

@Composable
private fun ActionButton(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier
            .height(34.dp)
            .background(Studio.bgCard, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = Studio.primaryLight, modifier = Modifier.width(14.dp).height(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Studio.primaryLight, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}
