package ru.rufp.weather.ui

import androidx.annotation.StringRes
import ru.rufp.weather.R

sealed class Screen(@StringRes val labelRes: Int) {
    object Now : Screen(R.string.nav_now)
    object Sources : Screen(R.string.nav_sources)
    object About : Screen(R.string.nav_about)

    companion object {
        val entries = listOf(Now, Sources, About)
    }
}
