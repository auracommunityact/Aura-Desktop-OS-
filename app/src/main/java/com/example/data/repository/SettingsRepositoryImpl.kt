package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.domain.model.DesktopSettings
import com.example.domain.model.KeyboardLayout
import com.example.domain.model.ResolutionPreset
import com.example.domain.repository.SettingsRepository
import com.example.security.SecurityValidators
import com.example.ui.theme.AuraThemeMode
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.auraSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_desktop_settings"
)

class SettingsRepositoryImpl(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : SettingsRepository {

    private object Keys {
        val SERVER_API_URL = stringPreferencesKey("server_api_url")
        val RESOLUTION_PRESET = stringPreferencesKey("resolution_preset")
        val FULLSCREEN_PREFERRED = booleanPreferencesKey("fullscreen_preferred")
        val TOUCHPAD_SENSITIVITY = doublePreferencesKey("touchpad_sensitivity")
        val POINTER_SPEED = doublePreferencesKey("pointer_speed")
        val KEYBOARD_LAYOUT = stringPreferencesKey("keyboard_layout")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    override fun observeLocalSettings(): Flow<DesktopSettings> =
        context.auraSettingsDataStore.data.map { prefs ->
            DesktopSettings(
                id = "desktop",
                userId = auth.currentUser?.uid.orEmpty(),
                serverApiUrl = prefs[Keys.SERVER_API_URL].orEmpty(),
                resolutionPreset = prefs[Keys.RESOLUTION_PRESET] ?: ResolutionPreset.AUTO.name,
                fullscreenPreferred = prefs[Keys.FULLSCREEN_PREFERRED] ?: true,
                touchpadSensitivity = prefs[Keys.TOUCHPAD_SENSITIVITY] ?: 1.2,
                pointerSpeed = prefs[Keys.POINTER_SPEED] ?: 1.0,
                keyboardLayout = prefs[Keys.KEYBOARD_LAYOUT] ?: KeyboardLayout.US_QWERTY.name,
                autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
                themeMode = prefs[Keys.THEME_MODE] ?: AuraThemeMode.OBSIDIAN_DARK.name
            )
        }

    override fun observeSyncedSettings(userId: String): Flow<DesktopSettings?> = flow {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before observing settings.")
        check(uid == userId) { "Refusing cross-user settings read." }
        val docRef = db.collection("users").document(uid).collection("settings").document("desktop")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    val settings = snapshot.toObject(
                        DesktopSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (settings != null) {
                        persistLocal(settings)
                    }
                    settings
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    override suspend fun updateSettings(userId: String, settings: DesktopSettings): Result<Unit> {
        val trimmedUrl = settings.serverApiUrl.trim().trimEnd('/')
        if (trimmedUrl.isNotEmpty()) {
            val validation = SecurityValidators.validateHttpsApiUrl(trimmedUrl)
            if (validation.isFailure) {
                return Result.failure(validation.exceptionOrNull()!!)
            }
        }

        val sanitized = settings.copy(
            userId = userId,
            serverApiUrl = trimmedUrl.take(512),
            resolutionPreset = ResolutionPreset.fromRaw(settings.resolutionPreset).name,
            touchpadSensitivity = settings.touchpadSensitivity.coerceIn(0.5, 3.0),
            pointerSpeed = settings.pointerSpeed.coerceIn(0.5, 3.0),
            keyboardLayout = KeyboardLayout.fromRaw(settings.keyboardLayout).name,
            themeMode = AuraThemeMode.fromRaw(settings.themeMode).name
        )

        val path = "users/$userId/settings/desktop"
        return try {
            persistLocal(sanitized)
            val uid = auth.currentUser?.uid
                ?: error("User must be signed in before updating settings.")
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid).collection("settings").document("desktop")
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(sanitized.toCreateMap()).await()
            } else {
                docRef.update(
                    mapOf(
                        "serverApiUrl" to sanitized.serverApiUrl,
                        "resolutionPreset" to sanitized.resolutionPreset,
                        "fullscreenPreferred" to sanitized.fullscreenPreferred,
                        "touchpadSensitivity" to sanitized.touchpadSensitivity,
                        "pointerSpeed" to sanitized.pointerSpeed,
                        "keyboardLayout" to sanitized.keyboardLayout,
                        "autoReconnect" to sanitized.autoReconnect,
                        "themeMode" to sanitized.themeMode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun persistLocal(settings: DesktopSettings) {
        context.auraSettingsDataStore.edit { prefs ->
            prefs[Keys.SERVER_API_URL] = settings.serverApiUrl
            prefs[Keys.RESOLUTION_PRESET] = settings.resolutionPreset
            prefs[Keys.FULLSCREEN_PREFERRED] = settings.fullscreenPreferred
            prefs[Keys.TOUCHPAD_SENSITIVITY] = settings.touchpadSensitivity
            prefs[Keys.POINTER_SPEED] = settings.pointerSpeed
            prefs[Keys.KEYBOARD_LAYOUT] = settings.keyboardLayout
            prefs[Keys.AUTO_RECONNECT] = settings.autoReconnect
            prefs[Keys.THEME_MODE] = settings.themeMode
        }
    }
}
