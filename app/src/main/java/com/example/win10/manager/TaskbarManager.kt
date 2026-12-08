package com.example.win10.manager

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.ActiveFlyout
import com.example.win10.model.Win10AppId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

private val Context.win10TaskbarStore by preferencesDataStore(name = "win10_taskbar")

class TaskbarManager(private val context: Context) {
    private val keyPinnedApps = stringPreferencesKey("pinned_apps_csv")

    private val _pinnedApps = MutableStateFlow(
        ApplicationRegistry.allApps.filter { it.isTaskbarPinnedDefault }.map { it.appId }
    )
    val pinnedApps: StateFlow<List<Win10AppId>> = _pinnedApps.asStateFlow()

    private val _activeFlyout = MutableStateFlow(ActiveFlyout.NONE)
    val activeFlyout: StateFlow<ActiveFlyout> = _activeFlyout.asStateFlow()

    suspend fun initialize() {
        val prefs = context.win10TaskbarStore.data.first()
        val csv = prefs[keyPinnedApps]
        if (!csv.isNullOrBlank()) {
            val parsed = csv.split(",")
                .mapNotNull { token -> Win10AppId.entries.firstOrNull { it.name == token.trim() } }
            if (parsed.isNotEmpty()) {
                _pinnedApps.value = parsed
            }
        }
    }

    fun toggleFlyout(flyout: ActiveFlyout) {
        _activeFlyout.value = if (_activeFlyout.value == flyout) ActiveFlyout.NONE else flyout
    }

    fun openFlyout(flyout: ActiveFlyout) {
        _activeFlyout.value = flyout
    }

    fun closeFlyouts() {
        _activeFlyout.value = ActiveFlyout.NONE
    }

    suspend fun togglePin(appId: Win10AppId) {
        val current = _pinnedApps.value
        val updated = if (appId in current) current.filterNot { it == appId } else current + appId
        _pinnedApps.value = updated
        context.win10TaskbarStore.edit { prefs ->
            prefs[keyPinnedApps] = updated.joinToString(",") { it.name }
        }
    }

    fun isPinned(appId: Win10AppId): Boolean = appId in _pinnedApps.value
}
