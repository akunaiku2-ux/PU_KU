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

sealed interface AuthState {
    data object Guest : AuthState
    data class Authenticated(val profile: UserProfile) : AuthState
}

@Singleton
class CredentialVault @Inject constructor(
    @ApplicationContext private val context: Context
) : CredentialStore {

    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Fallback only if Keystore unavailable in Robolectric/emulator edge cases
            context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    private val _authState = MutableStateFlow(loadInitialAuthState())
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private fun loadInitialAuthState(): AuthState {
        val user = prefs.getString(KEY_USER, null)?.trim().orEmpty()
        val pass = prefs.getString(KEY_PASS, null).orEmpty()
        if (user.isBlank() || pass.isBlank()) return AuthState.Guest
        return AuthState.Authenticated(
            UserProfile(
                username = user,
                fullName = prefs.getString(KEY_FULL_NAME, "") ?: user,
                email = prefs.getString(KEY_EMAIL, "") ?: "",
                userType = prefs.getString(KEY_TYPE, "") ?: "Mahasiswa / Sivitas",
                userIdNumber = prefs.getString(KEY_UID_NUM, "") ?: ""
            )
        )
    }

    override fun getBasicAuthHeader(): String? {
        val user = prefs.getString(KEY_USER, null)?.trim().orEmpty()
        val pass = prefs.getString(KEY_PASS, null).orEmpty()
        if (user.isBlank() || pass.isBlank()) return null
        val raw = "$user:$pass".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    override fun saveCredentials(username: String, password: String, profile: UserProfile?) {
        val cleanUser = username.trim()
        val resolvedProfile = profile ?: UserProfile(
            username = cleanUser,
            fullName = cleanUser,
            email = "",
            userType = "Anggota RAMA"
        )
        prefs.edit()
            .putString(KEY_USER, cleanUser)
            .putString(KEY_PASS, password)
            .putString(KEY_FULL_NAME, resolvedProfile.fullName.ifBlank { cleanUser })
            .putString(KEY_EMAIL, resolvedProfile.email)
            .putString(KEY_TYPE, resolvedProfile.userType)
            .putString(KEY_UID_NUM, resolvedProfile.userIdNumber)
            .apply()
        _authState.value = AuthState.Authenticated(resolvedProfile)
    }

    override fun updateProfile(profile: UserProfile) {
        if (_authState.value !is AuthState.Authenticated) return
        prefs.edit()
            .putString(KEY_FULL_NAME, profile.fullName)
            .putString(KEY_EMAIL, profile.email)
            .putString(KEY_TYPE, profile.userType)
            .putString(KEY_UID_NUM, profile.userIdNumber)
            .apply()
        _authState.value = AuthState.Authenticated(profile)
    }

    override fun clear() {
        prefs.edit().clear().apply()
        _authState.value = AuthState.Guest
    }

    companion object {
        private const val PREFS_NAME = "rama_secure_vault"
        private const val KEY_USER = "u"
        private const val KEY_PASS = "p"
        private const val KEY_FULL_NAME = "fn"
        private const val KEY_EMAIL = "em"
        private const val KEY_TYPE = "ut"
        private const val KEY_UID_NUM = "uid"
    }
}
