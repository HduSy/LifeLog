package com.lifelog.app.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing

/** Shared, deliberately short motion durations for the whole app. */
object LifeLogMotion {
    const val FAST_MS = 140
    const val STANDARD_MS = 220
    const val PROGRESS_MS = 320
    const val RING_MS = 680
    val Easing = FastOutSlowInEasing
}
