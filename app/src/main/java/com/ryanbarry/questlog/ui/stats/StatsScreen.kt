package com.ryanbarry.questlog.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.ui.common.StatItem
import com.ryanbarry.questlog.ui.common.StatusBadge
import com.ryanbarry.questlog.ui.common.formatPlayTime
import java.util.Locale

@Composable
fun StatsRoute(
    viewModel: StatsViewModel,
    onBack: () -> Unit,
    extraContent: @Composable () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(uiState, onBack, extraContent)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    uiState: StatsUiState,
    onBack: () -> Unit,
    extraContent: @Composable () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stats") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        val stats = uiState.stats
        if (uiState.isLoading || stats == null) {
            Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // FlowRow wraps the cards: one or two per row in portrait, a single row in landscape.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Games", stats.totalGames.toString())
                StatCard("Time played", formatPlayTime(stats.totalMinutes))
                StatCard("Average rating", stats.averageRating?.let { String.format(Locale.getDefault(), "%.1f ★", it) } ?: "–")
                StatCard("Completion rate", stats.completionRate?.let { "$it%" } ?: "–")
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("By status", style = MaterialTheme.typography.titleMedium)
                    GameStatus.entries.forEach { status ->
                        val count = stats.countByStatus.getValue(status)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(status)
                                Text("$count", style = MaterialTheme.typography.bodyMedium)
                            }
                            LinearProgressIndicator(
                                progress = { if (stats.totalGames == 0) 0f else count / stats.totalGames.toFloat() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            stats.mostPlayed?.let { top ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Most played", style = MaterialTheme.typography.titleMedium)
                        Text(top.game.title, style = MaterialTheme.typography.headlineSmall)
                        Text(formatPlayTime(top.totalMinutes), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            extraContent()
        }
    }
}

@Composable
private fun StatCard(label: String, value: String) {
    Card(Modifier.widthIn(min = 150.dp)) {
        StatItem(label, value, Modifier.padding(16.dp))
    }
}
