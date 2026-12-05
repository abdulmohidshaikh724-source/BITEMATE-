package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.configureAppCheck
import com.example.ui.BitemateAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before setContent or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge and render BITEMATE UI
        enableEdgeToEdge()
        setContent {
            BitemateAppRoot()
        }
    }
}
