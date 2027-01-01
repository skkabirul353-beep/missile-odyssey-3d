package com.pdfmaster.docs.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pdfmaster.core.domain.AppJson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val Context.store by preferencesDataStore("settings", ReplaceFileCorruptionHandler { emptyPreferences() })

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val favouritesKey = stringSetPreferencesKey("favourite_tools")
    private val doneKey = intPreferencesKey("finished_since_ad")
    private val adKey = longPreferencesKey("last_full_screen_ad")

    val theme: Flow<ThemeMode> = context.store.data.map { p -> ThemeMode.entries.firstOrNull { it.name == p[themeKey] } ?: ThemeMode.SYSTEM }
    val favouriteTools: Flow<Set<String>> = context.store.data.map { it[favouritesKey] ?: emptySet() }

    suspend fun setTheme(m: ThemeMode) = context.store.edit { it[themeKey] = m.name }.let { }
    suspend fun toggleFavourite(tool: String) = context.store.edit { p ->
        val s = p[favouritesKey] ?: emptySet()
        p[favouritesKey] = if (tool in s) s - tool else s + tool
    }.let { }

    /** Last used options of a tool, or null when there are none or their format changed. */
    suspend fun <T> recall(tool: String, serializer: KSerializer<T>): T? =
        context.store.data.first()[stringPreferencesKey("tool_$tool")]?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() }

    suspend fun <T> remember(tool: String, serializer: KSerializer<T>, value: T) =
        context.store.edit { it[stringPreferencesKey("tool_$tool")] = AppJson.encodeToString(serializer, value) }.let { }

    suspend fun adState(): Pair<Int, Long> = context.store.data.first().let { (it[doneKey] ?: 0) to (it[adKey] ?: 0L) }
    suspend fun countFinished() = context.store.edit { it[doneKey] = (it[doneKey] ?: 0) + 1 }.let { }
    suspend fun adShown(at: Long) = context.store.edit { it[doneKey] = 0; it[adKey] = at }.let { }
}
