package com.example.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.domain.model.UserProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

interface CredentialStore {
    val authState: StateFlow<AuthState>
    fun getBasicAuthHeader(): String?
    fun saveCredentials(username: String, password: String, profile: UserProfile? = null)
    fun updateProfile(profile: UserProfile)
    fun clear()
}

fun interface SecurePreferencesFactory {
    fun create(context: Context): SharedPreferences
}

@Singleton
class AndroidSecurePreferencesFactory @Inject constructor() : SecurePreferencesFactory {
    override fun create(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            CredentialVault.PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
}

sealed interface AuthState {
    data object Guest : AuthState
    data class Authenticated(val profile: UserProfile) : AuthState
}

@Singleton
class CredentialVault @Inject constructor(
    @ApplicationContext private val context: Context,
    private val securePreferencesFactory: SecurePreferencesFactory
) : CredentialStore {

    init {
        // Remove plaintext credentials left by older development builds. Never read or migrate them.
        runCatching { context.deleteSharedPreferences(LEGACY_FALLBACK_PREFS_NAME) }
    }

    // Fail closed: if Android Keystore is unavailable, the app remains usable as a guest and login
    // reports a clear error rather than writing the password to ordinary SharedPreferences.
    private val prefs: SharedPreferences? by lazy {
        runCatching { securePreferencesFactory.create(context) }.getOrNull()
    }

    private val _authState = MutableStateFlow(loadInitialAuthState())
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private fun loadInitialAuthState(): AuthState {
        val securePrefs = prefs ?: return AuthState.Guest
        return runCatching {
            val user = securePrefs.getString(KEY_USER, null)?.trim().orEmpty()
            val pass = securePrefs.getString(KEY_PASS, null).orEmpty()
            if (user.isBlank() || pass.isBlank()) return@runCatching AuthState.Guest
            AuthState.Authenticated(
                UserProfile(
                    username = user,
                    fullName = securePrefs.getString(KEY_FULL_NAME, "")?.ifBlank { user } ?: user,
                    email = securePrefs.getString(KEY_EMAIL, "").orEmpty(),
                    userType = securePrefs.getString(KEY_TYPE, "").orEmpty().ifBlank { "Mahasiswa / Sivitas" },
                    userIdNumber = securePrefs.getString(KEY_UID_NUM, "").orEmpty()
                )
            )
        }.getOrDefault(AuthState.Guest)
    }

    override fun getBasicAuthHeader(): String? {
        // Do not keep sending credentials if storage becomes unreadable or logout could not persist.
        if (_authState.value !is AuthState.Authenticated) return null
        val securePrefs = prefs ?: return null
        return runCatching {
            val user = securePrefs.getString(KEY_USER, null)?.trim().orEmpty()
            val pass = securePrefs.getString(KEY_PASS, null).orEmpty()
            if (user.isBlank() || pass.isBlank()) return@runCatching null
            val raw = "$user:$pass".toByteArray(Charsets.UTF_8)
            "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
        }.getOrNull()
    }

    override fun saveCredentials(username: String, password: String, profile: UserProfile?) {
        val securePrefs = prefs ?: throw secureStorageUnavailable()
        val cleanUser = username.trim()
        val resolvedProfile = (profile ?: UserProfile(
            username = cleanUser,
            fullName = cleanUser,
            email = "",
            userType = "Anggota RAMA"
        )).copy(username = cleanUser)
        val saved = runCatching {
            securePrefs.edit()
                .putString(KEY_USER, cleanUser)
                .putString(KEY_PASS, password)
                .putString(KEY_FULL_NAME, resolvedProfile.fullName.ifBlank { cleanUser })
                .putString(KEY_EMAIL, resolvedProfile.email)
                .putString(KEY_TYPE, resolvedProfile.userType)
                .putString(KEY_UID_NUM, resolvedProfile.userIdNumber)
                .commit()
        }.getOrElse { throw secureStorageUnavailable(it) }
        if (!saved) throw secureStorageUnavailable()
        _authState.value = AuthState.Authenticated(resolvedProfile)
    }

    override fun updateProfile(profile: UserProfile) {
        if (_authState.value !is AuthState.Authenticated) return
        val securePrefs = prefs ?: throw secureStorageUnavailable()
        runCatching {
            securePrefs.edit()
                .putString(KEY_FULL_NAME, profile.fullName)
                .putString(KEY_EMAIL, profile.email)
                .putString(KEY_TYPE, profile.userType)
                .putString(KEY_UID_NUM, profile.userIdNumber)
                .apply()
        }.getOrElse { throw secureStorageUnavailable(it) }
        _authState.value = AuthState.Authenticated(profile)
    }

    override fun clear() {
        val cleared = runCatching { prefs?.edit()?.clear()?.commit() ?: false }.getOrDefault(false)
        if (!cleared) runCatching { context.deleteSharedPreferences(PREFS_NAME) }
        runCatching { context.deleteSharedPreferences(LEGACY_FALLBACK_PREFS_NAME) }
        _authState.value = AuthState.Guest
    }

    private fun secureStorageUnavailable(cause: Throwable? = null) = IllegalStateException(
        "Penyimpanan aman Android tidak tersedia. Kredensial tidak disimpan.",
        cause
    )

    companion object {
        const val PREFS_NAME = "rama_secure_vault"
        private const val LEGACY_FALLBACK_PREFS_NAME = "rama_secure_vault_fallback"
        private const val KEY_USER = "u"
        private const val KEY_PASS = "p"
        private const val KEY_FULL_NAME = "fn"
        private const val KEY_EMAIL = "em"
        private const val KEY_TYPE = "ut"
        private const val KEY_UID_NUM = "uid"
    }
}
