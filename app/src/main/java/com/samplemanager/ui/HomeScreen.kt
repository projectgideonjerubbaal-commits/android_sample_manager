package com.samplemanager.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.samplemanager.ui.components.SidebarDrawer
import com.samplemanager.ui.components.SampleScreen
import com.samplemanager.ui.components.PlayerBar
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var folderPickerOpen by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) vm.addFolder(uri)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SidebarDrawer(
                vm = vm,
                onAddFolder = { folderLauncher.launch(null) },
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        Scaffold(
            bottomBar = { PlayerBar(vm = vm, modifier = Modifier) }
        ) { padding ->
            SampleScreen(
                vm = vm,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onOpenDrawer = { scope.launch { drawerState.open() } }
            )
        }
    }
}
