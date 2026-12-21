package com.arrowescape.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.engine.Campaign
import com.arrowescape.game.R
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.SimpleTopBar
import com.arrowescape.game.ui.components.StarRow
import com.arrowescape.game.ui.components.formatTime
import com.arrowescape.game.ui.theme.Gold
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Screen 11: today's puzzle, streak, reward and history. Generated offline from the date. */
@Composable
fun DailyScreen(onBack: () -> Unit, onPlay: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val history by container.progress.dailyHistory.collectAsStateWithLifecycle(emptyList())
    val today = container.today()
    var streak by remember { mutableIntStateOf(0) }
    LaunchedEffect(history) { streak = container.progress.dailyStreak(today) }
    val todayRecord = history.firstOrNull { it.epochDay == today }
    val size = Campaign.dailyConfig(today).boardSize
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("daily_screen")) {
        SimpleTopBar(stringResource(R.string.daily_challenge), onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text(stringResource(R.string.daily_today), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(LocalDate.ofEpochDay(today).format(fmt), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.daily_board, size, ProgressRepository.dailyRewardCoins(streak + if (todayRecord == null) 1 else 0)),
                            modifier = Modifier.testTag("daily_reward_info"),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocalFireDepartment, null, tint = Gold)
                            Text(stringResource(R.string.daily_streak, streak), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("daily_streak"))
                        }
                        Spacer(Modifier.height(12.dp))
                        if (todayRecord != null) {
                            Text(
                                stringResource(R.string.daily_completed_today, todayRecord.stars, formatTime(todayRecord.timeMs)),
                                modifier = Modifier.testTag("daily_completed"),
                            )
                        }
                        Button(onClick = { onPlay(today) }, Modifier.fillMaxWidth().testTag("play_daily")) {
                            Text(stringResource(if (todayRecord == null) R.string.daily_play else R.string.replay))
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.daily_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (history.isEmpty()) {
                item { Text(stringResource(R.string.daily_history_empty), modifier = Modifier.testTag("daily_history_empty")) }
            }
            items(history, key = { it.epochDay }) { d ->
                Row(Modifier.fillMaxWidth().testTag("daily_history_${d.epochDay}"), verticalAlignment = Alignment.CenterVertically) {
                    Text(LocalDate.ofEpochDay(d.epochDay).format(fmt), Modifier.weight(1f))
                    StarRow(d.stars)
                    Spacer(Modifier.padding(4.dp))
                    Text(formatTime(d.timeMs))
                    Spacer(Modifier.padding(4.dp))
                    Text("+${d.coinsEarned}", color = Gold)
                }
            }
        }
    }
}
