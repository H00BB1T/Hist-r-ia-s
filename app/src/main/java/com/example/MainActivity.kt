package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.firebase.configureAppCheck
import com.example.ui.HistoriasAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent BEFORE setContent or any Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            HistoriasAppRoot()
        }
    }
}
