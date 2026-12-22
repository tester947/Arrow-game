package com.arrowescape.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.engine.Campaign
import com.arrowescape.engine.Difficulty
import com.arrowescape.game.R
import com.arrowescape.game.data.db.LevelProgressEntity
import com.arrowescape.game.data.db.PlayerStatsEntity
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.SimpleTopBar
import com.arrowescape.game.ui.components.formatTime
import com.arrowescape.game.ui.theme.Gold

data class Achievement(val titleRes: Int, val unlocked: Boolean, val tag: String)

fun achievementsFor(progress: List<LevelProgressEntity>, bestDailyStreak: Int): List<Achievement> {
    val completed = progress.size
    val perfect = progress.count { it.stars == 3 }
    val expert = progress.any { Campaign.sectionFor(it.levelId).difficulty == Difficulty.EXPERT }
    return listOf(
        Achievement(R.string.achievement_first, progress.any { it.levelId == 1 }, "first"),
        Achievement(R.string.achievement_10, completed >= 10, "ten"),
        Achievement(R.string.achievement_100, completed >= 100, "hundred"),
        Achievement(R.string.achievement_500, completed >= 500, "five_hundred"),
        Achievement(R.string.achievement_1000, completed >= Campaign.totalLevels, "all"),
        Achievement(R.string.achievement_perfect_10, perfect >= 10, "perfect10"),
        Achievement(R.string.achievement_perfect_100, perfect >= 100, "perfect100"),
        Achievement(R.string.achievement_daily_3, bestDailyStreak >= 3, "daily3"),
        Achievement(R.string.achievement_daily_7, bestDailyStreak >= 7, "daily7"),
        Achievement(R.string.achievement_expert, expert, "expert"),
    )
}

/** Longest run of consecutive days in [days]. */
fun bestStreak(days: List<Long>): Int {
    val sorted = days.toSortedSet()
    var best = 0
    var run = 0
    var prev = Long.MIN_VALUE
    for (d in sorted) {
        run = if (d == prev + 1) run + 1 else 1
        best = maxOf(best, run)
        prev = d
    }
    return best
}

/** Screen 13: completed levels, total moves, best time, stars, achievements and statistics. */
@Composable
fun ProfileScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val progress by container.progress.progress.collectAsStateWithLifecycle(emptyList())
    val stats by container.progress.stats.collectAsStateWithLifecycle(PlayerStatsEntity())
    val daily by container.progress.dailyHistory.collectAsStateWithLifecycle(emptyList())
    val streak = bestStreak(daily.map { it.epochDay })
    val bestTime = progress.minOfOrNull { it.bestTimeMs }

    val rows = listOf(
        Triple(R.string.stat_completed, "${progress.size} / ${container.levels.levelCount}", "stat_completed"),
        Triple(R.string.stat_stars, progress.sumOf { it.stars }.toString(), "stat_stars"),
        Triple(R.string.stat_perfect, progress.count { it.stars == 3 }.toString(), "stat_perfect"),
        Triple(R.string.stat_moves, stats.totalMoves.toString(), "stat_moves"),
        Triple(R.string.stat_best_time, bestTime?.let { formatTime(it) } ?: stringResource(R.string.none), "stat_best_time"),
        Triple(R.string.stat_play_time, formatTime(stats.totalPlayTimeMs), "stat_play_time"),
        Triple(R.string.stat_mistakes, stats.totalMistakes.toString(), "stat_mistakes"),
        Triple(R.string.stat_hints, stats.hintsUsed.toString(), "stat_hints"),
        Triple(R.string.stat_daily, daily.size.toString(), "stat_daily"),
    )
    val achievements = achievementsFor(progress, streak)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("profile_screen")) {
        SimpleTopBar(stringResource(R.string.profile), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(stringResource(R.string.stats), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.forEach { (label, value, tag) ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(stringResource(label), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(value, fontWeight = FontWeight.Bold, modifier = Modifier.testTag(tag))
                            }
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.achievements), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(achievements, key = { it.tag }) { a ->
                Row(Modifier.fillMaxWidth().testTag("achievement_${a.tag}_${if (a.unlocked) "unlocked" else "locked"}"), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (a.unlocked) Icons.Filled.EmojiEvents else Icons.Outlined.Lock, null, tint = if (a.unlocked) Gold else Color.Gray)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(a.titleRes), color = if (a.unlocked) MaterialTheme.colorScheme.onSurface else Color.Gray)
                }
            }
        }
    }
}
