package com.arrowescape.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arrowescape.engine.Arrow
import com.arrowescape.engine.Direction
import com.arrowescape.engine.Puzzle
import com.arrowescape.game.R
import com.arrowescape.game.ui.theme.BoardTheme
import com.arrowescape.game.ui.theme.Danger
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

enum class BoardEventType { ESCAPED, BLOCKED }

/** A one-shot board animation trigger. [seq] makes repeated taps on the same arrow re-animate. */
data class BoardEvent(val seq: Long, val type: BoardEventType, val arrowId: Int, val blockerId: Int? = null)

/**
 * Compose Canvas board. Arrows are drawn on a Canvas; each remaining arrow also gets an
 * invisible, accessible tap target covering exactly its cells (arrows never overlap), which
 * makes the board usable with TalkBack and lets UI tests tap a specific arrow by tag.
 */
@Composable
fun GameBoard(
    puzzle: Puzzle,
    remaining: Set<Int>,
    theme: BoardTheme,
    hintArrowId: Int?,
    event: BoardEvent?,
    enabled: Boolean,
    onArrowTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val n = puzzle.boardSize
    val escaping = remember(puzzle) { mutableStateMapOf<Int, Float>() }
    val shake = remember(puzzle) { mutableStateMapOf<Int, Float>() }
    val pulse by rememberInfiniteTransition(label = "hint").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "hintPulse",
    )

    LaunchedEffect(event?.seq) {
        val e = event ?: return@LaunchedEffect
        val anim = Animatable(0f)
        when (e.type) {
            BoardEventType.ESCAPED -> {
                escaping[e.arrowId] = 0f
                anim.animateTo(1f, tween(380)) { escaping[e.arrowId] = value }
                escaping.remove(e.arrowId)
            }
            BoardEventType.BLOCKED -> {
                shake[e.arrowId] = 0f
                anim.animateTo(1f, tween(320)) { shake[e.arrowId] = value }
                shake.remove(e.arrowId)
            }
        }
    }

    val boardDesc = stringResource(R.string.board_desc, n)
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val side = min(maxWidth.value, maxHeight.value).dp
        val cellDp = side / n
        Box(
            Modifier
                .size(side)
                .testTag("arrow_game_board")
                .semantics { contentDescription = boardDesc },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cell = size.minDimension / n
                drawRoundRect(theme.board, cornerRadius = CornerRadius(cell * 0.4f))
                for (r in 0 until n) for (c in 0 until n) {
                    drawCircle(theme.cell, radius = cell * 0.09f, center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell))
                }
                for (a in puzzle.arrows) {
                    val color = theme.arrows[(a.id - 1) % theme.arrows.size]
                    when {
                        a.id in remaining -> {
                            val s = shake[a.id]
                            val bump = if (s != null) sin(s * PI).toFloat() * 0.28f else 0f
                            val tint = if (s != null) Danger else color
                            if (a.id == hintArrowId) drawArrow(a, cell, theme.highlight.copy(alpha = pulse * 0.6f), 0f, 1f, glow = true)
                            if (event?.type == BoardEventType.BLOCKED && event.blockerId == a.id && shake.isNotEmpty()) {
                                drawArrow(a, cell, Danger.copy(alpha = 0.45f), 0f, 1f, glow = true)
                            }
                            drawArrow(a, cell, tint, bump, 1f)
                        }
                        a.id in escaping -> {
                            val t = escaping[a.id] ?: 1f
                            val travel = (a.escapePath(n).size + a.length + 1) * t
                            drawArrow(a, cell, color, travel, 1f - t)
                        }
                    }
                }
            }
            val up = stringResource(R.string.direction_up)
            val down = stringResource(R.string.direction_down)
            val left = stringResource(R.string.direction_left)
            val right = stringResource(R.string.direction_right)
            for (a in puzzle.arrows) {
                if (a.id !in remaining) continue
                val cells = a.cells()
                val minR = cells.minOf { it.row }
                val minC = cells.minOf { it.col }
                val rows = cells.maxOf { it.row } - minR + 1
                val cols = cells.maxOf { it.col } - minC + 1
                val dir = when (a.direction) { Direction.UP -> up; Direction.DOWN -> down; Direction.LEFT -> left; Direction.RIGHT -> right }
                val desc = if (a.id == hintArrowId) {
                    stringResource(R.string.arrow_desc_hint, dir, a.length)
                } else {
                    stringResource(R.string.arrow_desc, dir, a.length)
                }
                Box(
                    Modifier
                        .offset(cellDp * minC, cellDp * minR)
                        .size(cellDp * cols, cellDp * rows)
                        .testTag("arrow_${a.id}")
                        .semantics { contentDescription = desc }
                        .clickable(enabled = enabled, role = Role.Button) { onArrowTap(a.id) },
                )
            }
        }
    }
}

/** Draws [a] shifted [shift] cells along its direction. */
private fun DrawScope.drawArrow(a: Arrow, cell: Float, color: Color, shift: Float, alpha: Float, glow: Boolean = false) {
    if (alpha <= 0f) return
    val dx = a.direction.dCol * shift * cell
    val dy = a.direction.dRow * shift * cell
    val head = a.head
    val tail = a.cells().last()
    val hx = (head.col + 0.5f) * cell + dx
    val hy = (head.row + 0.5f) * cell + dy
    val tx = (tail.col + 0.5f) * cell + dx
    val ty = (tail.row + 0.5f) * cell + dy
    val c = color.copy(alpha = color.alpha * alpha)
    val width = if (glow) cell * 0.7f else cell * 0.3f
    // Shaft stops short of the tip so the arrowhead stays crisp.
    val ux = a.direction.dCol.toFloat()
    val uy = a.direction.dRow.toFloat()
    drawLine(c, Offset(tx - ux * cell * 0.25f, ty - uy * cell * 0.25f), Offset(hx, hy), strokeWidth = width, cap = StrokeCap.Round)
    if (glow) return
    val tip = Offset(hx + ux * cell * 0.38f, hy + uy * cell * 0.38f)
    val px = -uy
    val py = ux
    val baseX = hx - ux * cell * 0.05f
    val baseY = hy - uy * cell * 0.05f
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(baseX + px * cell * 0.34f, baseY + py * cell * 0.34f)
        lineTo(baseX - px * cell * 0.34f, baseY - py * cell * 0.34f)
        close()
    }
    drawPath(path, c)
    drawPath(path, Color.Black.copy(alpha = 0.15f * alpha), style = Stroke(width = cell * 0.02f))
}

@Suppress("unused")
private val previewSize = Size(1f, 1f)
