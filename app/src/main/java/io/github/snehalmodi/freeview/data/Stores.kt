package io.github.snehalmodi.freeview.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A key typed in the app, or else the one this copy was built with. */
class KeyStore(private val prefs: SharedPreferences, private val name: String, builtInKey: String) {
    private val state = MutableStateFlow(prefs.getString(name, null) ?: builtInKey)
    val key: StateFlow<String> = state.asStateFlow()

    fun save(key: String) {
        prefs.edit { putString(name, key) }
        state.value = key
    }
}

/** Saved titles, newest first. Kept only on this phone. */
class Watchlist(private val prefs: SharedPreferences) {
    private val state = MutableStateFlow(load())
    val items: StateFlow<List<Title>> = state.asStateFlow()

    fun toggle(title: Title) {
        val current = state.value
        val updated = if (current.any { it.key == title.key }) {
            current.filterNot { it.key == title.key }
        } else {
            listOf(title) + current
        }
        prefs.edit { putString(NAME, AppJson.encodeToString(updated)) }
        state.value = updated
    }

    private fun load(): List<Title> {
        val saved = prefs.getString(NAME, null) ?: return emptyList()
        return runCatching { AppJson.decodeFromString<List<Title>>(saved) }.getOrDefault(emptyList())
    }

    private companion object {
        const val NAME = "watchlist"
    }
}

/** Remembers where you stopped in each free film. */
class Playback(private val prefs: SharedPreferences) {
    fun position(tmdbId: Int): Long = prefs.getLong("position_$tmdbId", 0)
    fun save(tmdbId: Int, position: Long) = prefs.edit { putLong("position_$tmdbId", position) }
}
