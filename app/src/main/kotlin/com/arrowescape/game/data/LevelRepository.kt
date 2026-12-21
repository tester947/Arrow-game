package com.arrowescape.game.data

import android.content.res.AssetManager
import com.arrowescape.engine.Campaign
import com.arrowescape.engine.Difficulty
import com.arrowescape.engine.LevelCatalogue
import com.arrowescape.engine.Puzzle
import com.arrowescape.engine.PuzzleGenerator
import com.arrowescape.engine.PuzzleVerifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Loads verified campaign levels from assets and builds daily challenges offline. */
class LevelRepository(private val assets: AssetManager) {
    private val catalogue = LevelCatalogue { path -> assets.open("$DIR/$path").bufferedReader().use { it.readText() } }
    private val cache = ConcurrentHashMap<Int, Puzzle>()
    private val dailyCache = ConcurrentHashMap<Long, Puzzle>()

    val levelCount: Int get() = catalogue.levelCount

    suspend fun level(id: Int): Puzzle = withContext(Dispatchers.IO) {
        cache.getOrPut(id) { catalogue.load(id) }
    }

    /** Generated on-device from the date; the generator solves and replays it before returning. */
    suspend fun daily(epochDay: Long): Puzzle = withContext(Dispatchers.Default) {
        dailyCache.getOrPut(epochDay) {
            PuzzleGenerator().generate(
                id = epochDay.toInt(),
                difficulty = Difficulty.DAILY,
                seed = Campaign.dailySeed(epochDay),
                config = Campaign.dailyConfig(epochDay),
            )
        }
    }

    /**
     * Splash-screen asset validation: manifest present, expected level count,
     * first/last levels load and are structurally valid. The full solve-and-replay
     * check runs in CI on every build (LevelIntegrityTest) so startup stays fast.
     */
    suspend fun validateAssets(expectedCount: Int): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val m = catalogue.manifest
            if (m.levels.size < expectedCount) return@runCatching false
            listOf(m.levels.first().id, m.levels[m.levels.size / 2].id, m.levels.last().id).all { id ->
                PuzzleVerifier.isStructurallyValid(level(id))
            }
        }.getOrDefault(false)
    }

    companion object {
        const val DIR = "levels"
    }
}
