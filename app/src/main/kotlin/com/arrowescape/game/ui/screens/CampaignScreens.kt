package com.arrowescape.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.engine.Campaign
import com.arrowescape.game.R
import com.arrowescape.game.data.db.LevelProgressEntity
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.SimpleTopBar
import com.arrowescape.game.ui.components.StarRow
import com.arrowescape.game.ui.game.difficultyLabel
import com.arrowescape.game.ui.theme.Gold

const val LEVELS_PER_PAGE = 50

/** Screen 4: difficulty sections, completion, stars, locked sections, continue from latest unlocked. */
@Composable
fun CampaignScreen(onBack: () -> Unit, onOpenPage: (Int) -> Unit, onPlayLevel: (Int) -> Unit) {
    val container = LocalAppContainer.current
    val progress by container.progress.progress.collectAsStateWithLifecycle(emptyList())
    val total = container.levels.levelCount
    val byId = progress.associateBy { it.levelId }
    val highestUnlocked = ((progress.maxOfOrNull { it.levelId } ?: 0) + 1).coerceAtMost(total)
    val sections = Campaign.sections.filter { it.firstLevel <= total }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("campaign_screen")) {
        SimpleTopBar(stringResource(R.string.campaign), onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(
                    stringResource(R.string.campaign_progress, progress.size, total, progress.sumOf { it.stars }),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("campaign_progress"),
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onPlayLevel(highestUnlocked) }, Modifier.fillMaxWidth().testTag("campaign_continue")) {
                    Text(stringResource(R.string.continue_level, highestUnlocked))
                }
            }
            items(sections, key = { it.difficulty.name }) { s ->
                val last = s.lastLevel.coerceAtMost(total)
                val done = (s.firstLevel..last).count { it in byId }
                val stars = (s.firstLevel..last).sumOf { byId[it]?.stars ?: 0 }
                val locked = s.firstLevel > highestUnlocked
                Card(
                    Modifier.fillMaxWidth().testTag("section_${s.difficulty.folder}").clickable(enabled = !locked) {
                        onOpenPage((maxOf(s.firstLevel, minOf(highestUnlocked, last)) - 1) / LEVELS_PER_PAGE)
                    },
                    colors = CardDefaults.cardColors(containerColor = if (locked) MaterialTheme.colorScheme.surface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(difficultyLabel(s.difficulty), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (locked) Icon(Icons.Filled.Lock, stringResource(R.string.locked))
                            else Text("$stars ★", color = Gold, fontWeight = FontWeight.Bold)
                        }
                        Text(stringResource(R.string.section_levels, s.firstLevel, last, s.boardSize), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { done.toFloat() / (last - s.firstLevel + 1) }, modifier = Modifier.fillMaxWidth())
                        if (locked) Text(stringResource(R.string.section_locked_hint, s.firstLevel - 1), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        container.ads.Banner(Modifier)
    }
}

/** Screen 5: pages of 50 levels with stars, completion, difficulty, replay and locked levels. */
@Composable
fun LevelSelectScreen(initialPage: Int, onBack: () -> Unit, onPlayLevel: (Int) -> Unit) {
    val container = LocalAppContainer.current
    val progress by container.progress.progress.collectAsStateWithLifecycle(emptyList())
    val total = container.levels.levelCount
    val pages = (total + LEVELS_PER_PAGE - 1) / LEVELS_PER_PAGE
    var page by rememberSaveable { mutableIntStateOf(initialPage.coerceIn(0, pages - 1)) }
    val byId: Map<Int, LevelProgressEntity> = progress.associateBy { it.levelId }
    val highestUnlocked = ((progress.maxOfOrNull { it.levelId } ?: 0) + 1).coerceAtMost(total)
    val first = page * LEVELS_PER_PAGE + 1
    val last = minOf(total, first + LEVELS_PER_PAGE - 1)
    val difficulties = (first..last).map { Campaign.sectionFor(it).difficulty }.distinct()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("level_select_screen")) {
        SimpleTopBar(stringResource(R.string.levels_range, first, last), onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { page-- }, enabled = page > 0, modifier = Modifier.testTag("prev_page")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_page))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.page_n, page + 1, pages), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("page_label"))
                Text(
                    difficulties.map { d -> difficultyLabel(d) }.joinToString(" · ") +
                        " · ${Campaign.sectionFor(first).boardSize}×${Campaign.sectionFor(first).boardSize}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("page_difficulty"),
                )
            }
            IconButton(onClick = { page++ }, enabled = page < pages - 1, modifier = Modifier.testTag("next_page")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_page))
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((first..last).toList(), key = { it }) { id ->
                val p = byId[id]
                val unlocked = id <= highestUnlocked
                LevelTile(id, p?.stars, unlocked, current = id == highestUnlocked && p == null) { onPlayLevel(id) }
            }
        }
        container.ads.Banner(Modifier)
    }
}

@Composable
private fun LevelTile(id: Int, stars: Int?, unlocked: Boolean, current: Boolean, onClick: () -> Unit) {
    val desc = when {
        !unlocked -> stringResource(R.string.level_locked_desc, id)
        stars != null -> stringResource(R.string.level_stars_desc, id, stars)
        else -> stringResource(R.string.level_open_desc, id)
    }
    val bg = when {
        current -> MaterialTheme.colorScheme.primary
        stars != null -> MaterialTheme.colorScheme.surfaceVariant
        unlocked -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .background(bg, RoundedCornerShape(12.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .testTag("level_tile_$id"),
        contentAlignment = Alignment.Center,
    ) {
        if (!unlocked) {
            Icon(Icons.Filled.Lock, null, Modifier.size(18.dp))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(id.toString(), fontWeight = FontWeight.Bold)
                if (stars != null) StarRow(stars, size = 10.dp)
            }
        }
    }
}
