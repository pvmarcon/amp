package com.pvmarcon.amp.ui.navigation

import androidx.compose.runtime.compositionLocalOf

data class TabReselectSignal(
    val route: String = "",
    val tick: Int = 0
)

val LocalTabReselectSignal = compositionLocalOf { TabReselectSignal() }
