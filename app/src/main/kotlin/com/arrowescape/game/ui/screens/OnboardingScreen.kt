package com.arrowescape.game.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.engine.Arrow
import com.arrowescape.engine.Campaign
import com.arrowescape.engine.Difficulty
import com.arrowescape.engine.Direction
import com.arrowescape.engine.GameSession
import com.arrowescape.engine.GameStatus
import com.arrowescape.engine.Puzzle
import com.arrowescape.engine.TapResult
import com.arrowescape.game.R
import com.arrowescape.game.audio.Sfx
import com.arrowescape.game.data.Settings
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.BoardEvent
import com.arrowescape.game.ui.components.BoardEventType
import com.arrowescape.game.ui.components.GameBoard
import com.arrowescape.game.ui.game.ToggleRow
import com.arrowescape.game.ui.theme.BoardThemes
import com.arrowescape.game.ui.theme.Success
import com.arrowescape.game.util.onMain
import kotlinx.coroutines.launch

/** Screen 2: how to play, movement demo, interactive tutorial level, sound/vibration preferences, skip. */
@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { 4 })
    val settings by container.settings.settings.collectAsStateWithLifecycle(Settings())
    var tutorialDone by remember { mutableStateOf(false) }

    fun finish() = scope.launch {
        container.settings.setOnboardingDone(true)
        onMain(onFinished)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp).testTag("onboarding_screen")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { finish() }, modifier = Modifier.testTag("skip_tutorial")) { Text(stringResource(R.string.skip)) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f), userScrollEnabled = true) { page ->
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                when (page) {
                    0 -> Page(R.string.onboarding_how_title, R.string.onboarding_how_body, "onboarding_page_how") {
                        StaticBoard(Campaign.tutorial)
                    }
                    1 -> Page(R.string.onboarding_demo_title, R.string.onboarding_demo_body, "onboarding_page_demo") { DemoBoard() }
                    2 -> Page(R.string.onboarding_tutorial_title, R.string.onboarding_tutorial_body, "onboarding_page_tutorial") {
                        TutorialBoard(onCleared = { tutorialDone = true })
                        if (tutorialDone) {
                            Text(stringResource(R.string.onboarding_tutorial_done), color = Success, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("tutorial_done"))
                        }
                    }
                    else -> Page(R.string.onboarding_prefs_title, R.string.onboarding_prefs_body, "onboarding_page_prefs") {
                        Column(Modifier.widthIn(max = 360.dp)) {
                            ToggleRow(stringResource(R.string.sound), settings.sfxOn, "onboarding_sound_toggle") { on ->
                                scope.launch { container.settings.setSfx(on); container.settings.setMusic(on) }
                            }
                            ToggleRow(stringResource(R.string.vibration), settings.vibrationOn, "onboarding_vibration_toggle") { on ->
                                scope.launch { container.settings.setVibration(on) }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(4) { i ->
                Box(
                    Modifier.padding(4.dp).size(8.dp).background(
                        if (pager.currentPage == i) MaterialTheme.colorScheme.primary else Color.Gray,
                        CircleShape,
                    ),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (pager.currentPage < 3) {
            Button(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, Modifier.fillMaxWidth().testTag("onboarding_next")) {
                Text(stringResource(R.string.next))
            }
        } else {
            Button(onClick = { finish() }, Modifier.fillMaxWidth().testTag("onboarding_start")) { Text(stringResource(R.string.start_playing)) }
        }
    }
}

@Composable
private fun Page(title: Int, body: Int, tag: String, content: @Composable () -> Unit) {
    Column(Modifier.testTag(tag), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(body), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
private fun StaticBoard(p: Puzzle) {
    GameBoard(p, p.arrows.map { it.id }.toSet(), BoardThemes.all.first(), null, null, enabled = false, onArrowTap = {}, modifier = Modifier.widthIn(max = 260.dp))
}

/** Loops a free arrow escaping and a blocked arrow bumping. */
@Composable
private fun DemoBoard() {
    val demo = remember {
        Puzzle(
            0, 1, 4, Difficulty.TUTORIAL, 0,
            listOf(Arrow(1, 1, 3, Direction.RIGHT, 2), Arrow(2, 3, 2, Direction.UP, 2), Arrow(3, 1, 1, Direction.RIGHT, 2)),
        )
    }
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 4f, infiniteRepeatable(tween(4000), RepeatMode.Restart), label = "demoT",
    )
    val phase = t.toInt()
    val remaining = if (phase in 1..2) setOf(2, 3) else setOf(1, 2, 3)
    val event = when (phase) {
        0 -> BoardEvent(1, BoardEventType.BLOCKED, 3, 1)
        1 -> BoardEvent(2, BoardEventType.ESCAPED, 1)
        else -> null
    }
    GameBoard(demo, remaining, BoardThemes.all.first(), if (phase == 3) 1 else null, event, enabled = false, onArrowTap = {}, modifier = Modifier.widthIn(max = 220.dp).testTag("demo_board"))
}

@Composable
private fun TutorialBoard(onCleared: () -> Unit) {
    val container = LocalAppContainer.current
    val session = remember { GameSession(Campaign.tutorial, maxMistakes = Int.MAX_VALUE) }
    var remaining by remember { mutableStateOf(session.state.remaining) }
    var event by remember { mutableStateOf<BoardEvent?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    val hint = if (session.status == GameStatus.PLAYING) session.hint(consume = false)?.arrowId else null
    GameBoard(
        puzzle = Campaign.tutorial,
        remaining = remaining,
        theme = BoardThemes.all.first(),
        hintArrowId = hint,
        event = event,
        enabled = session.status == GameStatus.PLAYING,
        onArrowTap = { id ->
            when (val r = session.tap(id)) {
                is TapResult.Escaped -> { container.sounds.play(Sfx.ESCAPE); event = BoardEvent(++seq, BoardEventType.ESCAPED, id) }
                is TapResult.Blocked -> { container.sounds.play(Sfx.BLOCKED); event = BoardEvent(++seq, BoardEventType.BLOCKED, id, r.blockerId) }
                TapResult.Ignored -> Unit
            }
            remaining = session.state.remaining
            if (session.status == GameStatus.WON) onCleared()
        },
        modifier = Modifier.widthIn(max = 260.dp).testTag("tutorial_board"),
    )
}
