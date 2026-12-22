package com.arrowescape.game.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.arrowescape.engine.BoardState
import com.arrowescape.engine.Puzzle
import com.arrowescape.engine.PuzzleSolver
import com.arrowescape.game.MainActivity
import com.arrowescape.game.TestContainer
import com.arrowescape.game.TestApp
import kotlinx.coroutines.runBlocking
import org.junit.Rule

/** Shared helpers for full-app Compose tests running on Robolectric (JVM, every CI push). */
abstract class AppTestBase {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    val container: TestContainer get() = (rule.activity.application as TestApp).container as TestContainer

    fun waitFor(tag: String, timeoutMs: Long = 15_000) {
        rule.waitUntil(timeoutMs) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    fun waitGone(tag: String, timeoutMs: Long = 10_000) {
        rule.waitUntil(timeoutMs) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }
    }

    fun node(tag: String): SemanticsNodeInteraction = rule.onNodeWithTag(tag)

    /** Waits for the UI to catch up with a state change, e.g. after a database write. */
    fun waitForMatch(tag: String, matcher: SemanticsMatcher, timeoutMs: Long = 5_000) {
        rule.waitUntil(timeoutMs) { rule.onAllNodes(hasTestTag(tag) and matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    fun click(tag: String) {
        waitFor(tag)
        node(tag).performClick()
        rule.waitForIdle()
    }

    /** Scrolls lazy and regular scroll containers until [tag] is composed. */
    fun reveal(tag: String) {
        rule.waitForIdle()
        if (rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()) {
            val scrollables = rule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size
            for (i in 0 until scrollables) {
                runCatching { rule.onAllNodes(hasScrollAction())[i].performScrollToNode(hasTestTag(tag)) }
                if (rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()) break
            }
        }
        waitFor(tag)
        runCatching { node(tag).performScrollTo() }
    }

    fun clickScrolled(tag: String) {
        reveal(tag)
        node(tag).performClick()
        rule.waitForIdle()
    }

    /** Fresh install: splash -> onboarding -> skip -> home. */
    fun reachHome() {
        waitFor("onboarding_screen")
        click("skip_tutorial")
        waitFor("home_screen")
    }

    fun level(id: Int): Puzzle = runBlocking { container.levels.level(id) }

    fun daily(day: Long): Puzzle = runBlocking { container.levels.daily(day) }

    fun solution(p: Puzzle): List<Int> = PuzzleSolver().solve(p)!!

    /** Taps every arrow in a valid escape order, exactly like a player would. */
    fun solveOnBoard(p: Puzzle) {
        waitFor("arrow_game_board")
        for (id in solution(p)) {
            click("arrow_$id")
            waitGone("arrow_$id")
        }
    }

    /** First arrow that is blocked on the initial board, and the arrow blocking it. */
    fun blockedArrow(p: Puzzle): Pair<Int, Int> {
        val s = BoardState.initial(p)
        val id = p.arrows.first { s.blockerOf(it.id) != null }.id
        return id to s.blockerOf(id)!!
    }

    fun freeArrow(p: Puzzle): Int = BoardState.initial(p).escapableArrows().first()

    fun <T> io(block: suspend () -> T): T = runBlocking { block() }
}
