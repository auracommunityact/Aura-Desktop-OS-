package com.example.win10.manager

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.Win10AppId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

private val Context.win10StartStore by preferencesDataStore(name = "win10_start_menu")

class StartMenuManager(private val context: Context) {
    private val keyPinnedTiles = stringPreferencesKey("start_tiles_csv")
    private val keyRecentApps = stringPreferencesKey("recent_apps_csv")

    private val _pinnedTiles = MutableStateFlow(
        ApplicationRegistry.allApps.filter { it.isStartTileDefault }.map { it.appId }
    )
    val pinnedTiles: StateFlow<List<Win10AppId>> = _pinnedTiles.asStateFlow()

    private val _frequentApps = MutableStateFlow(
        listOf(
            Win10AppId.VEYRA_BROWSER,
            Win10AppId.FILE_EXPLORER,
            Win10AppId.NOTEPAD,
            Win10AppId.SETTINGS
        )
    )
    val frequentApps: StateFlow<List<Win10AppId>> = _frequentApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    suspend fun initialize() {
        val prefs = context.win10StartStore.data.first()
        prefs[keyPinnedTiles]?.let { csv ->
            val parsed = csv.split(",").mapNotNull { t -> Win10AppId.entries.firstOrNull { it.name == t.trim() } }
            if (parsed.isNotEmpty()) _pinnedTiles.value = parsed
        }
        prefs[keyRecentApps]?.let { csv ->
            val parsed = csv.split(",").mapNotNull { t -> Win10AppId.entries.firstOrNull { it.name == t.trim() } }
            if (parsed.isNotEmpty()) _frequentApps.value = parsed
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    suspend fun recordAppLaunch(appId: Win10AppId) {
        val next = (listOf(appId) + _frequentApps.value.filterNot { it == appId }).take(6)
        _frequentApps.value = next
        context.win10StartStore.edit { prefs ->
            prefs[keyRecentApps] = next.joinToString(",") { it.name }
        }
    }

    suspend fun togglePinTile(appId: Win10AppId) {
        val current = _pinnedTiles.value
        val updated = if (appId in current) current.filterNot { it == appId } else current + appId
        _pinnedTiles.value = updated
        context.win10StartStore.edit { prefs ->
            prefs[keyPinnedTiles] = updated.joinToString(",") { it.name }
        }
    }

    fun isTilePinned(appId: Win10AppId): Boolean = appId in _pinnedTiles.value
}
