package com.example.win10.manager

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.DesktopSessionPhase
import com.example.win10.model.LocalUserAccount
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.win10AccountStore by preferencesDataStore(name = "win10_accounts")

data class AccountUiState(
    val isLoaded: Boolean = false,
    val phase: DesktopSessionPhase = DesktopSessionPhase.OOBE_WELCOME,
    val accounts: List<LocalUserAccount> = emptyList(),
    val activeAccountId: String? = null,
    val selectedLoginAccountId: String? = null,
    val authError: String? = null
) {
    val activeAccount: LocalUserAccount?
        get() = accounts.firstOrNull { it.id == activeAccountId }

    val selectedLoginAccount: LocalUserAccount?
        get() = accounts.firstOrNull { it.id == selectedLoginAccountId } ?: accounts.firstOrNull()
}

class AccountManager(private val context: Context) {
    private val keyAccountsJson = stringPreferencesKey("accounts_json")
    private val keyLastAccountId = stringPreferencesKey("last_account_id")

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, LocalUserAccount::class.java)
    private val adapter = moshi.adapter<List<LocalUserAccount>>(listType)

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    suspend fun initialize() {
        val prefs = context.win10AccountStore.data.first()
        val accounts = prefs[keyAccountsJson]?.let { raw ->
            runCatching { adapter.fromJson(raw) }.getOrNull()
        }.orEmpty()
        val lastId = prefs[keyLastAccountId]
        val defaultSelection = accounts.firstOrNull { it.id == lastId }?.id ?: accounts.firstOrNull()?.id

        _state.value = AccountUiState(
            isLoaded = true,
            phase = if (accounts.isEmpty()) DesktopSessionPhase.OOBE_WELCOME else DesktopSessionPhase.LOCK_SCREEN,
            accounts = accounts,
            activeAccountId = null,
            selectedLoginAccountId = defaultSelection,
            authError = null
        )
    }

    fun proceedToAccountSetup() {
        _state.value = _state.value.copy(phase = DesktopSessionPhase.OOBE_CREATE_ACCOUNT, authError = null)
    }

    fun dismissLockScreen() {
        if (_state.value.accounts.isEmpty()) {
            _state.value = _state.value.copy(phase = DesktopSessionPhase.OOBE_CREATE_ACCOUNT)
        } else {
            _state.value = _state.value.copy(phase = DesktopSessionPhase.LOGIN_SCREEN, authError = null)
        }
    }

    fun selectLoginAccount(accountId: String) {
        _state.value = _state.value.copy(selectedLoginAccountId = accountId, authError = null)
    }

    fun lockDesktop() {
        _state.value = _state.value.copy(
            phase = DesktopSessionPhase.LOCK_SCREEN,
            selectedLoginAccountId = _state.value.activeAccountId ?: _state.value.selectedLoginAccountId,
            authError = null
        )
    }

    fun signOut() {
        _state.value = _state.value.copy(
            phase = DesktopSessionPhase.LOGIN_SCREEN,
            activeAccountId = null,
            authError = null
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(authError = null)
    }

    suspend fun createAccount(
        displayName: String,
        password: String,
        confirmPassword: String,
        pin: String?,
        avatarIndex: Int,
        autoSignIn: Boolean = true
    ): Result<LocalUserAccount> {
        val cleanName = displayName.trim()
        if (cleanName.length < 2) {
            val msg = "Enter a user name with at least 2 characters."
            _state.value = _state.value.copy(authError = msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        if (password.length < 4) {
            val msg = "Password must be at least 4 characters."
            _state.value = _state.value.copy(authError = msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        if (password != confirmPassword) {
            val msg = "Passwords do not match."
            _state.value = _state.value.copy(authError = msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        val cleanPin = pin?.trim().orEmpty()
        if (cleanPin.isNotEmpty() && (cleanPin.length < 4 || !cleanPin.all { it.isDigit() })) {
            val msg = "PIN must be at least 4 numeric digits."
            _state.value = _state.value.copy(authError = msg)
            return Result.failure(IllegalArgumentException(msg))
        }

        val username = cleanName.lowercase().replace(Regex("[^a-z0-9._-]"), "").ifEmpty { "user" }
        val (pwdHash, pwdSalt) = hashSecret(password)
        val pinPair = if (cleanPin.isNotEmpty()) hashSecret(cleanPin) else null

        val newAccount = LocalUserAccount(
            username = username,
            displayName = cleanName,
            avatarIndex = avatarIndex.coerceIn(0, 5),
            passwordHash = pwdHash,
            passwordSalt = pwdSalt,
            pinHash = pinPair?.first,
            pinSalt = pinPair?.second,
            isAdmin = _state.value.accounts.isEmpty()
        )
        val updatedList = _state.value.accounts + newAccount
        persistAccounts(updatedList, newAccount.id)

        _state.value = _state.value.copy(
            accounts = updatedList,
            activeAccountId = if (autoSignIn) newAccount.id else _state.value.activeAccountId,
            selectedLoginAccountId = newAccount.id,
            phase = if (autoSignIn) DesktopSessionPhase.DESKTOP else _state.value.phase,
            authError = null
        )
        return Result.success(newAccount)
    }

    suspend fun signIn(accountId: String, secret: String, usePin: Boolean): Boolean {
        val account = _state.value.accounts.firstOrNull { it.id == accountId } ?: return false
        val valid = if (usePin) {
            val hash = account.pinHash
            val salt = account.pinSalt
            hash != null && salt != null && verifySecret(secret, salt, hash)
        } else {
            verifySecret(secret, account.passwordSalt, account.passwordHash)
        }

        if (!valid) {
            _state.value = _state.value.copy(
                authError = if (usePin) "The PIN is incorrect. Try again." else "The password is incorrect. Try again."
            )
            return false
        }

        persistAccounts(_state.value.accounts, account.id)
        _state.value = _state.value.copy(
            activeAccountId = account.id,
            selectedLoginAccountId = account.id,
            phase = DesktopSessionPhase.DESKTOP,
            authError = null
        )
        return true
    }

    suspend fun updateProfile(accountId: String, newDisplayName: String, newAvatarIndex: Int): Result<Unit> {
        val cleanName = newDisplayName.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Name too short"))
        val updated = _state.value.accounts.map {
            if (it.id == accountId) it.copy(displayName = cleanName, avatarIndex = newAvatarIndex.coerceIn(0, 5))
            else it
        }
        persistAccounts(updated, _state.value.activeAccountId ?: accountId)
        _state.value = _state.value.copy(accounts = updated)
        return Result.success(Unit)
    }

    suspend fun updatePassword(accountId: String, currentPassword: String, newPassword: String): Result<Unit> {
        val account = _state.value.accounts.firstOrNull { it.id == accountId }
            ?: return Result.failure(IllegalArgumentException("Account not found"))
        if (!verifySecret(currentPassword, account.passwordSalt, account.passwordHash)) {
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        if (newPassword.length < 4) {
            return Result.failure(IllegalArgumentException("New password must be at least 4 characters."))
        }
        val (hash, salt) = hashSecret(newPassword)
        val updated = _state.value.accounts.map {
            if (it.id == accountId) it.copy(passwordHash = hash, passwordSalt = salt) else it
        }
        persistAccounts(updated, accountId)
        _state.value = _state.value.copy(accounts = updated)
        return Result.success(Unit)
    }

    suspend fun updatePin(accountId: String, newPin: String?): Result<Unit> {
        val clean = newPin?.trim().orEmpty()
        if (clean.isNotEmpty() && (clean.length < 4 || !clean.all { it.isDigit() })) {
            return Result.failure(IllegalArgumentException("PIN must be at least 4 digits."))
        }
        val pair = if (clean.isNotEmpty()) hashSecret(clean) else null
        val updated = _state.value.accounts.map {
            if (it.id == accountId) it.copy(pinHash = pair?.first, pinSalt = pair?.second) else it
        }
        persistAccounts(updated, accountId)
        _state.value = _state.value.copy(accounts = updated)
        return Result.success(Unit)
    }

    suspend fun removeAccount(accountId: String): Result<Unit> {
        if (_state.value.accounts.size <= 1) {
            return Result.failure(IllegalStateException("At least one local user account is required."))
        }
        val updated = _state.value.accounts.filterNot { it.id == accountId }
        val nextId = if (_state.value.activeAccountId == accountId) null else _state.value.activeAccountId
        persistAccounts(updated, nextId ?: updated.first().id)
        _state.value = _state.value.copy(
            accounts = updated,
            activeAccountId = nextId,
            selectedLoginAccountId = updated.first().id,
            phase = if (nextId == null) DesktopSessionPhase.LOGIN_SCREEN else _state.value.phase
        )
        return Result.success(Unit)
    }

    private suspend fun persistAccounts(accounts: List<LocalUserAccount>, lastId: String) {
        val json = adapter.toJson(accounts)
        context.win10AccountStore.edit { prefs ->
            prefs[keyAccountsJson] = json
            prefs[keyLastAccountId] = lastId
        }
    }

    companion object {
        private const val PBKDF2_ITERATIONS = 65_536
        private const val KEY_LENGTH_BITS = 256
        private val HEX_CHARS = "0123456789abcdef".toCharArray()

        fun hashSecret(secret: String): Pair<String, String> {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hashBytes = factory.generateSecret(spec).encoded
            spec.clearPassword()
            return bytesToHex(hashBytes) to bytesToHex(salt)
        }

        fun verifySecret(secret: String, saltHex: String, expectedHashHex: String): Boolean {
            return try {
                val salt = hexToBytes(saltHex) ?: return false
                val expected = hexToBytes(expectedHashHex) ?: return false
                val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
                val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                val actual = factory.generateSecret(spec).encoded
                spec.clearPassword()
                MessageDigest.isEqual(actual, expected)
            } catch (_: Exception) {
                false
            }
        }

        private fun bytesToHex(bytes: ByteArray): String {
            val out = CharArray(bytes.size * 2)
            for (i in bytes.indices) {
                val v = bytes[i].toInt() and 0xFF
                out[i * 2] = HEX_CHARS[v ushr 4]
                out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
            }
            return String(out)
        }

        private fun hexToBytes(hex: String): ByteArray? {
            if (hex.isEmpty() || hex.length % 2 != 0) return null
            val out = ByteArray(hex.length / 2)
            for (i in out.indices) {
                val hi = Character.digit(hex[i * 2], 16)
                val lo = Character.digit(hex[i * 2 + 1], 16)
                if (hi < 0 || lo < 0) return null
                out[i] = ((hi shl 4) or lo).toByte()
            }
            return out
        }
    }
}
