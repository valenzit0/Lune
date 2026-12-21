package com.demonlab.lune.stats

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private enum class StatsRange(val label: String, val millisBack: Long?) {
    TODAY("Hoy", TimeUnit.DAYS.toMillis(1)),
    WEEK("7D", TimeUnit.DAYS.toMillis(7)),
    MONTH("30D", TimeUnit.DAYS.toMillis(30)),
    YEAR("1 Año", TimeUnit.DAYS.toMillis(365)),
    ALL("Todo", null)
}

@Composable
fun WrappedScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedRange by remember { mutableStateOf(StatsRange.MONTH) }
    var summary by remember { mutableStateOf<WrappedSummary?>(null) }

    LaunchedEffect(selectedRange) {
        val sinceMs = selectedRange.millisBack?.let { System.currentTimeMillis() - it } ?: 0L
        summary = withContext(Dispatchers.IO) {
            ListeningTracker.getSummary(context, sinceMs)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Text(
                text = "Tu Wrapped",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.label) }
                    )
                }
            }
        }

        val data = summary
        if (data == null) {
            item { CircularProgressIndicator() }
        } else {
            val totalMinutes = data.totalMs / 60_000L
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Minutos escuchados", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "$totalMinutes min",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${data.totalPlays} reproducciones • ${data.uniqueTracks} temas distintos",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            if (data.topArtists.isNotEmpty()) {
                item {
                    Text(
                        text = "Top Artistas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                itemsIndexed(data.topArtists) { index, artist ->
                    StatRow(
                        rank = index + 1,
                        title = artist.label,
                        subtitle = "${artist.plays} reproducciones",
                        minutes = artist.totalMs / 60_000L
                    )
                }
            }

            if (data.topSongs.isNotEmpty()) {
                item {
                    Text(
                        text = "Top Canciones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                itemsIndexed(data.topSongs) { index, song ->
                    StatRow(
                        rank = index + 1,
                        title = song.label,
                        subtitle = song.subtitle,
                        minutes = song.totalMs / 60_000L
                    )
                }
            }

            if (data.totalPlays == 0) {
                item {
                    Text(
                        text = "Todavía no hay escuchas registradas en este periodo.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun StatRow(rank: Int, title: String, subtitle: String, minutes: Long) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("#$rank  $title", fontWeight = FontWeight.Medium)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("$minutes min", fontWeight = FontWeight.Bold)
        }
    }
}
