package com.pdfmaster.docs.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pdfmaster.core.domain.AppJson
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer

private val Context.store by preferencesDataStore("settings", ReplaceFileCorruptionHandler { emptyPreferences() })

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val favouritesKey = stringSetPreferencesKey("favourite_tools")
    private val foldedKey = stringSetPreferencesKey("folded_families")
    private val gridKey = booleanPreferencesKey("files_grid")
    private val paperKey = stringPreferencesKey("default_paper")
    private val unitKey = stringPreferencesKey("default_unit")
    private val colorKey = stringPreferencesKey("color_theme")
    private val customKey = stringPreferencesKey("custom_theme")
    private val solidKey = booleanPreferencesKey("solid_surfaces")
    private val noticeKey = booleanPreferencesKey("notice_asked")
    private val doneKey = intPreferencesKey("finished_since_ad")
    private val adKey = longPreferencesKey("last_full_screen_ad")

    /** How the app looks. Values that can't be read fall back to the default instead of failing. */
    val look: Flow<Look> = context.store.data.map { p ->
        Look(
            ThemeMode.entries.firstOrNull { it.name == p[themeKey] } ?: ThemeMode.SYSTEM,
            ColorTheme.entries.firstOrNull { it.name == p[colorKey] } ?: ColorTheme.CLASSIC,
            p[customKey]?.let { runCatching { AppJson.decodeFromString(CustomColors.serializer(), it) }.getOrNull() } ?: CustomColors(),
            p[solidKey] ?: false,
        )
    }.distinctUntilChanged()
    val favouriteTools: Flow<Set<String>> = context.store.data.map { it[favouritesKey] ?: emptySet() }

    /** Tool families folded away on Home. */
    val foldedFamilies: Flow<Set<String>> = context.store.data.map { it[foldedKey] ?: emptySet() }
    val filesAsGrid: Flow<Boolean> = context.store.data.map { it[gridKey] ?: true }
    /** Paper and unit chosen by the user, or null to follow the region. */
    val defaultPaper: Flow<String?> = context.store.data.map { it[paperKey] }
    val defaultUnit: Flow<String?> = context.store.data.map { it[unitKey] }

    suspend fun setFolded(family: String, folded: Boolean) = context.store.edit { p -> p[foldedKey] = (p[foldedKey] ?: emptySet()).let { if (folded) it + family else it - family } }.let { }
    suspend fun setFilesAsGrid(grid: Boolean) = context.store.edit { it[gridKey] = grid }.let { }

    /** A new default has to win over the paper each layout tool remembers from its last use. */
    suspend fun setDefaultPaper(id: String?) = context.store.edit { p ->
        if (id == null) p.remove(paperKey) else p[paperKey] = id
        for (k in listOf("nup", "layout", "booklet", "cards")) p.remove(stringPreferencesKey("tool_$k"))
    }.let { }
    suspend fun setDefaultUnit(unit: String?) = context.store.edit { p -> if (unit == null) p.remove(unitKey) else p[unitKey] = unit }.let { }

    /** Saves mode, color theme and custom colors in one step. */
    suspend fun setLook(l: Look) = context.store.edit { it[themeKey] = l.mode.name; it[colorKey] = l.theme.name; it[customKey] = AppJson.encodeToString(CustomColors.serializer(), l.custom) }.let { }
    suspend fun setTheme(m: ThemeMode) = context.store.edit { it[themeKey] = m.name }.let { }
    suspend fun setSolidSurfaces(on: Boolean) = context.store.edit { it[solidKey] = on }.let { }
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
    /** Whether the user has already answered the question about notifications. It is asked once. */
    val noticeAsked: Flow<Boolean> = context.store.data.map { it[noticeKey] ?: false }
    suspend fun setNoticeAsked() = context.store.edit { it[noticeKey] = true }.let { }

    suspend fun countFinished() = context.store.edit { it[doneKey] = (it[doneKey] ?: 0) + 1 }.let { }
    suspend fun adShown(at: Long) = context.store.edit { it[doneKey] = 0; it[adKey] = at }.let { }
}
