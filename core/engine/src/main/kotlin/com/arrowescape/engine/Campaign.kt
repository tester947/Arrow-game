package com.arrowescape.engine

/**
 * Campaign layout: which level ids belong to which difficulty, board size and generator settings.
 * Shared by the offline catalogue generator and the app so both agree on the progression.
 */
object Campaign {
    data class Section(
        val difficulty: Difficulty,
        val firstLevel: Int,
        val lastLevel: Int,
        val boardSize: Int,
        val minLength: Int,
        val maxLength: Int,
        val fillStart: Double,
        val fillEnd: Double,
        val densify: Int,
    ) {
        val levels: IntRange get() = firstLevel..lastLevel
        val count: Int get() = lastLevel - firstLevel + 1
    }

    val sections: List<Section> = listOf(
        Section(Difficulty.BEGINNER, 1, 100, 8, 2, 3, 0.35, 0.60, 0),
        Section(Difficulty.EASY, 101, 300, 9, 2, 4, 0.55, 0.72, 60),
        Section(Difficulty.MEDIUM, 301, 550, 10, 2, 4, 0.65, 0.80, 150),
        Section(Difficulty.HARD, 551, 800, 11, 2, 5, 0.72, 0.86, 300),
        Section(Difficulty.EXPERT, 801, 1000, 12, 2, 6, 0.78, 0.92, 500),
    )

    val totalLevels: Int get() = sections.last().lastLevel

    fun sectionFor(levelId: Int): Section =
        sections.firstOrNull { levelId in it.levels } ?: sections.last()

    fun configFor(levelId: Int): GeneratorConfig {
        val s = sectionFor(levelId)
        val t = if (s.count <= 1) 1.0 else (levelId - s.firstLevel).toDouble() / (s.count - 1)
        return GeneratorConfig(
            boardSize = s.boardSize,
            minLength = s.minLength,
            maxLength = s.maxLength,
            targetFill = s.fillStart + (s.fillEnd - s.fillStart) * t,
            tangleBias = 0.3 + 1.2 * t,
            densifyAttempts = (s.densify * (0.5 + 0.5 * t)).toInt(),
        )
    }

    /** Deterministic seed for a campaign level so the catalogue can be regenerated bit-for-bit. */
    fun seedFor(levelId: Int, generatorVersion: Int = PuzzleGenerator.GENERATOR_VERSION): Long =
        levelId * 104_729L + generatorVersion * 1_000_000_007L

    fun fileFor(levelId: Int): String = "${sectionFor(levelId).difficulty.folder}/level_%04d.json".format(levelId)

    /** Daily challenge: generated on-device from the date, validated by the solver before it is playable. */
    fun dailyConfig(epochDay: Long): GeneratorConfig {
        val size = 9 + (epochDay % 3).toInt() // 9, 10 or 11
        return GeneratorConfig(boardSize = size, minLength = 2, maxLength = 5, targetFill = 0.78, tangleBias = 1.0, densifyAttempts = 250)
    }

    fun dailySeed(epochDay: Long): Long = epochDay * 2_654_435_761L + 17

    /** A tiny hand-made board used by the onboarding tutorial. */
    val tutorial: Puzzle = Puzzle(
        id = 0,
        generatorVersion = PuzzleGenerator.GENERATOR_VERSION,
        boardSize = 5,
        difficulty = Difficulty.TUTORIAL,
        seed = 0,
        arrows = listOf(
            Arrow(1, 1, 4, Direction.RIGHT, 2), // on the right edge: escapes immediately
            Arrow(2, 3, 1, Direction.UP, 2), // path crosses arrow 3, so it must wait
            Arrow(3, 1, 1, Direction.RIGHT, 2), // path crosses arrow 1, so it must wait
        ),
    )
}
