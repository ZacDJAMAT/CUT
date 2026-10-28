package com.saturne.cut

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.saturne.cut.ui.screens.CardGalleryScreen
import com.saturne.cut.ui.theme.CUTTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CUTTheme() {
                CardGalleryScreen()
            }
        }
    }
}