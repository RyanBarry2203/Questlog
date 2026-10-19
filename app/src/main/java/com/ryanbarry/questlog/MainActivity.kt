package com.ryanbarry.questlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ryanbarry.questlog.ui.navigation.QuestlogNavHost
import com.ryanbarry.questlog.ui.theme.QuestlogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the status and navigation bars; each Scaffold pads its content with the bar insets.
        enableEdgeToEdge()
        val container = (application as QuestlogApplication).container
        setContent {
            QuestlogTheme {
                QuestlogNavHost(container)
            }
        }
    }
}
