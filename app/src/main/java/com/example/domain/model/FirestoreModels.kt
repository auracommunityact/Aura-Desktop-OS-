package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PlanTier(val label: String) {
    COMMUNITY("Community ACT"),
    PRO("Aura Pro"),
    ENTERPRISE("Enterprise");

    companion object {
        fun fromRaw(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: COMMUNITY
    }
}

enum class ResolutionPreset(val label: String, val width: Int, val height: Int) {
    AUTO("Auto (Adaptive)", 0, 0),
    HD_720P("1280 × 720 (HD)", 1280, 720),
    FHD_1080P("1920 × 1080 (Full HD)", 1920, 1080),
    QHD_1440P("2560 × 1440 (QHD)", 2560, 1440);

    companion object {
        fun fromRaw(raw: String?): ResolutionPreset =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class KeyboardLayout(val label: String) {
    US_QWERTY("English (US QWERTY)"),
    UK_QWERTY("English (UK)"),
    DE_QWERTZ("German (QWERTZ)"),
    FR_AZERTY("French (AZERTY)"),
    ES_QWERTY("Spanish (QWERTY)");

    companion object {
        fun fromRaw(raw: String?): KeyboardLayout =
            entries.firstOrNull { it.name == raw } ?: US_QWERTY
    }
}

enum class RemoteSessionStatus {
    STARTING,
    RUNNING,
    PAUSED,
    STOPPED,
    ERROR;

    companion object {
        fun fromRaw(raw: String?): RemoteSessionStatus =
            entries.firstOrNull { it.name == raw } ?: STOPPED
    }
}

enum class TransferDirection {
    UPLOAD,
    DOWNLOAD;

    companion object {
        fun fromRaw(raw: String?): TransferDirection =
            entries.firstOrNull { it.name == raw } ?: UPLOAD
    }
}

enum class TransferStatus {
    COMPLETED,
    CANCELLED,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): TransferStatus =
            entries.firstOrNull { it.name == raw } ?: FAILED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val planTier: String = PlanTier.COMMUNITY.name,
    val storageQuotaBytes: Long = 0L,
    val storageUsedBytes: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("displayName", displayName.ifBlank { "Aura User" }.take(100))
        if (!email.isNullOrBlank()) put("email", email.take(254))
        if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(1024))
        put("planTier", PlanTier.fromRaw(planTier).name)
        put("storageQuotaBytes", storageQuotaBytes.coerceAtLeast(0L))
        put("storageUsedBytes", storageUsedBytes.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class DesktopSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val serverApiUrl: String = "",
    val resolutionPreset: String = ResolutionPreset.AUTO.name,
    val fullscreenPreferred: Boolean = true,
    val touchpadSensitivity: Double = 1.2,
    val pointerSpeed: Double = 1.0,
    val keyboardLayout: String = KeyboardLayout.US_QWERTY.name,
    val autoReconnect: Boolean = true,
    val themeMode: String = "OBSIDIAN_DARK",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "serverApiUrl" to serverApiUrl.take(512),
        "resolutionPreset" to ResolutionPreset.fromRaw(resolutionPreset).name,
        "fullscreenPreferred" to fullscreenPreferred,
        "touchpadSensitivity" to touchpadSensitivity.coerceIn(0.5, 3.0),
        "pointerSpeed" to pointerSpeed.coerceIn(0.5, 3.0),
        "keyboardLayout" to KeyboardLayout.fromRaw(keyboardLayout).name,
        "autoReconnect" to autoReconnect,
        "themeMode" to themeMode,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val remoteSessionId: String = "",
    val serverNode: String = "",
    val desktopEnv: String = "XFCE4",
    val resolution: String = "1920x1080",
    val status: String = RemoteSessionStatus.RUNNING.name,
    val lastLatencyMs: Long = 0L,
    val startedAtEpochMs: Long = 0L,
    val endedAtEpochMs: Long? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("remoteSessionId", remoteSessionId.take(128))
        put("serverNode", serverNode.ifBlank { "ubuntu-node" }.take(256))
        put("desktopEnv", desktopEnv.ifBlank { "XFCE4" }.take(64))
        put("resolution", resolution.ifBlank { "1920x1080" }.take(32))
        put("status", RemoteSessionStatus.fromRaw(status).name)
        put("lastLatencyMs", lastLatencyMs.coerceIn(0L, 60000L))
        put("startedAtEpochMs", startedAtEpochMs.coerceAtLeast(0L))
        if (endedAtEpochMs != null && endedAtEpochMs >= 0L) {
            put("endedAtEpochMs", endedAtEpochMs)
        }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TransferRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val direction: String = TransferDirection.UPLOAD.name,
    val sizeBytes: Long = 0L,
    val mimeType: String = "application/octet-stream",
    val status: String = TransferStatus.COMPLETED.name,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "fileName" to fileName.ifBlank { "file" }.take(255),
        "direction" to TransferDirection.fromRaw(direction).name,
        "sizeBytes" to sizeBytes.coerceAtLeast(0L),
        "mimeType" to mimeType.ifBlank { "application/octet-stream" }.take(128),
        "status" to TransferStatus.fromRaw(status).name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
