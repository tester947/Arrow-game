package com.arrowescape.game.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Navigation and lifecycle calls after a suspend point must run on the main thread. */
suspend fun <T> onMain(block: () -> T): T = withContext(Dispatchers.Main.immediate) { block() }
