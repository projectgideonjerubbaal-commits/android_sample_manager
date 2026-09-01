package com.samplemanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.samplemanager.ui.MainViewModel
import com.samplemanager.ui.HomeScreen
import com.samplemanager.ui.theme.SampleManagerTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SampleManagerTheme {
                HomeScreen(vm)
            }
        }
    }
}
