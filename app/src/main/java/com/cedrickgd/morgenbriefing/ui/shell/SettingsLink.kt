package com.cedrickgd.morgenbriefing.ui.shell

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** A place in the settings that another screen can send the user to. */
enum class SettingsTarget {
    /** The "Wetter" page, with the picker for the home place open. */
    HOME_PLACE,

    /** The "Deine Themen" page (custom topics live there too). */
    TOPICS,

    /** The "Quellen" page (feeds per topic, own feeds). */
    SOURCES,

    /** The "Wetter" page at the switches for the weather blocks of "Heute" (day curve, clothing, warnings). */
    WEATHER_BLOCKS,
}

/**
 * Deep links into the settings: a screen asks for a [SettingsTarget], and the navigation host
 * opens the page of its settings category over that screen, at the right spot (scrolled to the
 * switches, or with the matching sheet open). Back returns to the screen. Provided by the shell via
 * [LocalSettingsLink]; the default instance keeps screens working in isolation (previews).
 */
@Stable
class SettingsLink {
    /** The target still to be shown, if any. */
    var pending by mutableStateOf<SettingsTarget?>(null)
        private set

    fun request(target: SettingsTarget) {
        pending = target
    }

    /** Called by the settings page once it acted on [target]. */
    fun consume(target: SettingsTarget) {
        if (pending == target) pending = null
    }
}

val LocalSettingsLink = staticCompositionLocalOf { SettingsLink() }
