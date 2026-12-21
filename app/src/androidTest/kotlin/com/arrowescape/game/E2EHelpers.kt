package com.arrowescape.game

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.arrowescape.engine.BoardState
import com.arrowescape.engine.Puzzle
import com.arrowescape.engine.PuzzleSolver
import kotlinx.coroutines.runBlocking

val e2eContainer: E2EContainer
    get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ArrowEscapeApp).container as E2EContainer

/** Wipes all progress and settings so each test starts like a fresh install. */
fun resetToFreshInstall() = runBlocking {
    e2eContainer.progress.deleteAll()
    e2eContainer.settings.clear()
    e2eContainer.fakeAds.rewardedMode = com.arrowescape.game.ads.FakeAdService.Mode.FILL
    e2eContainer.fakeConnectivity.forcedOnline.value = true
}

fun ComposeTestRule.waitFor(tag: String, timeoutMs: Long = 20_000) =
    waitUntil(timeoutMs) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

fun ComposeTestRule.waitGone(tag: String, timeoutMs: Long = 20_000) =
    waitUntil(timeoutMs) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }

fun ComposeTestRule.tap(tag: String) {
    waitFor(tag)
    onNodeWithTag(tag).performClick()
    waitForIdle()
}

fun ComposeTestRule.reveal(tag: String) {
    waitForIdle()
    if (onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()) {
        val n = onAllNodes(hasScrollAction()).fetchSemanticsNodes().size
        for (i in 0 until n) {
            runCatching { onAllNodes(hasScrollAction())[i].performScrollToNode(hasTestTag(tag)) }
            if (onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()) break
        }
    }
    waitFor(tag)
    runCatching { onNodeWithTag(tag).performScrollTo() }
}

fun ComposeTestRule.solve(p: Puzzle) {
    waitFor("arrow_game_board")
    for (id in PuzzleSolver().solve(p)!!) {
        tap("arrow_$id")
        waitGone("arrow_$id")
    }
}

fun level(id: Int): Puzzle = runBlocking { e2eContainer.levels.level(id) }
fun freeArrow(p: Puzzle): Int = BoardState.initial(p).escapableArrows().first()
fun blockedArrow(p: Puzzle): Int = BoardState.initial(p).let { s -> p.arrows.first { s.blockerOf(it.id) != null }.id }
fun <T> io(block: suspend () -> T): T = runBlocking { block() }
